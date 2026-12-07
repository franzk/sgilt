export interface ActiveReservationItemDto {
  reservationId: string
  status: string
  evenementId: string
  evenementTitle: string
  // null : prestataire externe, sans fiche publique
  prestataireSlug: string | null
  prestataireName: string
  prestataireAvatar: string | null
}

export interface ActiveReservationsDto {
  items: ActiveReservationItemDto[]
  hasConfirmed: boolean
}
