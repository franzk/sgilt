/**
 * API — onboarding d'un visiteur (demande à un prestataire, ajout de son prestataire externe) et
 * activation des comptes (vérification du lien, choix du mot de passe).
 */
import { apiFetch } from '~/composables/useApi'
import type { OnboardingDemandeRequest, OnboardingExterneRequest } from '~/types/demande'
import type {
  ConfirmAccountRequestDto,
  ConfirmAccountResponseDto,
  VerifyTokenResponseDto,
} from '../dto/OnboardingDto'

// Onboarding par demande unique (fiche d'un prestataire) : le back construit l'événement complet.
export async function submitOnboarding(body: OnboardingDemandeRequest): Promise<void> {
  await apiFetch('/onboarding/demande', { method: 'POST', body })
}

// Onboarding par ajout d'un prestataire externe : même session, la réservation et l'invitation du
// prestataire ne sont créées qu'à la confirmation du compte.
export async function submitOnboardingExterne(body: OnboardingExterneRequest): Promise<void> {
  await apiFetch('/onboarding/externe', { method: 'POST', body })
}

export async function verifyOnboardingToken(token: string): Promise<VerifyTokenResponseDto> {
  return apiFetch<VerifyTokenResponseDto>('/onboarding/verify', { query: { token } })
}

export async function confirmOnboardingAccount(
  body: ConfirmAccountRequestDto,
): Promise<ConfirmAccountResponseDto> {
  return apiFetch<ConfirmAccountResponseDto>('/onboarding/confirm-account', {
    method: 'POST',
    body,
  })
}
