/**
 * Domaine — statuts possibles d'une réservation
 */
export type ReservationStatus =
  | 'nouvelle'
  | 'en_discussion'
  | 'confirmee'
  | 'refusee'
  | 'annulee'
  | 'realisee'

// Les statuts se répartissent en trois phases, pour l'événement du client :
// en cours (le prestataire n'a pas encore confirmé)…
export const ONGOING_RESERVATION_STATUSES: ReservationStatus[] = ['nouvelle', 'en_discussion']
// … réservée (confirmée, ou prestation réalisée)…
export const RESERVED_RESERVATION_STATUSES: ReservationStatus[] = ['confirmee', 'realisee']
// … close (ne compte plus pour l'événement).
export const CLOSED_RESERVATION_STATUSES: ReservationStatus[] = ['refusee', 'annulee']
