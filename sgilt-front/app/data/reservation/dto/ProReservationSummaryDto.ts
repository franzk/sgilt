/**
 * DTO — résumé d'une réservation côté prestataire (listes de l'accueil /pro, Réservations, Calendrier).
 */
export interface ProReservationSummaryDto {
  id: string
  evenementTitre: string
  evenementType: string | null
  clientFirstName: string
  clientLastName: string
  image: string | null
  datePrestation: string
  statut: string
  unreadNotesCount: number
}
