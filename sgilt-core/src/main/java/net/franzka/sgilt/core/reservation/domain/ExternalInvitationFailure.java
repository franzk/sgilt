package net.franzka.sgilt.core.reservation.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Raison pour laquelle le prestataire externe saisi par un visiteur, à la création de son événement,
 * n'a pas pu être créé avec son email : la réservation est ajoutée sans email (personne n'est
 * invité), et une note système l'explique à l'organisateur.
 */
@Getter
@RequiredArgsConstructor
public enum ExternalInvitationFailure {
    /** L'email est celui d'un compte Sgilt qui n'est pas un prestataire (client, admin). */
    EMAIL_UNAVAILABLE("feed.system.invitation-failed.email-unavailable"),
    /** Erreur technique pendant la création du prestataire (Keycloak, base). */
    TECHNICAL_ERROR("feed.system.invitation-failed.technical");

    /** Clé du texte de la note système, côté front. */
    private final String generatedKey;
}
