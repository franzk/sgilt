/**
 * Composable — « accueil » de la personne : la cible du logo de l'en-tête (AppHeader) et du bouton
 * « Retour à l'accueil » de l'écran d'erreur (ErrorScreen).
 * - visiteur : la landing (/) ;
 * - prestataire : son espace (/pro), ou l'édition de sa fiche tant qu'elle est entièrement vide ;
 * - client : ses événements (/app).
 * Côté serveur et avant le montage, toujours / (l'état d'authentification n'est connu que côté client).
 */
import type { ComputedRef } from 'vue'
import { isMaFicheEmpty } from '~/data/prestataire/useMaFiche'

export function useHomeLink(): ComputedRef<string> {
  const { isAuthenticated, hasRole } = useKeycloak()

  const mounted = ref(false)
  onMounted(() => {
    mounted.value = true
  })

  // La fiche vient de l'état partagé useMaFiche : pas d'appel si elle est déjà chargée (ex. par
  // l'accueil /pro).
  const proFicheEmpty = ref(false)

  watch(
    () => mounted.value && isAuthenticated.value && hasRole('PRO'),
    async (isProAuthenticated) => {
      proFicheEmpty.value = isProAuthenticated ? await isMaFicheEmpty() : false
    },
    { immediate: true },
  )

  return computed(() => {
    if (!mounted.value || !isAuthenticated.value) return '/'
    if (hasRole('PRO')) return proFicheEmpty.value ? '/pro/page-edition' : '/pro'
    return '/app'
  })
}
