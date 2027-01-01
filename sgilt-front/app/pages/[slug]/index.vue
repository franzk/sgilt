<!--
  Fiche publique d'un prestataire (/{slug}) : détails, choix d'une date, puis envoi d'une demande
  (écrans /{slug}/demande) ou ajout à un événement existant (fenêtre de finalisation).
  Slug inconnu : 404 (error.vue).
-->
<template>
  <PrestataireDetails
    v-if="prestataire"
    :prestataire="prestataire"
    :disableDate="disableDatePicker"
    @select="onSelect"
    @back="router.back()"
  />

  <FinalisationAddPrestataire
    v-if="prestataire"
    v-model:open="showFinalisation"
    :prestataire-name="prestataire.name"
    :prestataire-id="prestataire.id"
  />
</template>

<script setup lang="ts">
import PrestataireDetails from '~/components/prestataire/PrestataireDetails.vue'
import FinalisationAddPrestataire from '~/components/prestataire/FinalisationAddPrestataire.vue'
import type { PrestataireDetail } from '~/data/prestataire/domain/PrestataireDetail'
import { usePrestataire } from '~/data/prestataire/usePrestataire'

const router = useRouter()
const route = useRoute()
const slug = route.params.slug as string

const { prestataire, load } = usePrestataire()

// Slug inconnu : 404, la page d'erreur de l'application (error.vue) prend le relais. Cette route
// attrape toute URL à un segment : c'est aussi la 404 de toute adresse inconnue du type /xxx.
// La fiche passe par les données de useAsyncData, transmises du rendu serveur au client : sans
// valeur renvoyée, le client relance le chargement après l'affichage et lève la 404 ci-dessous
// avant d'avoir reçu la fiche.
const { data } = await useAsyncData(`prestataire-${slug}`, async () => {
  await load(slug)
  return prestataire.value
})
if (!data.value) throw createError({ statusCode: 404 })
prestataire.value = data.value

/**
 * Indexation conditionnée à la présence des deux champs SEO — pas de génération de repli, une
 * fiche sans meta title/description explicites reste hors des résultats de recherche.
 */
const isIndexable = computed(() => !!prestataire.value?.metaTitle && !!prestataire.value?.metaDescription)

// Le meta title custom est un override complet : titleTemplate désactivé, sans suffixe. Le nom en
// repli (pas de meta title renseigné) passe par le template global (« · Sgilt »). og:title est
// déduit du titre complet par le module SEO.
useHead({
  title: () => prestataire.value?.metaTitle || prestataire.value?.name || '',
  titleTemplate: computed(() => (prestataire.value?.metaTitle ? null : undefined)),
})

const { toUrl } = useImageUrl()
const ogImage = computed(() => {
  const ref = prestataire.value ? heroRef(prestataire.value.medias) : null
  return ref ? toUrl(ref) : undefined
})

useSeoMeta({
  description: () => prestataire.value?.metaDescription || undefined,
  ogDescription: () => prestataire.value?.metaDescription || undefined,
  ogImage: () => ogImage.value,
  robots: () => (isIndexable.value ? undefined : 'noindex, nofollow'),
})

const { currentFlow } = useFlow()
const disableDatePicker = computed(() => currentFlow.value === 'add-prestataire')

const showFinalisation = ref(false)
function onSelect(p: PrestataireDetail) {
  // Ajout à un événement existant : la demande part depuis la fenêtre de finalisation. Nouvel
  // événement (visiteur ou connecté) : les écrans de demande, les mêmes pour tous.
  if (currentFlow.value === 'add-prestataire') {
    showFinalisation.value = true
    return
  }

  navigateTo(`/${p.slug}/demande`)
}
</script>
