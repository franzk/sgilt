package net.franzka.sgilt.core.prestataire.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionLinkService;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.prestataire.domain.MediaType;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireFlow;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.dto.*;
import net.franzka.sgilt.core.prestataire.exception.GuestEmailUnavailableException;
import net.franzka.sgilt.core.prestataire.exception.MediasInvalidException;
import net.franzka.sgilt.core.prestataire.exception.PrestataireForbiddenException;
import net.franzka.sgilt.core.prestataire.exception.PrestataireInvalidStateException;
import net.franzka.sgilt.core.prestataire.exception.PrestataireNotFoundException;
import net.franzka.sgilt.core.prestataire.mailer.PrestataireMailerService;
import net.franzka.sgilt.core.prestataire.mapper.PrestataireMapper;
import net.franzka.sgilt.core.prestataire.repository.PrestataireRepository;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.service.ReservationService;
import net.franzka.sgilt.core.storage.FileStorageException;
import net.franzka.sgilt.core.storage.FileStorageService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.domain.UtilisateurStatus;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Service métier pour l'entité {@link Prestataire}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PrestataireService {

    private final PrestataireRepository prestataireRepository;
    private final PrestataireMapper prestataireMapper;
    private final FileStorageService fileStorageService;
    private final ReservationService reservationService;
    private final ActionLinkService actionLinkService;
    private final ActionTokenService actionTokenService;
    private final PrestataireMailerService prestataireMailerService;
    private final UtilisateurService utilisateurService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Charge un prestataire par son identifiant.
     *
     * @param id l'identifiant du prestataire
     * @return le prestataire correspondant
     * @throws EntityNotFoundException si aucun prestataire ne correspond
     */
    public Prestataire getById(UUID id) {
        return prestataireRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Prestataire with id {} not found", id);
                    return new EntityNotFoundException();
                });
    }

    /**
     * Charge la fiche complète d'un prestataire publié par son slug.
     *
     * @param slug le slug du prestataire
     * @return le DTO complet
     * @throws PrestataireNotFoundException si aucun prestataire publié ne correspond
     */
    public PrestataireDetailDto getBySlug(String slug) {
        Prestataire p = prestataireRepository.findBySlugAndStatusAndDeletedAtIsNull(slug, PrestataireStatus.PUBLISHED)
                .orElseThrow(() -> new PrestataireNotFoundException(slug));
        return prestataireMapper.toMetaDto(p);
    }

    /**
     * Vérifie qu'un prestataire est publié, avant de lui adresser une demande depuis un parcours
     * public (ex. onboarding). Même exception qu'il soit inexistant, non publié ou supprimé, pour
     * ne pas exposer cette distinction à un appelant non authentifié.
     *
     * @param id l'identifiant du prestataire
     * @throws PrestataireNotFoundException si aucun prestataire publié ne correspond à cet identifiant
     */
    public void ensurePublished(UUID id) {
        if (!prestataireRepository.existsByIdAndStatusAndDeletedAtIsNull(id, PrestataireStatus.PUBLISHED)) {
            throw new PrestataireNotFoundException(id.toString());
        }
    }

    /**
     * Charge la fiche complète de l'utilisateur PRO, quel que soit son statut.
     *
     * @param utilisateur l'utilisateur PRO
     * @return le DTO complet
     * @throws PrestataireNotFoundException si aucun prestataire n'est lié à cet utilisateur
     */
    public PrestataireDetailDto getByUtilisateurOwner(Utilisateur utilisateur) {
        return prestataireMapper.toMetaDto(findPrestataire(utilisateur));
    }

    /**
     * Charge l'entité prestataire active liée à un utilisateur PRO.
     *
     * @param utilisateur l'utilisateur PRO
     * @return l'entité prestataire
     * @throws PrestataireNotFoundException si aucun prestataire n'est lié à cet utilisateur
     */
    public Prestataire getEntityByUtilisateurOwner(Utilisateur utilisateur) {
        return findPrestataire(utilisateur);
    }

    /**
     * Soumet la fiche du prestataire connecté pour revue admin — passe de DRAFT à IN_REVIEW.
     * Aucune validation de complétude : la confiance est accordée au prestataire.
     *
     * @param utilisateur l'utilisateur PRO connecté
     * @throws PrestataireNotFoundException si aucun prestataire n'est lié à cet utilisateur
     * @throws PrestataireInvalidStateException si le statut courant n'est pas DRAFT
     */
    public void submitMaFiche(Utilisateur utilisateur) {
        Prestataire prestataire = findPrestataire(utilisateur);
        if (prestataire.getStatus() != PrestataireStatus.DRAFT) {
            throw new PrestataireInvalidStateException(
                    "La fiche ne peut pas être soumise depuis le statut " + prestataire.getStatus());
        }
        prestataire.setStatus(PrestataireStatus.IN_REVIEW);
        prestataireRepository.save(prestataire);
    }

    /**
     * Renomme le prestataire externe (GUEST) connecté : son nom a été saisi par l'organisateur qui
     * l'a ajouté, il peut le corriger. Celui des autres prestataires est géré par Sgilt.
     *
     * @param utilisateur l'utilisateur PRO connecté
     * @param name        le nouveau nom (espaces de début et de fin retirés)
     * @throws PrestataireNotFoundException si aucun prestataire n'est lié à cet utilisateur
     * @throws PrestataireInvalidStateException si le prestataire n'est pas externe
     */
    public void renameMaFiche(Utilisateur utilisateur, String name) {
        Prestataire prestataire = findPrestataire(utilisateur);
        if (prestataire.getStatus() != PrestataireStatus.GUEST) {
            throw new PrestataireInvalidStateException(
                    "Seul un prestataire externe peut changer son nom (statut " + prestataire.getStatus() + ")");
        }
        prestataire.setName(name.trim());
        prestataireRepository.save(prestataire);
    }

    /**
     * Recherche des prestataires avec un filtre exclusif : soit par catégorie, soit par
     * sous-catégories, jamais les deux simultanément.
     * Calcule toujours les compteurs globaux par catégorie (pour les tabs de navigation),
     * et les compteurs par sous-catégorie pour la catégorie active.
     *
     * @param categoryKey clé de catégorie (null si filtre par subcatKeys)
     * @param subcatKeys  clés de sous-catégories (null/vide si filtre par categoryKey)
     * @return réponse avec résultats, compteurs catégorie et compteurs sous-catégorie
     */
    public PrestataireSearchResponseDto search(String categoryKey, List<String> subcatKeys) {
        List<Prestataire> all = prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED);

        List<Prestataire> filtered = resolveFiltered(categoryKey, subcatKeys);
        String activeCategoryKey = resolveActiveCategoryKey(categoryKey, subcatKeys, filtered);

        return new PrestataireSearchResponseDto(
                filtered.stream().map(prestataireMapper::toCardDto).toList(),
                buildCategoryCounts(all),
                buildSubcatCounts(all, activeCategoryKey)
        );
    }

    /**
     * Réattribue un rang d'affichage aléatoire à tous les prestataires actifs — fait tourner
     * l'ordre des résultats de recherche et de la landing page sans qu'il ne change à chaque
     * requête. Remet aussi à {@code null}, dans la même opération, le rang des fiches supprimées
     * entre-temps, pour qu'une fiche supprimée ne garde jamais indéfiniment un rang obsolète.
     * Déclenché toutes les 30 minutes, sans contrôleur associé : {@code @Transactional} est donc
     * posé ici (exception au placement habituel sur les controllers), la mise à jour de masse en
     * base l'exigeant.
     */
    @Transactional
    @Scheduled(fixedRate = 30, timeUnit = TimeUnit.MINUTES)
    public void shuffleDisplayOrder() {
        prestataireRepository.shuffleDisplayOrder();
    }

    /**
     * Retourne tous les prestataires confirmés (onboarding terminé) avec leur statut de fiche.
     * Exclut les prestataires dont l'onboarding est encore en attente (lien non cliqué, compte pas
     * encore activé) — filtré au niveau de la requête, voir {@link PrestataireRepository#findConfirmedByDeletedAtIsNull()}.
     *
     * @return la liste des fiches confirmées (id, name, slug, status)
     */
    public List<PrestataireAdminListItemDto> getConfirmedPrestataires() {
        return prestataireRepository.findConfirmedByDeletedAtIsNull().stream()
                .map(p -> prestataireMapper.toAdminListItemDto(p, buildReservationCounts(p.getId())))
                .toList();
    }

    /**
     * Publie une fiche prestataire — passe de IN_REVIEW ou WAITING_FOR_CREATION_SERVICE à
     * PUBLISHED — et notifie le prestataire par mail :
     * - lien d'activation si la fiche vient de
     * {@link PrestataireStatus#WAITING_FOR_CREATION_SERVICE} (flow clé-en-main, jamais reçu de
     * mail auparavant),
     * - simple notification si elle vient de IN_REVIEW (flow autonome, mot de
     * passe déjà existant).
     * Le flow clé-en-main saute IN_REVIEW : l'admin y construit et publie
     * lui-même la fiche, sans qu'un prestataire distinct n'ait besoin de la soumettre.
     *
     * @param id identifiant du prestataire à publier
     * @return {@code true} si la notification a bien été délivrée
     * @throws EntityNotFoundException si aucun prestataire ne correspond
     * @throws PrestataireInvalidStateException si le statut courant n'est ni IN_REVIEW ni WAITING_FOR_CREATION_SERVICE
     */
    public boolean publish(UUID id) {
        Prestataire prestataire = getById(id);
        PrestataireStatus previousStatus = prestataire.getStatus();
        if (previousStatus != PrestataireStatus.IN_REVIEW
                && previousStatus != PrestataireStatus.WAITING_FOR_CREATION_SERVICE) {
            throw new PrestataireInvalidStateException(
                    "La fiche ne peut pas être publiée depuis le statut " + previousStatus);
        }
        prestataire.setStatus(PrestataireStatus.PUBLISHED);
        prestataireRepository.save(prestataire);

        Utilisateur utilisateur = prestataire.getUtilisateur();
        boolean delivered;
        if (prestataire.getFlow() == PrestataireFlow.CREATION_CLE_EN_MAIN) {
            String actionUrl = actionLinkService.createLink(
                    ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", utilisateur.getEmail()));
            delivered = prestataireMailerService.sendPrestatairePageReadyEmail(
                    utilisateur.getEmail(), utilisateur.getFirstName(), actionUrl, prestataire.getSlug());
        } else {
            delivered = prestataireMailerService.sendPrestatairePublishedEmail(
                    utilisateur.getEmail(), utilisateur.getFirstName(), prestataire.getSlug());
        }
        return delivered;
    }

    /**
     * Relance l'onboarding d'une fiche dont le lien d'activation est en attente : le même lien,
     * reconstruit, avec une période de validité réinitialisée.
     *
     * @param prestataire la fiche dont l'onboarding doit être relancé
     * @return {@code true} si le mail a bien été délivré
     * @throws EntityNotFoundException si aucun lien d'activation n'est en attente
     */
    public boolean relaunchOnboarding(Prestataire prestataire) {
        return relaunchOnboarding(prestataire, actionTokenService.findPendingByEmail(
                ActionType.PRESTATAIRE_ONBOARDING, prestataire.getUtilisateur().getEmail()));
    }

    private boolean relaunchOnboarding(Prestataire prestataire, ActionToken token) {
        return resendOnboardingEmail(prestataire, actionLinkService.rebuildLink(token));
    }

    // Relance la notification d'onboarding avec le lien reconstruit. Le mail dépend du
    // flow d'origine de la fiche : clé-en-main (voir publish) inclut le lien vers la page déjà en
    // ligne ; sinon c'est le simple mail d'activation.
    private boolean resendOnboardingEmail(Prestataire prestataire, String actionUrl) {
        Utilisateur utilisateur = prestataire.getUtilisateur();
        if (PrestataireFlow.CREATION_CLE_EN_MAIN.equals(prestataire.getFlow())) {
            return prestataireMailerService.sendPrestatairePageReadyEmail(
                    utilisateur.getEmail(), utilisateur.getFirstName(), actionUrl, prestataire.getSlug());
        }
        return prestataireMailerService.sendPrestataireOnboardingEmail(
                utilisateur.getEmail(), utilisateur.getFirstName(), actionUrl);
    }

    /**
     * Renvoie une fiche publiée en revue (modération admin) — passe de PUBLISHED à IN_REVIEW.
     *
     * @param id identifiant du prestataire à renvoyer en revue
     * @throws EntityNotFoundException si aucun prestataire ne correspond
     * @throws PrestataireInvalidStateException si le statut courant n'est pas PUBLISHED
     */
    public void sendBackToReview(UUID id) {
        Prestataire prestataire = getById(id);
        if (prestataire.getStatus() != PrestataireStatus.PUBLISHED) {
            throw new PrestataireInvalidStateException(
                    "La fiche ne peut pas être renvoyée en revue depuis le statut " + prestataire.getStatus());
        }
        prestataire.setStatus(PrestataireStatus.IN_REVIEW);
        prestataireRepository.save(prestataire);
    }

    /**
     * Applique les modifications sur la fiche d'un prestataire.
     * Seuls les champs non-null du DTO sont écrits (nullValuePropertyMappingStrategy = IGNORE).
     *
     * @param id          identifiant du prestataire à modifier
     * @param dto         les champs à mettre à jour
     * @param utilisateur l'utilisateur connecté — utilisé pour vérifier la propriété de la fiche
     * @throws PrestataireNotFoundException si aucune fiche active ne correspond à cet id
     * @throws PrestataireForbiddenException si la fiche n'appartient pas à l'utilisateur (dont une
     *         fiche sans utilisateur : prestataire externe ajouté sans email)
     * @throws PrestataireInvalidStateException si c'est un prestataire externe : il n'a pas de fiche
     *         publique, seul son nom se corrige (voir {@link #renameMaFiche})
     */
    public void update(UUID id, PrestataireUpdateDto dto, Utilisateur utilisateur) {
        Prestataire prestataire = getById(id);
        if (prestataire.getDeletedAt() != null) {
            throw new PrestataireNotFoundException(id.toString());
        }
        if (prestataire.getUtilisateur() == null || !prestataire.getUtilisateur().getId().equals(utilisateur.getId())) {
            throw new PrestataireForbiddenException(id.toString());
        }
        ensureNotGuest(prestataire, "modifier sa fiche");
        prestataireMapper.updatePrestataire(prestataire, dto);
        prestataireRepository.save(prestataire);
    }

    /**
     * Charge le prestataire actif dont l'utilisateur lié a l'email donné.
     * Utilisé par le back-office pour retrouver la fiche associée à un token d'action en attente,
     * dont le payload ne porte que l'email du destinataire.
     *
     * @param email l'email de l'utilisateur propriétaire de la fiche
     * @return le prestataire correspondant
     * @throws PrestataireNotFoundException si aucune fiche active ne correspond à cet email
     */
    public Prestataire getByUtilisateurEmail(String email) {
        return prestataireRepository.findByUtilisateur_EmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new PrestataireNotFoundException(email));
    }

    /**
     * Vérifie si un slug est déjà utilisé par un prestataire existant.
     *
     * @param slug le slug à vérifier
     * @return {@code true} si le slug est déjà pris
     */
    public boolean existsBySlug(String slug) {
        return prestataireRepository.existsBySlug(slug);
    }

    /**
     * Indique si un utilisateur est un prestataire (fiche non supprimée), pour distinguer les
     * clients des prestataires parmi des utilisateurs.
     *
     * @param utilisateur l'utilisateur
     * @return {@code true} s'il a une fiche prestataire
     */
    public boolean isPrestataire(Utilisateur utilisateur) {
        return prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur).isPresent();
    }

    /**
     * Compte les prestataires rattachés à une sous-catégorie, supprimés compris.
     *
     * @param subcatKey la clé de la sous-catégorie
     * @return le nombre de prestataires qui l'utilisent
     */
    public long countUsingSubcategory(String subcatKey) {
        return prestataireRepository.countBySubcatKey(subcatKey);
    }

    /**
     * Résultat d'une création de fiche : la fiche créée et le mail d'onboarding à envoyer, une fois
     * la transaction commitée (voir {@link #sendOnboardingEmail}).
     *
     * @param prestataire     la fiche créée et persistée
     * @param onboardingEmail le mail d'onboarding à envoyer, ou {@code null} si aucun n'est dû à ce
     *                        stade (flow clé-en-main, voir {@link #createPrestataireCleEnMain})
     */
    public record CreationResult(Prestataire prestataire, @Nullable OnboardingEmail onboardingEmail) {}

    /**
     * Mail d'onboarding prêt à partir : tout est résolu dans la transaction, pour l'envoyer après
     * son commit.
     *
     * @param email        l'email du prestataire
     * @param greetingName le prénom utilisé pour la salutation
     * @param actionUrl    le lien d'activation
     */
    public record OnboardingEmail(String email, String greetingName, String actionUrl) {}

    /**
     * Crée une fiche prestataire vierge en flow clé-en-main — statut
     * {@link PrestataireStatus#WAITING_FOR_CREATION_SERVICE}. Le prestataire n'a jamais interagi
     * avec Sgilt à ce stade : aucune notification n'est due, le mail (avec lien d'activation)
     * part à la publication (voir {@link #publish}).
     *
     * @param utilisateur l'utilisateur déjà créé et lié à ce prestataire
     * @param slug        le slug public de la fiche
     * @param name        le nom du prestataire
     * @param categoryKey la clé de catégorie
     * @param subcatKey   la clé de sous-catégorie, qui appartient à la catégorie
     * @return la fiche créée, sans mail d'onboarding
     */
    public CreationResult createPrestataireCleEnMain(
            Utilisateur utilisateur, String slug, String name, String categoryKey, String subcatKey) {
        Prestataire prestataire = buildAndSave(
                utilisateur, slug, name, categoryKey, subcatKey,
                PrestataireStatus.WAITING_FOR_CREATION_SERVICE, PrestataireFlow.CREATION_CLE_EN_MAIN);
        return new CreationResult(prestataire, null);
    }

    /**
     * Crée une fiche prestataire vierge en flow autonome — statut {@link PrestataireStatus#DRAFT}
     * — et son lien d'activation (pour définir le mot de passe). Le mail qui le porte est à envoyer
     * par l'appelant une fois la transaction commitée (voir {@link #sendOnboardingEmail}), pour ne
     * jamais transmettre un lien dont le jeton n'aurait pas été écrit en base.
     *
     * @param utilisateur l'utilisateur déjà créé et lié à ce prestataire
     * @param slug        le slug public de la fiche
     * @param name        le nom du prestataire
     * @param categoryKey la clé de catégorie
     * @param subcatKey   la clé de sous-catégorie, qui appartient à la catégorie
     * @return la fiche créée et son mail d'onboarding à envoyer
     */
    public CreationResult createPrestataireAutonome(
            Utilisateur utilisateur, String slug, String name, String categoryKey, String subcatKey) {
        Prestataire prestataire = buildAndSave(
                utilisateur, slug, name, categoryKey, subcatKey,
                PrestataireStatus.DRAFT, PrestataireFlow.CREATION_AUTONOME);
        String actionUrl = actionLinkService.createLink(
                ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", utilisateur.getEmail()));
        return new CreationResult(prestataire,
                new OnboardingEmail(utilisateur.getEmail(), utilisateur.getFirstName(), actionUrl));
    }

    /**
     * Envoie le mail d'onboarding préparé à la création d'une fiche, à appeler une fois la
     * transaction de création commitée.
     *
     * @param onboardingEmail le mail à envoyer, ou {@code null} si aucun n'est dû
     * @return {@code true} si le mail a bien été délivré, ou si aucun n'était dû
     */
    public boolean sendOnboardingEmail(@Nullable OnboardingEmail onboardingEmail) {
        if (onboardingEmail == null) return true;
        return prestataireMailerService.sendPrestataireOnboardingEmail(
                onboardingEmail.email(), onboardingEmail.greetingName(), onboardingEmail.actionUrl());
    }

    /**
     * Indique si l'email saisi par un organisateur, pour un prestataire trouvé hors Sgilt, demande
     * d'ouvrir un compte (aucun prestataire ne le porte encore). À appeler avant
     * {@link #designateExternalPrestataire}, qui suppose le compte Keycloak déjà créé dans ce cas.
     *
     * @param email l'email saisi, normalisé (minuscules, sans espaces)
     * @return {@code true} si aucun compte Sgilt ne porte cet email
     * @throws GuestEmailUnavailableException si l'email est celui d'un compte Sgilt qui n'est pas un
     *         prestataire (client, admin)
     */
    public boolean requiresExternalOnboarding(String email) {
        if (prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(email).isPresent()) {
            return false;
        }
        ensureNotANonProAccount(email);
        return true;
    }

    /**
     * Prestataire désigné pour une réservation ajoutée par un organisateur, et l'invitation à lui
     * envoyer une fois la réservation créée (voir {@link #prepareExternalInvitation}).
     *
     * @param prestataire le prestataire de la réservation
     * @param invitation  l'invitation à envoyer, ou {@code null} s'il n'y en a pas (pas d'email,
     *                    prestataire déjà activé, clé-en-main pas encore publié)
     * @param activated   {@code true} si le prestataire a déjà activé son compte Sgilt (utilisateur
     *                    ACTIVE) : il est notifié de l'ajout
     */
    public record ExternalDesignation(Prestataire prestataire, @Nullable PendingInvitation invitation,
                                      boolean activated) {}

    /**
     * Invitation d'un prestataire externe, prête à partir.
     *
     * @param activationUrl le lien d'activation de son compte
     * @param reminder      {@code true} s'il avait déjà été invité (lien en attente, renouvelé)
     */
    public record PendingInvitation(String activationUrl, boolean reminder) {}

    /**
     * Désigne le prestataire d'une réservation ajoutée par un organisateur pour un prestataire
     * trouvé hors Sgilt, d'après l'email saisi, et prépare son invitation (envoyée une fois la
     * réservation créée, pour que le lien y mène) :
     * <ul>
     *   <li>sans email : un nouveau prestataire externe libre, sans utilisateur (chaque
     *       organisateur a le sien) ; pas d'invitation ;</li>
     *   <li>email d'un prestataire : ce prestataire ; s'il n'a pas encore activé son compte (lien
     *       d'activation en attente), ce lien, renouvelé, pour un rappel d'invitation ;</li>
     *   <li>sinon : un nouveau prestataire externe avec son utilisateur, dont le compte Keycloak a
     *       été créé par l'appelant (voir {@link #requiresExternalOnboarding}), et son lien
     *       d'activation, pour une première invitation.</li>
     * </ul>
     *
     * @param name  le nom saisi par l'organisateur (nom d'un nouveau prestataire externe)
     * @param email l'email saisi, normalisé (minuscules, sans espaces), ou {@code null}
     * @return le prestataire de la réservation et son invitation éventuelle
     * @throws GuestEmailUnavailableException si l'email est celui d'un compte Sgilt qui n'est pas un
     *         prestataire (client, admin)
     */
    public ExternalDesignation designateExternalPrestataire(String name, @Nullable String email) {
        if (email == null) {
            return new ExternalDesignation(createGuest(name, null), null, false);
        }
        Optional<Prestataire> pro = prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(email);
        if (pro.isPresent()) {
            if (pro.get().getUtilisateur().getStatus() == UtilisateurStatus.ACTIVE) {
                return new ExternalDesignation(pro.get(), null, true);
            }
            // pas encore activé : rappel avec son lien en attente ; aucun lien : clé-en-main pas
            // encore publié (son lien naîtra à la publication), rien
            PendingInvitation reminder = actionTokenService
                    .findOptionalPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, email)
                    .map(token -> new PendingInvitation(actionLinkService.rebuildLink(token), true))
                    .orElse(null);
            return new ExternalDesignation(pro.get(), reminder, false);
        }
        ensureNotANonProAccount(email);
        // le compte Keycloak vient d'être créé par l'appelant ; prénom et nom viendront à l'activation,
        // qui le passera ACTIVE
        Utilisateur utilisateur = utilisateurService.createInvitedUtilisateur("", "", email, null);
        String activationUrl = actionLinkService.createLink(ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", email));
        return new ExternalDesignation(createGuest(name, utilisateur), new PendingInvitation(activationUrl, false), false);
    }

    /**
     * Mail d'invitation d'un prestataire externe prêt à partir : tout est résolu dans la
     * transaction, pour l'envoyer après son commit (voir {@link #sendExternalInvitation}).
     *
     * @param prestataireId      le prestataire invité (journalisation)
     * @param email              l'email du prestataire
     * @param reminder           {@code true} s'il avait déjà été invité (rappel)
     * @param organizerFirstName le prénom de l'organisateur
     * @param organizerFullName  le prénom et le nom de l'organisateur
     * @param eventDate          la date de l'événement, ou {@code null} si elle n'est pas fixée
     * @param activationUrl      le lien d'activation, qui mène à la réservation
     */
    public record ExternalInvitationEmail(UUID prestataireId, String email, boolean reminder,
                                          String organizerFirstName, String organizerFullName,
                                          @Nullable LocalDate eventDate, String activationUrl) {}

    /**
     * Prépare le mail d'invitation du prestataire d'une réservation externe, à partir de
     * l'invitation préparée par {@link #designateExternalPrestataire} : son lien d'activation mène
     * à la réservation. À appeler dans la transaction, une fois la réservation créée ; le mail part
     * après son commit (voir {@link #sendExternalInvitation}).
     *
     * @param designation   le prestataire désigné et son invitation éventuelle
     * @param organizer     l'organisateur qui l'a ajouté
     * @param eventDate     la date de l'événement, ou {@code null} si elle n'est pas fixée
     * @param reservationId la réservation créée, où mène le lien
     * @return le mail à envoyer, ou {@code null} s'il n'y a pas d'invitation
     */
    public @Nullable ExternalInvitationEmail prepareExternalInvitation(
            ExternalDesignation designation, Utilisateur organizer, @Nullable LocalDate eventDate, UUID reservationId) {
        PendingInvitation invitation = designation.invitation();
        if (invitation == null) return null;
        Prestataire prestataire = designation.prestataire();
        String fullName = (organizer.getFirstName() + " " + organizer.getLastName()).trim();
        return new ExternalInvitationEmail(prestataire.getId(), prestataire.getUtilisateur().getEmail(),
                invitation.reminder(), organizer.getFirstName(), fullName, eventDate,
                invitation.activationUrl() + "&reservation=" + reservationId);
    }

    /**
     * Envoie le mail d'invitation d'un prestataire externe, à appeler une fois la transaction qui a
     * créé la réservation commitée. Un mail non délivré n'empêche pas l'ajout (la réservation est
     * utile à l'organisateur dès la saisie) : il est seulement journalisé.
     *
     * @param invitationEmail le mail préparé par {@link #prepareExternalInvitation}, ou {@code null}
     *                        s'il n'y en a pas
     */
    public void sendExternalInvitation(@Nullable ExternalInvitationEmail invitationEmail) {
        if (invitationEmail == null) return;
        boolean delivered = prestataireMailerService.sendPrestataireInvitationEmail(
                invitationEmail.email(), invitationEmail.reminder(), invitationEmail.organizerFirstName(),
                invitationEmail.organizerFullName(), invitationEmail.eventDate(), invitationEmail.activationUrl());
        if (!delivered) {
            log.warn("Invitation non délivrée pour le prestataire {}", invitationEmail.prestataireId());
        }
    }

    // Un compte Sgilt sans prestataire (client, admin) ne peut pas devenir un prestataire externe.
    private void ensureNotANonProAccount(String email) {
        if (utilisateurService.existsByEmailIgnoreCase(email)) {
            throw new GuestEmailUnavailableException(email, "compte Sgilt qui n'est pas un prestataire");
        }
    }

    // Crée un prestataire externe, sans catégorie ni sous-catégorie ; slug technique, jamais exposé.
    private Prestataire createGuest(String name, Utilisateur utilisateur) {
        return buildAndSave(utilisateur, "guest-" + UUID.randomUUID(), name, null, null,
                PrestataireStatus.GUEST, PrestataireFlow.AJOUT_ORGANISATEUR);
    }

    private Prestataire buildAndSave(
            Utilisateur utilisateur, String slug, String name, String categoryKey, String subcatKey,
            PrestataireStatus initialStatus, PrestataireFlow flow) {
        Prestataire prestataire = Prestataire.builder()
                .utilisateur(utilisateur)
                .slug(slug)
                .name(name)
                .categoryKey(categoryKey)
                .subcatKey(subcatKey)
                .status(initialStatus)
                .flow(flow)
                .build();

        return prestataireRepository.save(prestataire);
    }

    /**
     * Retourne le slug du prestataire lié à un utilisateur PRO.
     *
     * @param utilisateur l'utilisateur propriétaire du compte pro
     * @return le slug, ou {@code null} si aucun prestataire n'est encore lié
     */
    public String getSlugByUtilisateur(Utilisateur utilisateur) {
        return prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)
                .map(Prestataire::getSlug)
                .orElse(null);
    }

    /**
     * Lie un utilisateur à un prestataire lors du bootstrap du compte PRO.
     * Sans effet si le prestataire est déjà lié à cet utilisateur.
     *
     * @param slug        le slug du prestataire fourni via l'attribut KC {@code bootstrap_prestataire_slug}
     * @param utilisateur l'utilisateur authentifié à lier
     * @throws PrestataireNotFoundException si aucun prestataire actif ne correspond au slug
     * @throws PrestataireInvalidStateException si c'est un prestataire externe : il n'est jamais
     *         provisionné par ce chemin (sans email, il n'a même pas d'utilisateur)
     */
    public void linkBootstrapUtilisateur(String slug, Utilisateur utilisateur) {
        Prestataire prestataire = prestataireRepository.findBySlugAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new PrestataireNotFoundException(slug));
        ensureNotGuest(prestataire, "être lié par bootstrap");
        if (utilisateur.getId().equals(prestataire.getUtilisateur().getId())) return;
        prestataire.setUtilisateur(utilisateur);
        prestataireRepository.save(prestataire);
    }

    /**
     * Upload une image vers R2 pour le compte du prestataire connecté.
     * Retourne la clé de stockage du fichier uploadé.
     *
     * @param utilisateur l'utilisateur PRO connecté
     * @param file        le fichier image à uploader
     * @return le DTO contenant la clé R2 du fichier
     * @throws FileStorageException en cas d'erreur de communication avec R2
     */
    public MediaUploadDto uploadMedia(Utilisateur utilisateur, MultipartFile file) {
        try {
            String key = fileStorageService.upload(file, "uploads");
            return new MediaUploadDto(key);
        } catch (IOException e) {
            throw new FileStorageException("Erreur de stockage du média pour " + utilisateur.getEmail(), e);
        }
    }

    /**
     * Remplace la collection complète de médias du prestataire lié à l'utilisateur connecté.
     * Valide que la position 0 est bien de type IMAGE avant toute persistance.
     * Retourne la fiche complète à jour pour permettre au front de resynchroniser son state.
     *
     * @param utilisateur l'utilisateur PRO connecté
     * @param medias      la liste complète des médias à persister (remplacement total)
     * @return la fiche prestataire complète après sauvegarde
     * @throws MediasInvalidException     si la position 0 est absente ou n'est pas de type IMAGE
     * @throws PrestataireNotFoundException si aucun prestataire actif n'est lié à cet utilisateur
     * @throws PrestataireInvalidStateException si c'est un prestataire externe : il n'a pas de fiche
     *         publique
     */
    public PrestataireDetailDto updateMedias(Utilisateur utilisateur, List<MediaDto> medias) {
        boolean heroPresent = medias.stream()
                .anyMatch(m -> m.position() == 0 && m.type() == MediaType.IMAGE);
        if (!heroPresent) {
            throw new MediasInvalidException("La position 0 doit être une image principale (IMAGE)");
        }
        Prestataire prestataire = findPrestataire(utilisateur);
        ensureNotGuest(prestataire, "modifier ses médias");
        try {
            prestataire.setMedias(objectMapper.writeValueAsString(medias));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Échec de sérialisation des médias", e);
        }

        return prestataireMapper.toMetaDto(prestataireRepository.save(prestataire));
    }

    // ── Application de contenu généré (ex. génération IA) ─────────────────────
    // Chaque section expose un remplacement direct ; les sections liste exposent en plus un ajout
    // (concaténation à la liste existante). Les valeurs viennent de l'appelant — ce service ignore
    // leur origine (génération IA ou autre).

    /**
     * Remplace la baseline du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param baseline    la nouvelle valeur
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceBaseline(Prestataire prestataire, String baseline) {
        prestataire.setBaseline(baseline);
        return saveAndMap(prestataire);
    }

    /**
     * Remplace le résumé court du prestataire.
     *
     * @param prestataire      l'entité à mettre à jour
     * @param shortDescription la nouvelle valeur
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceShortDescription(Prestataire prestataire, String shortDescription) {
        prestataire.setShortDescription(shortDescription);
        return saveAndMap(prestataire);
    }

    /**
     * Remplace l'identité (citation + bio) du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param identity    la nouvelle identité
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceIdentity(Prestataire prestataire, IdentityDto identity) {
        prestataire.setIdentity(serializeJson(identity));
        return saveAndMap(prestataire);
    }

    /**
     * Remplace le texte de budget du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param budget      la nouvelle valeur
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceBudget(Prestataire prestataire, String budget) {
        prestataire.setBudget(serializeJson(budget));
        return saveAndMap(prestataire);
    }

    /**
     * Remplace intégralement la liste des offres du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param offerings   la nouvelle liste
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceOfferings(Prestataire prestataire, List<String> offerings) {
        prestataire.setOfferings(serializeJson(offerings));
        return saveAndMap(prestataire);
    }

    /**
     * Concatène des offres à la fin de la liste existante du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param offerings   les offres à ajouter
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto appendOfferings(Prestataire prestataire, List<String> offerings) {
        return replaceOfferings(prestataire, concat(parseJson(prestataire.getOfferings(), new TypeReference<>() {
        }), offerings));
    }

    /**
     * Remplace intégralement la liste des témoignages du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param testimonials la nouvelle liste
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceTestimonials(Prestataire prestataire, List<TestimonialDto> testimonials) {
        prestataire.setTestimonials(serializeJson(testimonials));
        return saveAndMap(prestataire);
    }

    /**
     * Concatène des témoignages à la fin de la liste existante du prestataire.
     *
     * @param prestataire  l'entité à mettre à jour
     * @param testimonials les témoignages à ajouter
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto appendTestimonials(Prestataire prestataire, List<TestimonialDto> testimonials) {
        return replaceTestimonials(prestataire, concat(parseJson(prestataire.getTestimonials(), new TypeReference<>() {
        }), testimonials));
    }

    /**
     * Remplace intégralement la liste des informations pratiques du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param details     la nouvelle liste
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceDetails(Prestataire prestataire, List<DetailDto> details) {
        prestataire.setDetails(serializeJson(details));
        return saveAndMap(prestataire);
    }

    /**
     * Concatène des informations pratiques à la fin de la liste existante du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param details     les informations à ajouter
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto appendDetails(Prestataire prestataire, List<DetailDto> details) {
        return replaceDetails(prestataire, concat(parseJson(prestataire.getDetails(), new TypeReference<>() {
        }), details));
    }

    /**
     * Remplace intégralement la FAQ du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param faq         la nouvelle liste
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto replaceFaq(Prestataire prestataire, List<FaqItemDto> faq) {
        prestataire.setFaq(serializeJson(faq));
        return saveAndMap(prestataire);
    }

    /**
     * Concatène des entrées de FAQ à la fin de la liste existante du prestataire.
     *
     * @param prestataire l'entité à mettre à jour
     * @param faq         les entrées à ajouter
     * @return la fiche complète après sauvegarde
     */
    public PrestataireDetailDto appendFaq(Prestataire prestataire, List<FaqItemDto> faq) {
        return replaceFaq(prestataire, concat(parseJson(prestataire.getFaq(), new TypeReference<>() {
        }), faq));
    }

    // ── Résolution du filtre exclusif ─────────────────────────────────────────

    private List<Prestataire> resolveFiltered(String categoryKey, List<String> subcatKeys) {
        if (subcatKeys != null && !subcatKeys.isEmpty()) {
            return prestataireRepository.findBySubcatKeyInAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(subcatKeys, PrestataireStatus.PUBLISHED);
        }
        if (categoryKey != null) {
            return prestataireRepository.findByCategoryKeyAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(categoryKey, PrestataireStatus.PUBLISHED);
        }
        return prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED);
    }

    private String resolveActiveCategoryKey(String categoryKey, List<String> subcatKeys, List<Prestataire> filtered) {
        if (categoryKey != null) return categoryKey;
        if (subcatKeys != null && !subcatKeys.isEmpty()) {
            // Dérivé depuis les résultats : tous les prestataires d'une même catégorie
            return filtered.stream()
                    .map(Prestataire::getCategoryKey)
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    // ── Lookup interne ────────────────────────────────────────────────────────

    /** Charge le prestataire actif lié à un utilisateur, ou lève une exception. */
    // Un prestataire externe (GUEST) n'a pas de fiche publique : ce qui la modifie lui est refusé (409).
    private void ensureNotGuest(Prestataire prestataire, String action) {
        if (prestataire.getStatus() == PrestataireStatus.GUEST) {
            throw new PrestataireInvalidStateException(
                    "Un prestataire externe ne peut pas " + action + " (prestataire " + prestataire.getId() + ")");
        }
    }

    private Prestataire findPrestataire(Utilisateur utilisateur) {
        return prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)
                .orElseThrow(() -> new PrestataireNotFoundException(utilisateur.getEmail()));
    }

    // ── JSONB pour l'application de contenu généré ─────────────────────────────

    private PrestataireDetailDto saveAndMap(Prestataire prestataire) {
        return prestataireMapper.toMetaDto(prestataireRepository.save(prestataire));
    }

    private <T> List<T> concat(List<T> existing, List<T> toAppend) {
        List<T> merged = new ArrayList<>(existing != null ? existing : List.of());
        merged.addAll(toAppend);
        return merged;
    }

    private <T> List<T> parseJson(String json, TypeReference<List<T>> typeRef) {
        if (json == null) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Échec de désérialisation JSONB", e);
        }
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Échec de sérialisation JSONB", e);
        }
    }

    // ── Compteurs ─────────────────────────────────────────────────────────────

    private Map<String, Long> buildCategoryCounts(List<Prestataire> all) {
        Map<String, Long> counts = new HashMap<>();
        counts.put("all", (long) all.size());
        all.forEach(p -> counts.merge(p.getCategoryKey(), 1L, Long::sum));
        return counts;
    }

    private Map<String, Long> buildSubcatCounts(List<Prestataire> all, String activeCategoryKey) {
        if (activeCategoryKey == null) return new HashMap<>();
        Map<String, Long> counts = new HashMap<>();
        all.stream()
                .filter(p -> activeCategoryKey.equals(p.getCategoryKey()))
                .forEach(p -> counts.merge(p.getSubcatKey(), 1L, Long::sum));
        return counts;
    }

    /**
     * Mappe les comptes par statut de réservation d'un prestataire en DTO de compteurs pour la
     * liste admin.
     *
     * @param prestataireId l'identifiant du prestataire
     * @return un DTO contenant les compteurs par statut
     */
    private PrestataireReservationCountsDto buildReservationCounts(UUID prestataireId) {
        Map<ReservationStatus, Integer> counts = reservationService.getStatusCountsByPrestataire(prestataireId);
        return new PrestataireReservationCountsDto(
                counts.getOrDefault(ReservationStatus.CONFIRMED, 0),
                counts.getOrDefault(ReservationStatus.IN_DISCUSSION, 0),
                counts.getOrDefault(ReservationStatus.NEW, 0),
                counts.getOrDefault(ReservationStatus.REFUSED_PRE_CONTACT, 0)
                        + counts.getOrDefault(ReservationStatus.REFUSED_POST_CONTACT, 0),
                counts.getOrDefault(ReservationStatus.CANCELED_BY_CLIENT_PRE_CONTACT, 0)
                        + counts.getOrDefault(ReservationStatus.CANCELED_BY_CLIENT_POST_CONTACT, 0)
                        + counts.getOrDefault(ReservationStatus.CANCELED_BY_CLIENT_POST_CONFIRMATION, 0)
                        + counts.getOrDefault(ReservationStatus.CANCELED_BY_PRO_POST_CONFIRMATION, 0),
                counts.getOrDefault(ReservationStatus.DONE, 0)
        );
    }
}
