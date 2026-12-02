/**
 * Composable — quelques prestataires suggérés pour des sous-catégories (inspirations d'une rubrique,
 * idées de l'accueil de l'événement). Relance la recherche quand les sous-catégories changent ; seule
 * la dernière recherche lancée est retenue. Côté client seulement : jamais rendu en SSR.
 */
import type { Ref } from 'vue'
import type { PrestataireCardDetail } from '~/data/prestataire/domain/PrestataireCardDetail'
import { searchPrestataires } from '~/data/prestataire/service/prestataireService'
import { ALL_CATEGORY_KEY } from '~/utils/constants'

export function usePrestataireSuggestions(
  // Sous-catégories cherchées : vide, tout le catalogue ; null, pas encore connues (chargement).
  subcatKeys: () => string[] | null,
  count: number,
): { providers: Ref<PrestataireCardDetail[]>; loading: Ref<boolean> } {
  const providers = ref<PrestataireCardDetail[]>([])
  const loading = ref(true)
  // Seule la dernière recherche lancée est affichée (les sous-catégories peuvent changer en cours).
  let lastRequest = 0

  async function load(keys: string[] | null): Promise<void> {
    const request = ++lastRequest
    loading.value = true
    if (!keys) return
    try {
      const { results } = await searchPrestataires({ categoryKey: ALL_CATEGORY_KEY, subcatKeys: keys })
      if (request === lastRequest) providers.value = results.slice(0, count)
    } catch (e) {
      console.error(e)
    } finally {
      if (request === lastRequest) loading.value = false
    }
  }

  onMounted(() => {
    watch(subcatKeys, load, { immediate: true })
  })

  return { providers, loading }
}
