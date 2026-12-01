<!--
  Sidebar desktop d'un événement : navigation (Accueil, Réservations avec le nombre de réservations
  non annulées, Page publique, Billetterie), l'entrée active déduite de l'URL. L'événement lui-même
  (bandeau) et ses rubriques sont sur l'accueil (EventBoardDesktop). Partagée par l'événement en
  base (/app/events/{eventId}) et l'événement local (/evenement, Accueil seul) : les liens partent
  du chemin du board.
-->
<template>
  <aside class="event-sidebar">
    <nav class="nav">
      <NuxtLink :to="boardPath" class="item" :class="{ active: activeKey === HOME_KEY }">
        <Home2Icon class="item-icon" />
        <span class="label">{{ $t('nav.home') }}</span>
      </NuxtLink>
      <NuxtLink
        v-if="showReservations"
        :to="`${boardPath}/${RESERVATIONS_KEY}`"
        class="item"
        :class="{ active: activeKey === RESERVATIONS_KEY }"
      >
        <CalendarIcon class="item-icon" />
        <span class="label">{{ $t('nav.reservations') }}</span>
        <span v-if="reservationsCount" class="count">{{ reservationsCount }}</span>
      </NuxtLink>
      <NuxtLink
        v-if="showPublicPage"
        :to="`${boardPath}/${PUBLIC_PAGE_KEY}`"
        class="item"
        :class="{ active: activeKey === PUBLIC_PAGE_KEY }"
      >
        <GlobalIcon class="item-icon" />
        <span class="label">{{ $t('evenement.page-publique.title') }}</span>
      </NuxtLink>
      <NuxtLink
        v-if="showBilletterie"
        :to="`${boardPath}/${BILLETTERIE_KEY}`"
        class="item"
        :class="{ active: activeKey === BILLETTERIE_KEY }"
      >
        <TicketIcon class="item-icon" />
        <span class="label">{{ $t('evenement.billetterie.title') }}</span>
      </NuxtLink>
    </nav>
  </aside>
</template>

<script setup lang="ts">
import { CalendarIcon, GlobalIcon, Home2Icon, TicketIcon } from '@remixicons/vue/line'

const HOME_KEY = 'accueil'
// Aussi le segment d'URL de l'écran (/reservations).
const RESERVATIONS_KEY = 'reservations'
// Aussi le segment d'URL de l'écran (/page-publique).
const PUBLIC_PAGE_KEY = 'page-publique'
// Aussi le segment d'URL de l'écran (/billetterie).
const BILLETTERIE_KEY = 'billetterie'

const props = defineProps<{
  // Chemin du board de l'événement, base de tous les liens.
  boardPath: string
  // Entrée « Réservations » : absente quand l'événement n'en a jamais (public).
  showReservations?: boolean
  // Nombre affiché sur « Réservations » (réservations non annulées) ; rien à 0.
  reservationsCount?: number
  // Entrée « Page publique » : seulement dans l'espace connecté, si le back-office l'a activée.
  showPublicPage?: boolean
  // Entrée « Billetterie » : seulement dans l'espace connecté, si le back-office l'a activée.
  showBilletterie?: boolean
}>()

const route = useRoute()

// Entrée en surbrillance, d'après le premier segment de l'URL :
// Réservations sur leur liste (/reservations, /reservations/:id),
// Page publique sur son écran (/page-publique), Billetterie sur le sien (/billetterie),
// Accueil sinon (dont les rubriques, ouvertes depuis l'accueil).
const activeKey = computed(() => {
  const [section] = route.path.slice(props.boardPath.length + 1).split('/')
  if (section === RESERVATIONS_KEY) return RESERVATIONS_KEY
  if (section === PUBLIC_PAGE_KEY) return PUBLIC_PAGE_KEY
  if (section === BILLETTERIE_KEY) return BILLETTERIE_KEY
  return HOME_KEY
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.event-sidebar {
  position: sticky;
  // Sous le header et, s'il est affiché, le bandeau (--banner-offset, posé par le layout).
  top: calc(#{$app-header-height} + var(--banner-offset, 0rem));
  display: flex;
  flex-direction: column;
  width: 18rem;
  height: $viewport-below-header;
  padding: $spacing-m;
  overflow-y: auto;
  border-right: 1px solid $divider-color;
  background: $surface-white;

  .nav {
    display: flex;
    flex-direction: column;
    gap: $spacing-xxs;

    .item {
      display: flex;
      align-items: center;
      gap: $spacing-s;
      padding: $spacing-s;
      border-radius: $radius-md;
      color: $text-primary;
      text-decoration: none;
      transition: background 120ms ease;

      &:hover {
        background: $surface-soft;
      }

      &.active {
        background: rgba($brand-accent, 0.15);
      }

      .item-icon {
        flex-shrink: 0;
        width: 1.375rem;
        height: 1.375rem;
      }

      .label {
        font-size: 0.95rem;
        font-weight: 600;
      }

      .count {
        min-width: 1.5rem;
        margin-left: auto;
        padding: 0 $spacing-xs;
        border-radius: 999px;
        background: $brand-accent;
        color: $brand-primary;
        font-size: 0.8rem;
        font-weight: 700;
        line-height: 1.5rem;
        text-align: center;
      }
    }
  }
}
</style>
