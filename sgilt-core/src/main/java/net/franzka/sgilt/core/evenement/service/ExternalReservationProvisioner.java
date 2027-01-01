package net.franzka.sgilt.core.evenement.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.keycloak.KeycloakAdminService;
import net.franzka.sgilt.core.keycloak.KeycloakException;
import net.franzka.sgilt.core.keycloak.KeycloakProvisioningTransaction;
import net.franzka.sgilt.core.keycloak.KeycloakUserAlreadyExistsException;
import net.franzka.sgilt.core.prestataire.exception.GuestEmailUnavailableException;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.reservation.domain.ExternalInvitationFailure;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ajout à un événement d'un prestataire trouvé hors Sgilt, sur le modèle du provisionnement
 * prestataire quand son email est inconnu de Sgilt, commun à l'organisateur connecté et au visiteur
 * qui vient de créer son compte :
 * <ol>
 *   <li>vérification de l'événement (propriété) et de la rubrique, avant de créer quoi que ce soit ;</li>
 *   <li>compte Keycloak (rôle PRO, sans mot de passe utilisable), seulement pour un email inconnu,
 *       hors transaction ;</li>
 *   <li>transaction courte : utilisateur et prestataire externe si besoin, puis la réservation ;
 *       si elle échoue, le compte Keycloak est supprimé (voir {@link KeycloakProvisioningTransaction}) ;</li>
 *   <li>une fois la transaction commitée : invitation du prestataire s'il n'a pas encore activé de
 *       compte (un mail non délivré est seulement journalisé).</li>
 * </ol>
 * Appelé hors de toute transaction : par le contrôleur, ou après le commit de la confirmation d'un
 * compte. Composant d'orchestration (Keycloak, plusieurs domaines), comme
 * {@link KeycloakProvisioningTransaction}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ExternalReservationProvisioner {

    private final EvenementService evenementService;
    private final PrestataireService prestataireService;
    private final UtilisateurService utilisateurService;
    private final KeycloakAdminService keycloakAdminService;
    private final KeycloakProvisioningTransaction keycloakProvisioningTransaction;

    /**
     * Ajoute le prestataire à l'événement de l'organisateur connecté, puis l'invite si besoin.
     *
     * @param eventId   l'identifiant de l'événement
     * @param organizer l'organisateur, résolu dans la transaction
     * @param request   la rubrique, le nom et l'email du prestataire, le statut de départ
     * @return la réservation créée
     * @throws net.franzka.sgilt.core.evenement.exception.EvenementNotAllowedException si l'événement
     *         n'appartient pas à l'organisateur (403), avant toute création
     * @throws net.franzka.sgilt.core.evenement.exception.RubriqueNotInEventException si la rubrique
     *         n'est ni une de l'événement ni « autre », avant toute création
     * @throws GuestEmailUnavailableException si l'email est celui d'un compte Sgilt qui n'est pas un
     *         prestataire (409)
     * @throws KeycloakException si l'email est celui d'un compte Keycloak sans utilisateur en base :
     *         incohérence technique, pas une erreur de saisie (500)
     */
    public Reservation add(UUID eventId, Supplier<Utilisateur> organizer, AddExternalReservationRequest request) {
        EvenementService.ExternalReservationResult result = create(eventId, organizer, request);
        prestataireService.sendExternalInvitation(result.invitationEmail());
        return result.reservation();
    }

    /**
     * Ajoute le prestataire qu'un visiteur avait saisi à l'événement créé avec son compte, puis
     * l'invite si besoin. Le compte et l'événement existent déjà : rien ne doit les remettre en
     * cause. Si le prestataire ne peut pas être créé avec son email (compte Sgilt qui n'est pas un
     * prestataire, erreur technique), la réservation est ajoutée sans email, avec une note qui
     * l'explique à l'organisateur ; si même cet ajout échoue, la saisie est perdue et journalisée.
     *
     * @param eventId        l'événement créé à la confirmation du compte
     * @param organizerEmail l'email de l'organisateur
     * @param request        le prestataire saisi : rubrique, nom, email, statut de départ
     */
    public void addAtOnboarding(UUID eventId, String organizerEmail, AddExternalReservationRequest request) {
        Supplier<Utilisateur> organizer = () -> utilisateurService.getByEmail(organizerEmail);
        EvenementService.ExternalReservationResult result;
        try {
            result = create(eventId, organizer, request);
        } catch (GuestEmailUnavailableException e) {
            log.info("Prestataire externe de l'événement {} : email d'un compte qui n'est pas un prestataire, ajouté sans email",
                    eventId);
            addWithoutEmail(eventId, organizer, request, ExternalInvitationFailure.EMAIL_UNAVAILABLE);
            return;
        } catch (RuntimeException e) {
            log.error("Prestataire externe de l'événement {} : création impossible, ajouté sans email", eventId, e);
            addWithoutEmail(eventId, organizer, request, ExternalInvitationFailure.TECHNICAL_ERROR);
            return;
        }
        // hors du try : un échec ici ne doit pas ajouter le prestataire une seconde fois
        prestataireService.sendExternalInvitation(result.invitationEmail());
    }

    // Étapes 1 à 3 : l'événement et la rubrique vérifiés d'abord (aucun compte Keycloak créé, puis
    // supprimé, pour une requête invalide), compte Keycloak pour un email que Sgilt ne connaît pas
    // encore, puis les entités dans une transaction courte (compensation Keycloak en cas d'échec).
    private EvenementService.ExternalReservationResult create(UUID eventId, Supplier<Utilisateur> organizer,
                                                              AddExternalReservationRequest request) {
        evenementService.checkExternalReservationTarget(eventId, organizer.get(), request.rubriqueKey());
        String email = request.normalizedPrestataireEmail();
        String kcUserId = email != null && prestataireService.requiresExternalOnboarding(email)
                ? createProAccount(email)
                : null;
        return keycloakProvisioningTransaction.createEntities(kcUserId, () ->
                evenementService.addExternalReservation(eventId, organizer.get(), request));
    }

    // Repli de l'onboarding : la réservation sans email, et sa note ; un échec n'est que journalisé
    // (le compte et l'événement de l'organisateur sont créés, seule la saisie du prestataire est perdue).
    private void addWithoutEmail(UUID eventId, Supplier<Utilisateur> organizer, AddExternalReservationRequest request,
                                 ExternalInvitationFailure failure) {
        try {
            keycloakProvisioningTransaction.createEntities(null, () ->
                    evenementService.addExternalReservationWithoutEmail(eventId, organizer.get(), request, failure));
        } catch (RuntimeException e) {
            log.error("Prestataire externe « {} » perdu pour l'événement {} : ajout sans email impossible",
                    request.prestataireName(), eventId, e);
        }
    }

    // Crée le compte Keycloak d'un prestataire externe, sans nom (le nom saisi est commercial, pas
    // celui d'une personne). Un compte déjà présent dans Keycloak alors qu'il n'est pas en base est
    // une incohérence de notre côté, pas une erreur de saisie de l'organisateur : erreur technique
    // (500, KeycloakException n'a pas de mapping dédié), journalisée pour être corrigée. La cause
    // n'est pas chaînée : Spring chercherait un handler parmi les causes, et celui de
    // KeycloakUserAlreadyExistsException répondrait 400.
    private String createProAccount(String email) {
        try {
            return keycloakAdminService.createProUserWithoutPassword(email, null, null);
        } catch (KeycloakUserAlreadyExistsException e) {
            log.error("Compte Keycloak sans utilisateur en base pour l'email {}", email, e);
            throw new KeycloakException("Compte Keycloak sans utilisateur en base pour l'email " + email);
        }
    }
}
