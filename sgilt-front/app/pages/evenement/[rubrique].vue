<!--
  Page d'une rubrique de l'événement du parcours public (/evenement/:rubrique, ex. « Lieu ») :
  présentation, recherche de prestataires, ajout de son propre prestataire, inspirations. L'état
  de l'événement vit dans le navigateur (useLocalEvent) ; une rubrique inconnue renvoie à
  /evenement.
-->
<template>
  <!-- Pas de slot #reservations : l'événement local n'a jamais de réservation (le parcours public
       s'arrête à la demande), la section garde son message « aucune réservation ». -->
  <EventRubriqueDetail
    v-if="rubriqueKey"
    :rubrique-key="rubriqueKey"
    :event-type="eventTypeKey(localEvent.eventType)"
    @back="navigateTo('/evenement')"
    @search="(path) => navigateTo(path)"
    @open-provider="(slug) => navigateTo(`/${slug}`)"
    @add-own-prestataire="navigateTo(`/evenement/ajouter-prestataire?rubrique=${rubriqueKey}`)"
  />
</template>

<script setup lang="ts">
import EventRubriqueDetail from '~/components/evenement/EventRubriqueDetail.vue'
import { eventTypeKey } from '~/types/evenement'

definePageMeta({ layout: 'evenement' })

const route = useRoute()
const { localEvent } = useLocalEvent()

// ── Rubrique ─────────────────────────────────────────────────────────────────
// Clé absente des rubriques de l'événement (URL tapée à la main) : retour à l'event board.
const rubriqueKey = computed(() => {
  const raw = route.params.rubrique
  return localEvent.rubriques.find((rubrique) => rubrique.key === raw)?.key ?? null
})

if (!rubriqueKey.value) {
  await navigateTo('/evenement', { replace: true })
}
</script>
