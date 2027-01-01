/**
 * Composable — « accueil » de la personne : la cible du logo de l'en-tête (AppHeader) et du bouton
 * « Retour à l'accueil » de l'écran d'erreur (ErrorScreen).
 * - visiteur : la landing (/) ;
 * - prestataire : son espace (/pro), ou l'édition de sa fiche tant qu'elle est entièrement vide
 *   (jamais pour un prestataire externe, qui n'a pas de fiche : voir proHomePath) ;
 * - client : ses événements (/app).
 * Côté serveur et avant le montage, toujours / (l'état d'authentification n'est connu que côté client).
 */
import type { ComputedRef } from 'vue'
import { proHomePath } from '~/data/prestataire/useMaFiche'

export function useHomeLink(): ComputedRef<string> {
  const { isAuthenticated, hasRole } = useKeycloak()

  const mounted = ref(false)
  onMounted(() => {
    mounted.value = true
  })

  // La fiche vient de l'état partagé useMaFiche : pas d'appel si elle est déjà chargée (ex. par
  // l'accueil /pro).
  const proHome = ref<string>('/pro')

  watch(
    () => mounted.value && isAuthenticated.value && hasRole('PRO'),
    async (isProAuthenticated) => {
      proHome.value = isProAuthenticated ? await proHomePath() : '/pro'
    },
    { immediate: true },
  )

  return computed(() => {
    if (!mounted.value || !isAuthenticated.value) return '/'
    if (hasRole('PRO')) return proHome.value
    return '/app'
  })
}
