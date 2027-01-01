<!--
  Édition plein écran de la fiche du prestataire (/pro/page-edition, onglets edition / preview / ia),
  ouverte depuis le récap /pro/ma-page ; le bouton retour du hero y ramène. Réservée au
  prestataire Sgilt (middleware pro-profile, qui couvre aussi les onglets) : interdite au
  prestataire externe (GUEST), sans fiche publique.
-->
<template>
  <!-- Fiche entièrement vide : fork plein écran, aucun onglet n'a de sens tant qu'elle n'existe pas. -->
  <FicheOnboardingFork v-if="prestataire && showFork" @choose-manual="manualChosen = true" />

  <PrestataireDetails
    v-else-if="prestataire"
    :prestataire="prestataire"
    :display-mode="displayMode"
    @select="() => {}"
    @back="navigateTo('/pro/ma-page', { replace: true })"
  >
    <template #tabs>
      <PageEditionTabs />
    </template>
    <!-- Onglet IA : rien n'appartenant à la fiche (pas de sidebar réservation/soumission, pas de
         contenu fiche) — remplace intégralement la zone de contenu par défaut. -->
    <template v-if="isIaTab" #content>
      <NuxtPage />
    </template>
    <template v-else #main>
      <NuxtPage />
    </template>
  </PrestataireDetails>
</template>

<script setup lang="ts">
import PrestataireDetails from '~/components/prestataire/PrestataireDetails.vue'
import PageEditionTabs from '~/components/prestataire/PageEditionTabs.vue'
import FicheOnboardingFork from '~/components/prestataire/FicheOnboardingFork.vue'
import { isEmptyPrestataireFiche } from '~/data/prestataire/ficheUtils'
import type { DisplayMode } from '~/types/prestataire'

definePageMeta({ layout: 'default', middleware: 'pro-profile' })

const route = useRoute()
const currentUser = useCurrentUser()
const { prestataire, loadMaFiche } = usePrestataire()

/**
 * Choix explicite de remplissage manuel : déverrouille les 3 onglets sans attendre qu'un champ
 * soit réellement rempli. Non persisté à dessein — un rechargement réévalue uniquement l'état de
 * la fiche, donc re-présente le fork tant qu'aucun champ n'est rempli.
 */
const manualChosen = ref(false)

const isEmptyFiche = computed(() => (prestataire.value ? isEmptyPrestataireFiche(prestataire.value) : false))

const showFork = computed(() => isEmptyFiche.value && !manualChosen.value)

// L'onglet Preview affiche la fiche en lecture seule, chrome de réservation masqué
const displayMode = computed<DisplayMode>(() => {
  if (route.path === '/pro/page-edition/preview') return 'preview'
  if (route.path === '/pro/page-edition/ia') return 'IA'
  return 'edit'
})

const isIaTab = computed(() => displayMode.value === 'IA')

watch(
  () => currentUser.slug,
  (slug) => {
    if (slug) loadMaFiche()
  },
  { immediate: true },
)

// Aucune sous-route active (ex. arrivée directe sur /pro/page-edition, ou retour dessus via le
// logo sans que le composant ne remonte) : l'onglet Édition est celui par défaut. En `watch`
// plutôt qu'un simple `if` top-level, pour se redéclencher à chaque navigation vers le chemin nu,
// pas seulement au montage du composant (réutilisé entre les sous-routes edition/preview/ia).
watch(
  () => route.path,
  (path) => {
    if (path === '/pro/page-edition') {
      navigateTo('/pro/page-edition/edition', { replace: true })
    }
  },
  { immediate: true },
)
</script>
