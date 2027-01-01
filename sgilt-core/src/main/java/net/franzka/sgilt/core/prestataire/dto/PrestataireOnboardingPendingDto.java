package net.franzka.sgilt.core.prestataire.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO d'une fiche prestataire dont l'onboarding est en attente — le lien envoyé par email n'a
 * pas encore été cliqué (le token d'action correspondant existe toujours en base).
 * {@code guest} : prestataire externe invité par un organisateur ; sa relance revient à
 * l'organisateur, pas au back-office.
 */
public record PrestataireOnboardingPendingDto(
        UUID prestataireId,
        String prestataireName,
        String email,
        Instant linkSentAt,
        Instant linkExpiresAt,
        boolean guest
) {}
