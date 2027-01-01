/**
 * DTO — onboarding prestataire en attente, tel que renvoyé par GET /admin des onboardings en
 * attente. `guest` : prestataire externe invité par un organisateur.
 */
export interface PrestataireOnboardingPendingDto {
  prestataireId: string
  prestataireName: string
  email: string
  linkSentAt: string
  linkExpiresAt: string
  guest: boolean
}
