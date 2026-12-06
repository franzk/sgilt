/**
 * Domaine — prestataire trouvé hors Sgilt (prestataire externe), tel que l'organisateur l'ajoute à
 * son événement : son nom, son e-mail s'il le connaît (le prestataire est alors invité à suivre la
 * réservation), où en est l'organisateur avec lui (statut de départ de la réservation) et la
 * rubrique où la ranger.
 */
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'

// Statuts de départ proposés à l'organisateur : en attente de contact, en discussion, réservé.
export type ExternalReservationStartStatus = Extract<
  ReservationStatus,
  'nouvelle' | 'en_discussion' | 'confirmee'
>

// Dans l'ordre d'affichage du formulaire : le cas le plus courant (déjà réservé) d'abord.
export const EXTERNAL_RESERVATION_START_STATUSES: ExternalReservationStartStatus[] = [
  'confirmee',
  'en_discussion',
  'nouvelle',
]

export interface ExternalPrestataireDraft {
  name: string
  // null : prestataire libre, que personne n'est invité à rejoindre.
  email: string | null
  status: ExternalReservationStartStatus
  rubriqueKey: string
}
