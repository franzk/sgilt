/**
 * DTO — détail d'une réservation côté prestataire : la réservation, l'événement complet et les
 * coordonnées du client.
 */
export interface ProReservationDetailDto {
  id: string
  statut: string
  category: string
  prestataireName: string
  prestatairePhoto: string | null
  evenementTitre: string
  evenementType: string | null
  evenementImagePath: string | null
  evenementDate: string | null
  evenementVille: string | null
  evenementId: string
  evenementLieu: string | null
  evenementNbInvites: string | null
  evenementAmbiance: string | null
  evenementMomentCle: string | null
  evenementDescription: string | null
  evenementNotePartagee: string | null
  evenementLastUpdateDate: string | null
  clientFirstName: string
  clientLastName: string
  clientPhone: string | null
  clientEmail: string
}
