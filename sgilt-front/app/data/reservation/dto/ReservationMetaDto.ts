/**
 * DTO — en-tête d'une réservation côté client, tel que renvoyé par GET /user/reservations/{id}
 */
export interface ReservationMetaDto {
  id: string
  prestataireId: string
  prestataireName: string
  // null : prestataire externe, sans fiche publique
  prestataireSlug: string | null
  prestatairePhoto?: string | null
  category: string
  status: string
  unreadNotesCount: number
  invitationFailed: boolean
}
