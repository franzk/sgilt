/**
 * Domain — onboarding prestataire en attente, listé au back-office (lien d'activation pas encore
 * utilisé). `guest` : prestataire externe invité par un organisateur, dont la relance revient à
 * l'organisateur (pas de relance depuis le BO).
 */
export interface PrestataireOnboardingPending {
  prestataireId: string
  prestataireName: string
  email: string
  linkSentAt: string
  linkExpiresAt: string
  guest: boolean
}
