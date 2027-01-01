/**
 * Types du tunnel public de demande : demande à un prestataire Sgilt (fiche → récap → coordonnées)
 * et ajout de son propre prestataire, trouvé hors Sgilt (prestataire externe), par les mêmes écrans.
 */
import type { EvenementRequest } from '~/types/evenement'
import type {
  ExternalPrestataireDraft,
  ExternalReservationStartStatus,
} from '~/data/evenement/domain/ExternalPrestataireDraft'

// Demande à un prestataire : le prestataire visé, le message qui lui est adressé et l'événement
// concerné. Le payload reste plat : les champs de l'événement sont au même niveau.
export interface DemandeRequest extends EvenementRequest {
  prestataireId: string
  prestataireMessage: string | null
}

// Demande d'un visiteur sans compte : les coordonnées s'ajoutent à la demande.
export interface OnboardingDemandeRequest extends DemandeRequest {
  firstName: string
  lastName: string
  email: string
  telephone: string | null
}

// Ajout d'un prestataire externe par un visiteur sans compte : l'événement, ses coordonnées et le
// prestataire (comme POST /user/events/{eventId}/reservations/externe en connecté). Rien n'est créé
// avant la confirmation du compte ; l'invitation du prestataire part après.
export interface OnboardingExterneRequest extends EvenementRequest {
  firstName: string
  lastName: string
  email: string
  telephone: string | null
  rubriqueKey: string
  prestataireName: string
  // null : prestataire libre (pas d'invitation).
  prestataireEmail: string | null
  status: ExternalReservationStartStatus
}

// Résumé de l'événement concerné par une demande.
export interface EvenementSummary {
  eventTypeLabel: string | null
  date: Date | undefined
  nbInvites: string
  ville: string
}

// Synthèse d'une demande (prestataire + événement) affichée avant et après l'envoi. Valeurs
// déjà résolues : après l'envoi, l'événement local est vidé, l'écran de confirmation
// travaille sur une copie figée.
export interface DemandeSummary {
  prestataireName: string
  prestataireImage: string
  // Ex. « Restauration · Traiteur ».
  prestataireCategoryLine: string
  evenement: EvenementSummary
  // Prestataire externe : pas de fiche, la vignette est celle du front (EXTERNAL_PRESTATAIRE_COVER)
  // et les textes parlent d'un ajout à l'événement, pas d'une demande.
  external?: boolean
}

// Ce qu'affiche l'écran de confirmation après l'envoi (copie figée, en mémoire seulement).
export interface DemandeConfirmation {
  summary: DemandeSummary
  email: string
}

export interface DemandeState {
  prestataireId: string | null
  prestataireName: string
  prestataireImage: string
  prestataireSlug: string
  prenom: string
  nom: string
  email: string
  telephone: string
  prestataireMessage?: string
  // Prestataire externe saisi dans le formulaire d'ajout : à la place de prestataireId.
  externe: ExternalPrestataireDraft | null
}
