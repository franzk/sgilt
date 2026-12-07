package net.franzka.sgilt.core.evenement.dto;

import java.util.UUID;

/**
 * Réponse à l'ajout d'un prestataire trouvé hors Sgilt : la réservation créée, que le front ouvre.
 *
 * @param reservationId l'identifiant de la réservation créée
 */
public record AddExternalReservationResponse(UUID reservationId) {}
