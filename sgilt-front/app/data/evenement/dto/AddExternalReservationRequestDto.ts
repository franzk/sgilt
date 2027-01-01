/**
 * DTO — corps de POST /user/events/{eventId}/reservations/externe : ajout d'un prestataire trouvé
 * hors Sgilt à l'événement, avec le statut de départ choisi par l'organisateur.
 */
import type { ExternalReservationStartStatus } from '~/data/evenement/domain/ExternalPrestataireDraft'

export interface AddExternalReservationRequestDto {
  rubriqueKey: string
  prestataireName: string
  // null : prestataire libre (pas d'invitation).
  prestataireEmail: string | null
  status: ExternalReservationStartStatus
}

export interface AddExternalReservationResponseDto {
  reservationId: string
}
