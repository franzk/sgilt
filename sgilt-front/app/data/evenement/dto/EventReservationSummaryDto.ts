/**
 * DTO — contrat de réponse de l'API GET /events/:id/reservations
 */
export interface EventReservationSummaryDto {
  id: string
  prestataireId: string
  prestataireName: string
  // null : prestataire externe, sans fiche publique
  prestataireSlug?: string | null
  prestatairePhoto?: string | null
  category: string
  subcatKey: string
  status: string
  unreadNotesCount: number
  invitationFailed: boolean
}
