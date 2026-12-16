package net.franzka.sgilt.core.admin.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.onboarding.mapper.OnboardingMapper;
import net.franzka.sgilt.core.onboarding.dto.OnboardingPendingDto;
import net.franzka.sgilt.core.onboarding.service.OnboardingSessionService;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.exception.PrestataireInvalidStateException;
import net.franzka.sgilt.core.prestataire.dto.PrestataireOnboardingPendingDto;
import net.franzka.sgilt.core.prestataire.mapper.PrestataireMapper;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Service métier pour le suivi et la relance des onboardings prestataire en attente
 * (lien envoyé par email, pas encore cliqué) depuis le back-office admin.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AdminOnboardingService {

    private final ActionTokenService actionTokenService;
    private final PrestataireService prestataireService;
    private final PrestataireMapper prestataireMapper;
    private final OnboardingSessionService onboardingSessionService;
    private final OnboardingMapper onboardingMapper;

    /**
     * Liste tous les prestataires dont l'onboarding est en attente — le lien envoyé par email n'a
     * pas encore été cliqué, quel que soit son état d'expiration.
     *
     * @return la liste des onboardings en attente
     */
    public List<PrestataireOnboardingPendingDto> listPendingOnboardings() {
        return actionTokenService.findAllByType(ActionType.PRESTATAIRE_ONBOARDING).stream()
                .map(this::toPendingDto)
                .toList();
    }

    /**
     * Renvoie le mail d'activation à un prestataire dont l'onboarding est en attente, en
     * réinitialisant la période de validité du lien.
     * Un pending token peut exister sur une fiche déjà PUBLISHED (cas clé-en-main : le token n'est
     * créé qu'à la publication, voir {@link PrestataireService#publish}) — dans ce cas le mail
     * inclut aussi le lien vers la page, déjà en ligne.
     * Un prestataire externe ({@link PrestataireStatus#GUEST}) n'est pas relancé d'ici : son
     * invitation est pilotée par l'organisateur qui l'a ajouté.
     *
     * @param prestataireId identifiant du prestataire dont l'onboarding doit être relancé
     * @return {@code true} si l'envoi a réussi, {@code false} si l'appel au mailer a échoué
     * @throws jakarta.persistence.EntityNotFoundException si aucun onboarding n'est en attente pour ce prestataire
     * @throws PrestataireInvalidStateException si le prestataire est un prestataire externe
     */
    public boolean resendOnboardingEmail(UUID prestataireId) {
        Prestataire prestataire = prestataireService.getById(prestataireId);
        if (prestataire.getStatus() == PrestataireStatus.GUEST) {
            throw new PrestataireInvalidStateException(
                    "L'invitation d'un prestataire externe est relancée par l'organisateur, pas depuis le back-office");
        }
        log.info("resendOnboardingEmail — relance de l'onboarding prestataire pour {}", prestataire.getUtilisateur().getEmail());
        return prestataireService.relaunchOnboarding(prestataire);
    }

    /**
     * Liste les sessions d'onboarding utilisateur (client) en attente — le lien envoyé par email
     * n'a pas encore été utilisé pour finaliser la création du compte.
     *
     * @return la liste des sessions en attente
     */
    public List<OnboardingPendingDto> listPendingUserOnboardings() {
        return onboardingSessionService.listPending().stream()
                .map(pending -> onboardingMapper.toPendingDto(pending.onboarding(), pending.content()))
                .toList();
    }

    private PrestataireOnboardingPendingDto toPendingDto(ActionToken actionToken) {
        String email = (String) actionTokenService.readPayload(actionToken).get("email");
        Prestataire prestataire = prestataireService.getByUtilisateurEmail(email);

        return prestataireMapper.toOnboardingPendingDto(
                prestataire, actionToken.getCreatedAt(), actionToken.getExpiresAt());
    }
}
