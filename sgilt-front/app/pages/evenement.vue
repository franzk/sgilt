<!--
  Route parente des pages de l'événement local (parcours public) : sur desktop, ajoute la sidebar
  (Accueil seul) à gauche de la page ; ailleurs, la page seule. Pendant de /app/events/:eventId.
-->
<template>
  <div class="event-shell">
    <EventSidebar
      v-if="isDesktop && localEvent.eventType"
      class="sidebar"
      board-path="/evenement"
    />
    <div class="center">
      <NuxtPage />
    </div>
  </div>
</template>

<script setup lang="ts">
import EventSidebar from '~/components/evenement/EventSidebar.vue'

definePageMeta({ layout: 'evenement' })

const { isDesktop } = useDevice()
const { localEvent } = useLocalEvent()
</script>

<style scoped lang="scss">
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
