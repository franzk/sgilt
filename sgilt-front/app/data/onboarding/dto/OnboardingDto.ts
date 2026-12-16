/**
 * DTO — échanges de la page d'atterrissage des liens reçus par email (/onboarding/verify) :
 * vérification du lien, puis confirmation du compte.
 */
export interface VerifyTokenResponseDto {
  email: string
  setPasswordToken: string
}

export type OnboardingFlow = 'CLIENT' | 'PRESTATAIRE'

export interface TokenExpiredResponseDto {
  flow: OnboardingFlow | null
}

export interface ConfirmAccountRequestDto {
  setPasswordToken: string
  password: string
  acceptedTerms: boolean
  // réservation où atterrir (lien d'invitation d'un prestataire externe), ou null
  reservationId: string | null
}

export interface ConfirmAccountResponseDto {
  loginUrl: string
}
