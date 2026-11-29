/**
 * Domaine — résumé d'une réservation côté prestataire : de quoi afficher une ligne
 * (client, titre de l'événement, date, statut) dans l'accueil /pro, Réservations et Calendrier.
 */
import type { ReservationStatus } from './ReservationStatus'

export interface ProReservationSummary {
  id: string
  titre: string
  eventType?: string
  clientFirstName: string
  clientLastName: string
  date: Date
  statut: ReservationStatus
  image?: string
  unreadNotesCount: number
}
