<!--
  Route parente des pages d'un événement (/app/events/{eventId}/…) : charge l'événement et le
  partage avec elles (useEventContext), le recharge à chaque navigation. Sur desktop, ajoute la
  sidebar à gauche de la page ; ailleurs, la page seule. Une page plein écran (meta `fullscreen`,
  ex. le scan des e-billets) n'a jamais la sidebar, une page peut aussi s'en passer (meta
  `eventSidebar: false`, ex. la fiche d'une réservation, pleine largeur comme côté prestataire).
-->
<template>
  <div class="event-shell">
    <EventSidebar
      v-if="isDesktop && event && !route.meta.fullscreen && route.meta.eventSidebar !== false"
      class="sidebar"
      :board-path="`/app/events/${eventId}`"
      show-reservations
      :reservations-count="reservationsCount"
      :show-public-page="!!event.publicPageStatus"
      :show-billetterie="!!event.billetterieEnabled"
    />
    <div class="center">
      <NuxtPage />
    </div>
  </div>
</template>

<script setup lang="ts">
import EventSidebar from '~/components/evenement/EventSidebar.vue'
import { provideEventContext } from '~/data/evenement/useEventContext'
import { CLOSED_RESERVATION_STATUSES } from '~/data/reservation/domain/ReservationStatus'

definePageMeta({ layout: 'app' })

const route = useRoute()
const { isDesktop } = useDevice()

const { eventId, event, rubriques, refresh } = provideEventContext(route.params.eventId as string)

useHead(computed(() => ({ title: event.value?.title ?? '' })))

// Nombre affiché sur « Réservations » dans la sidebar : les réservations ni refusées ni annulées.
const reservationsCount = computed(
  () =>
    rubriques.value
      .flatMap((rubrique) => rubrique.reservations)
      .filter((reservation) => !CLOSED_RESERVATION_STATUSES.includes(reservation.status)).length,
)

// Chaque navigation dans l'événement recharge ses données en arrière-plan : statuts et compteurs
// restent à jour après une action sur une réservation, sans faire disparaître la sidebar.
watch(
  () => route.path,
  () => refresh(),
)
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.event-shell {
  flex: 1;
  display: flex;

  .sidebar {
    flex-shrink: 0;
  }

  .center {
    flex: 1;
    display: flex;
    flex-direction: column;
    min-width: 0;
  }
}
</style>
