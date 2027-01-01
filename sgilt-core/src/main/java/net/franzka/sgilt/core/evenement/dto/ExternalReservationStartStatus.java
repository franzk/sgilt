package net.franzka.sgilt.core.evenement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;

/**
 * Statut de départ, choisi par l'organisateur, de la réservation d'un prestataire trouvé hors
 * Sgilt. Reçu sous le nom du statut côté front (« nouvelle », « en_discussion », « confirmee »).
 */
@Getter
@RequiredArgsConstructor
public enum ExternalReservationStartStatus {
    /** « Je dois encore le contacter ». */
    @JsonProperty("nouvelle")
    NOUVELLE(ReservationStatus.NEW),
    /** « On est en discussion ». */
    @JsonProperty("en_discussion")
    EN_DISCUSSION(ReservationStatus.IN_DISCUSSION),
    /** « C'est réservé ». */
    @JsonProperty("confirmee")
    CONFIRMEE(ReservationStatus.CONFIRMED);

    private final ReservationStatus reservationStatus;
}
