/**
 * Domaine — résumé d'une réservation pour l'affichage en liste
 */
import type { ReservationStatus } from './ReservationStatus'

export interface ReservationSummary {
  id: string
  prestataireId: string
  prestataireName: string
  // Absent pour un prestataire externe (sans fiche publique) ; côté prestataire, non renseigné
  prestataireSlug?: string
  prestatairePhoto?: string
  category: string
  status: ReservationStatus
  unreadNotesCount: number
  // Prestataire externe ajouté sans son e-mail, faute d'avoir pu l'inviter (adresse d'un compte qui
  // n'est pas un prestataire, erreur technique) : la note « Invitation impossible » l'explique
  invitationFailed: boolean
}
