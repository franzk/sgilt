/**
 * Composable — fiche du prestataire connecté (GET /prestataires/ma-fiche), chargée une seule fois
 * et partagée par tout l'espace pro : middleware (redirection après connexion), AppHeader (lien du
 * logo), accueil /pro (image de fond), Ma page (récap), navigation et menu compte (prestataire
 * externe ou non).
 *
 * Le premier qui en a besoin appelle loadMaFiche() ; les suivants reçoivent la fiche déjà chargée,
 * ou attendent l'appel en cours au lieu d'en lancer un second. L'éditeur (/pro/page-edition)
 * travaille, lui, sur l'état usePrestataire : chacune de ses sauvegardes appelle invalidateMaFiche(),
 * et la fiche est rechargée au prochain loadMaFiche().
 *
 * État au niveau module, sans remise à zéro : connexion et déconnexion passent par une redirection
 * Keycloak, qui recharge la page et repart d'un état vide.
 */
import { fetchMaFiche } from './service/prestataireService'
import { isEmptyPrestataireFiche } from './ficheUtils'
import type { PrestataireDetail } from './domain/PrestataireDetail'

const fiche = ref<PrestataireDetail | null>(null)
/** Fiche absente ou périmée : le prochain loadMaFiche() rappelle le back. */
let stale = true
let pending: Promise<PrestataireDetail | null> | null = null

/**
 * Renvoie la fiche du prestataire connecté, en ne l'appelant au back que si elle n'est pas déjà
 * chargée et à jour. Un échec (null) n'est pas mis en cache : le prochain appel réessaie.
 */
export function loadMaFiche(): Promise<PrestataireDetail | null> {
  if (!stale) return Promise.resolve(fiche.value)
  pending ??= fetchMaFiche()
    .then((loaded) => {
      fiche.value = loaded
      stale = loaded === null
      return loaded
    })
    .finally(() => {
      pending = null
    })
  return pending
}

/** Marque la fiche comme périmée après une modification : rechargée au prochain loadMaFiche(). */
export function invalidateMaFiche(): void {
  stale = true
}

/**
 * Accueil du prestataire connecté : l'édition de sa fiche tant qu'elle est entièrement vide (fork
 * d'onboarding), son espace (/pro) sinon. Un prestataire externe (GUEST) n'a pas de fiche à
 * remplir : toujours son espace.
 */
export async function proHomePath(): Promise<'/pro' | '/pro/page-edition'> {
  const loaded = await loadMaFiche()
  const ficheToFill = !!loaded && loaded.status !== 'GUEST' && isEmptyPrestataireFiche(loaded)
  return ficheToFill ? '/pro/page-edition' : '/pro'
}

export function useMaFiche() {
  // En lecture seule pour les consommateurs : seul loadMaFiche() écrit la fiche.
  return {
    fiche: computed<PrestataireDetail | null>(() => fiche.value),
    // prestataire externe (sans fiche publique) ; false tant que la fiche n'est pas chargée
    isGuest: computed<boolean>(() => fiche.value?.status === 'GUEST'),
    loadMaFiche,
  }
}
