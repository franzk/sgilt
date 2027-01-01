package net.franzka.sgilt.core.onboarding.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.CreateEventRequest;
import net.franzka.sgilt.core.evenement.dto.DemandeInitieeDto;
import net.franzka.sgilt.core.evenement.dto.EvenementDto;
import net.franzka.sgilt.core.evenement.service.EvenementService;
import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.jwt.service.TokenJwtService;
import net.franzka.sgilt.core.keycloak.KeycloakAdminService;
import net.franzka.sgilt.core.onboarding.domain.Onboarding;
import net.franzka.sgilt.core.onboarding.dto.ConfirmAccountRequest;
import net.franzka.sgilt.core.onboarding.dto.ConfirmAccountResponse;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingDemandeRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingExterneRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingResponse;
import net.franzka.sgilt.core.onboarding.exception.InvalidTokenException;
import net.franzka.sgilt.core.onboarding.event.ExternalReservationAtOnboardingEvent;
import net.franzka.sgilt.core.onboarding.exception.TokenExpiredException;
import net.franzka.sgilt.core.onboarding.mailer.OnboardingMailerService;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.reservation.service.ReservationService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@Slf4j
@AllArgsConstructor
public class OnboardingService {

    private final PrestataireService prestataireService;
    private final OnboardingSessionService onboardingSessionService;
    private final TokenJwtService setPasswordTokenJwtService;
    private final OnboardingMailerService onboardingMailerService;
    private final UtilisateurService utilisateurService;
    private final KeycloakAdminService keycloakAdminService;
    private final ActionTokenService actionTokenService;
    private final EvenementService evenementService;
    private final ReservationService reservationService;
    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * Un visiteur passe par la fiche d'un prestataire : c'est aussi la création d'un événement,
     * construit ici (rubriques du template du type, demande rangée dans la sienne), puis la
     * session est ouverte.
     *
     * @param request les champs du tunnel de demande
     * @return l'email encapsulé dans la réponse
     */
    public InitOnboardingResponse initOnboardingDemande(InitOnboardingDemandeRequest request) {
        if (utilisateurService.existsByEmail(request.email())) {
            alertExistingAccount(request.email());
            // Réponse identique à celle d'un nouvel email : l'appelant ne doit pas pouvoir déduire de la
            // réponse qu'un compte existe pour cet email (énumération de comptes). Seul le propriétaire
            // de l'adresse fait la différence, par le mail qu'il reçoit.
            return new InitOnboardingResponse(request.email());
        }

        // Vérification de la validité du prestataire
        prestataireService.ensurePublished(request.prestataireId()); // lève PrestataireNotFoundException si le prestataire n'existe pas ou n'est pas publié

        // L'événement est construit comme pour une création connectée, mais il n'est enregistré qu'à
        // l'activation du compte.
        EvenementDto evenement = evenementService.buildEvenement(new CreateEventRequest(
                request.title(), request.eventType(), request.ambiance(), request.momentCle(), request.description(),
                request.date(), request.ville(), request.nbInvites(), request.lieu(),
                new DemandeInitieeDto(request.prestataireId(), request.prestataireMessage())));
        return startSession(new InitOnboardingRequest(
                request.firstName(), request.lastName(), request.email(), request.telephone(), evenement, null));
    }

    /**
     * Un visiteur ajoute son propre prestataire, trouvé hors Sgilt, à l'événement qu'il crée :
     * l'événement est construit (rubriques du template de son type), la rubrique du prestataire
     * vérifiée, puis la session est ouverte avec le prestataire. Rien n'est créé, et le prestataire
     * n'est pas contacté, avant la confirmation du compte. Un email déjà connu reçoit l'alerte de
     * sécurité, avec la même réponse qu'un nouvel email (pas d'énumération de comptes) ; l'email du
     * prestataire n'est pas examiné ici, pour la même raison.
     *
     * @param request les coordonnées, l'événement et le prestataire externe
     * @return l'email encapsulé dans la réponse
     * @throws net.franzka.sgilt.core.evenement.exception.RubriqueNotInEventException si la rubrique
     *         n'est ni une de l'événement ni « autre »
     */
    public InitOnboardingResponse initOnboardingExterne(InitOnboardingExterneRequest request) {
        if (utilisateurService.existsByEmail(request.email())) {
            alertExistingAccount(request.email());
            return new InitOnboardingResponse(request.email());
        }

        EvenementDto evenement = evenementService.buildEvenement(new CreateEventRequest(
                request.title(), request.eventType(), request.ambiance(), request.momentCle(), request.description(),
                request.date(), request.ville(), request.nbInvites(), request.lieu(), null));
        AddExternalReservationRequest externe = request.toExternalReservation();
        evenementService.ensureRubriqueOfNewEvent(evenement, externe.rubriqueKey());
        return startSession(new InitOnboardingRequest(
                request.firstName(), request.lastName(), request.email(), request.telephone(), evenement, externe));
    }

    // Email déjà associé à un compte : prévient son propriétaire par une alerte de sécurité.
    private void alertExistingAccount(String email) {
        log.info("initOnboarding — email déjà connu, envoi alerte sécurité : {}", email);
        onboardingMailerService.sendSecurityAlertEmail(email);
    }

    // Annule les sessions OPEN de l'email, crée la nouvelle session et envoie le mail de vérification.
    private InitOnboardingResponse startSession(InitOnboardingRequest request) {
        log.info("initOnboarding — nouvel email, ouverture de la session de création d'événement : {}", request.email());
        onboardingSessionService.cancelExistingForEmail(request.email());

        OnboardingSessionService.InitiationResult result =
                onboardingSessionService.initiate(request.email(), request);

        log.info("initOnboarding — session {} créée, envoi mail confirmation à {}",
                result.onboarding().getId(), request.email());
        onboardingMailerService.sendVerificationEmail(request.email(), result.hmacToken());

        return new InitOnboardingResponse(request.email());
    }

    /**
     * Etape finale du process d'onboarding : confirmation du compte, quel que soit le flow
     * (client ou prestataire). Décode le JWT set-password une seule fois, puis dispatche vers
     * le traitement du bon flow selon le claim présent ({@code actionTokenId} ou {@code onboardingId}).
     *
     * @param request le JWT set-password et le mot de passe choisi
     * @return les tokens d'accès Keycloak
     * @throws TokenExpiredException si le JWT set-password est expiré
     * @throws InvalidTokenException si le JWT est invalide
     */
    public ConfirmAccountResponse confirmOnboarding(ConfirmAccountRequest request) {
        String token = request.setPasswordToken();

        // 1. le token est-il encore valide ?
        // isExpired/extractClaims vérifient aussi la signature (Jwts.parser().verifyWith(key)...) :
        // un token forgé ou altéré lève une JwtException ici, pas seulement s'il est expiré.
        if (setPasswordTokenJwtService.isExpired(token)) {
            log.info("confirmAccount — token expiré pour token: {}", token);
            throw new TokenExpiredException();
        }

        // 2. extraction des claims
        Claims claims;
        try {
            claims = setPasswordTokenJwtService.extractClaims(token);
        } catch (JwtException _) {
            throw new InvalidTokenException();
        }

        // 3. est-on dans un flow à jeton d'action (onboarding prestataire, invitation client) ?
        String actionTokenId = claims.get("actionTokenId", String.class);
        if (actionTokenId != null) {
            return confirmActionTokenOnboarding(UUID.fromString(actionTokenId), request.password(),
                    request.reservationId());
        }

        // 4. sinon, onboarding d'un client
        return confirmAccount(claims, request.password());
    }

    /**
     * Confirme l'onboarding d'un client : consomme la session d'onboarding, crée le compte
     * Keycloak, crée l'utilisateur et son événement (avec ses réservations), puis retourne les tokens Keycloak.
     * Le prestataire externe éventuellement saisi est ajouté après le commit
     * ({@link ExternalReservationAtOnboardingEvent}).
     *
     * @param claims   les claims du JWT set-password, déjà décodé par {@link #confirmOnboarding}
     * @param password le mot de passe choisi par le client
     * @return les tokens d'accès Keycloak
     */
    private ConfirmAccountResponse confirmAccount(Claims claims, String password) {
        UUID onboardingId = UUID.fromString(claims.get("onboardingId", String.class));
        String email = claims.getSubject();

        Onboarding onboarding = onboardingSessionService.findById(onboardingId);
        InitOnboardingRequest formData = onboardingSessionService.consume(onboarding);

        log.info("confirmAccount — création compte Keycloak pour {}", email);
        keycloakAdminService.createClientUser(email, formData.firstName(), formData.lastName(), password);

        // création de l'utilisateur, de l'événement et des réservations initiées
        UUID eventId = onboardingSessionService.createEntities(formData, email);

        // prestataire externe saisi par le visiteur : ajouté une fois tout cela commité
        if (formData.externe() != null) {
            applicationEventPublisher.publishEvent(
                    new ExternalReservationAtOnboardingEvent(eventId, email, formData.externe()));
        }

        log.info("confirmAccount — compte créé, envoi mail bienvenue à {}", email);
        onboardingMailerService.sendWelcomeEmail(email);

        String loginUrl = keycloakAdminService.getMagicLoginUrl(email, "/app/events/" + eventId);
        log.info("confirmAccount — session SSO créée pour {}", email);
        return new ConfirmAccountResponse(loginUrl);
    }

    /**
     * Prend acte de la connexion d'un prestataire qui n'est pas passé par le lien de son onboarding
     * (lien expiré ou pas encore cliqué, puis « mot de passe oublié » sur Keycloak) : son compte est
     * activé s'il était encore INVITED (ses notifications sont rétablies), et son lien d'onboarding
     * encore ouvert est clos, comme s'il l'avait suivi. Rouvert, ce lien dit alors « compte déjà
     * activé » au lieu de proposer à nouveau de choisir un mot de passe, et le prestataire sort des
     * onboardings en attente du back-office. Le lien est clos même si le compte était déjà actif
     * (prestataire connecté ainsi avant cette règle). Sans effet pour un prestataire sans lien ouvert.
     *
     * @param email l'email du prestataire connecté
     */
    public void completePrestataireOnboardingAtLogin(String email) {
        utilisateurService.activateIfInvited(email);
        closePendingLink(ActionType.PRESTATAIRE_ONBOARDING, email);
    }

    /**
     * Prend acte de la connexion d'un client invité depuis le BO qui n'est pas passé par le lien de
     * son invitation (« mot de passe oublié » sur Keycloak) : son compte est activé s'il était encore
     * INVITED, et son lien d'invitation encore ouvert est clos, comme s'il l'avait suivi. Sans cela,
     * le lien rouvert proposerait de choisir un nouveau mot de passe — appliqué chez Keycloak avant
     * l'échec de l'activation, le compte n'étant plus INVITED. Le lien est clos même si le compte
     * était déjà actif (client connecté ainsi avant cette règle). Sans effet pour un client sans lien
     * ouvert.
     *
     * @param email l'email du client connecté
     */
    public void completeClientInvitationAtLogin(String email) {
        utilisateurService.activateIfInvited(email);
        closePendingLink(ActionType.CLIENT_INVITATION, email);
    }

    // Clôt le lien de ce flow encore ouvert pour cet email (connexion sans être passé par le lien).
    private void closePendingLink(ActionType type, String email) {
        actionTokenService.findOptionalPendingByEmail(type, email)
                .ifPresent(actionToken -> {
                    actionTokenService.consume(actionToken);
                    log.info("Connexion sans le lien {} — lien clos pour {}", type, email);
                });
    }

    /**
     * Confirme un onboarding porté par un token d'action, dont le compte Keycloak existe déjà
     * (créé sans mot de passe) :
     * - définit son mot de passe sur le compte Keycloak,
     * - termine le flow propre au type du token : activation du compte (INVITED → ACTIVE) pour un
     *   prestataire ; activation du compte et acceptation des CGU pour un client invité depuis le BO,
     * - consomme le token d'action seulement une fois tout cela fait avec succès,
     * - puis ouvre une session SSO vers la page d'arrivée du flow (pour un prestataire : la
     *   réservation de son lien si elle est bien la sienne, sinon son accueil pro s'il est externe,
     *   sa fiche éditable sinon ; pour un client invité : sa réservation).
     *
     * @param actionTokenId l'identifiant du token d'action extrait du JWT set-password
     * @param password      le mot de passe choisi
     * @param reservationId la réservation du lien d'invitation d'un prestataire externe, ou {@code null}
     * @return l'URL de connexion SSO vers la page d'arrivée
     */
    private ConfirmAccountResponse confirmActionTokenOnboarding(UUID actionTokenId, String password,
                                                                @Nullable UUID reservationId) {
        ActionToken actionToken = actionTokenService.findById(actionTokenId);
        String email = (String) actionTokenService.readPayload(actionToken).get("email");

        log.info("confirmAccount — définition du mot de passe Keycloak pour {}", email);
        String userId = keycloakAdminService.getUserIdByEmail(email);
        keycloakAdminService.resetPassword(userId, password);

        String landingPath = switch (actionToken.getType()) {
            case PRESTATAIRE_ONBOARDING -> activatePrestataire(email, reservationId);
            case CLIENT_INVITATION      -> invitedReservationPath(activateClientInvitation(email));
        };

        actionTokenService.consume(actionToken);

        String loginUrl = keycloakAdminService.getMagicLoginUrl(email, landingPath);
        log.info("confirmAccount — session SSO créée pour {}", email);
        return new ConfirmAccountResponse(loginUrl);
    }

    // Active le compte d'un prestataire à la fin de son onboarding (INVITED → ACTIVE ; sans effet
    // s'il l'était déjà), et donne sa page d'arrivée : la réservation de son lien d'invitation si
    // elle est bien la sienne (le paramètre du lien n'est pas signé : une autre est ignorée, sans
    // rien en révéler) ; sinon son accueil pro s'il est externe (pas de fiche), sa fiche éditable sinon.
    private String activatePrestataire(String email, @Nullable UUID reservationId) {
        utilisateurService.activateIfInvited(email);
        log.info("confirmAccount — compte du prestataire {} activé", email);
        Prestataire prestataire = prestataireService.getByUtilisateurEmail(email);
        if (reservationId != null && reservationService.isReservationOfPrestataire(reservationId, prestataire.getId())) {
            return "/pro/reservations/" + reservationId;
        }
        return prestataire.getStatus() == PrestataireStatus.GUEST ? "/pro" : "/pro/page-edition";
    }

    // Active le compte d'un client invité depuis le BO : INVITED → ACTIVE, et acceptation des CGU
    // (cochées sur la page d'activation).
    private Utilisateur activateClientInvitation(String email) {
        Utilisateur utilisateur = utilisateurService.activateInvitedUtilisateur(email);
        utilisateurService.acceptCgu(utilisateur);
        log.info("confirmAccount — compte du client invité {} activé", email);
        return utilisateur;
    }

    // Arrivée d'un client invité : directement sa réservation (un seul événement portant une seule
    // réservation, par construction), dont le retour mène exceptionnellement à l'event board
    // (?from=invitation), qu'il découvre.
    private String invitedReservationPath(Utilisateur utilisateur) {
        UUID eventId = evenementService.getUserEvents(utilisateur.getId()).getFirst().id();
        UUID reservationId = reservationService.getReservationSummaries(eventId).getFirst().id();
        return "/app/events/" + eventId + "/reservations/" + reservationId + "?from=invitation";
    }
}
