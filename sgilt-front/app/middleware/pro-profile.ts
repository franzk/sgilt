/**
 * Middleware des pages de profil de l'espace pro : chacune est réservée à un type de prestataire,
 * l'autre est renvoyé vers son accueil (/pro), sans message. Seul endroit où ces règles vivent.
 *  - Ma page (/pro/ma-page) et l'édition de fiche (/pro/page-edition et ses onglets) : prestataire
 *    Sgilt seulement — un prestataire externe (GUEST) n'a pas de fiche publique ;
 *  - Mon profil (/pro/mon-profil) : prestataire externe seulement.
 * Fiche introuvable (échec du chargement) : on laisse passer, la page affiche son état.
 */
import { loadMaFiche } from '~/data/prestataire/useMaFiche'

export default defineNuxtRouteMiddleware(async (to) => {
  const fiche = await loadMaFiche()
  if (!fiche) return

  const isGuest = fiche.status === 'GUEST'
  // Par le nom de la route, pas son chemin : /pro/mon-profil/ (barre finale) est la même page
  const isGuestPage = to.name === 'pro-mon-profil'
  if (isGuest !== isGuestPage) return navigateTo('/pro', { replace: true })
})
