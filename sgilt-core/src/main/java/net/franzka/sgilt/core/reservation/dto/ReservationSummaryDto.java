package net.franzka.sgilt.core.reservation.dto;

import java.util.UUID;

/**
 * Résumé d'une réservation, pour la liste des réservations d'un événement.
 *
 * @param prestataireSlug le slug de la fiche publique du prestataire, {@code null} pour un
 *                        prestataire externe (sans fiche publique)
 * @param invitationFailed  prestataire externe ajouté sans son e-mail, faute d'avoir pu l'inviter
 */
public record ReservationSummaryDto(
        UUID id,
        UUID prestataireId,
        String prestataireName,
        String prestataireSlug,
        String prestatairePhoto,
        String category,
        String subcatKey,
        String rubriqueKey,
        String status,
        int unreadNotesCount,
        boolean invitationFailed
) {}
