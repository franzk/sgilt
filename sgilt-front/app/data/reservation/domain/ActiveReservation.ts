import type { ReservationStatus } from './ReservationStatus'

export interface ActiveReservationItem {
  reservationId: string
  status: ReservationStatus
  evenementId: string
  evenementTitle: string
  // null : prestataire externe, sans fiche publique
  prestataireSlug: string | null
  prestataireName: string
  prestataireAvatar: string | null
}

export interface ActiveReservations {
  items: ActiveReservationItem[]
  hasConfirmed: boolean
}
