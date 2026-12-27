<!--
  Onglet « Réservations » de l'espace prestataire (/pro/reservations) : ses réservations, filtrées
  par ce qu'il a à faire. Le filtre est porté par l'URL : rien (ou ?filtre=a-contacter) pour les
  nouvelles demandes, ?filtre=a-conclure, ?filtre=toutes. Seules les réservations à traiter sont
  chargées d'office ; toutes ne sont chargées qu'à la sélection du filtre « Toutes ». Liste groupée
  par mois de prestation, le plus proche d'abord. « Toutes » ne montre que les prestations à venir
  (aujourd'hui inclus) ; le bouton « Voir l'historique », en haut, ajoute au-dessus les passées :
  la liste reste chronologique d'un seul tenant (?filtre=toutes&historique=1). Aucune réservation :
  invitation à enrichir sa page pour un prestataire Sgilt, encart « Devenir prestataire Sgilt » pour
  un prestataire externe (GUEST), qui n'a pas de page — rien de tel tant que la fiche n'est pas
  chargée, pour ne jamais montrer au second le texte du premier.
-->
<template>
  <div class="pro-board">
    <div class="filters">
      <ProReservationFilters v-model="activeFilter" :counts="counts" />
    </div>

    <div class="bookings-list">
      <div v-if="error" class="empty">
        <p class="empty-text">{{ $t('pro.reservations.error') }}</p>
      </div>

      <div v-else-if="!loading && activeFilter === 'toutes' && all.reservations.value.length === 0" class="empty">
        <template v-if="isGuest">
          <p class="empty-title">{{ $t('pro.reservations.guest-empty-title') }}</p>
          <BecomeSgiltCard class="become" />
        </template>
        <template v-else-if="fiche">
          <p class="empty-title">{{ $t('pro.reservations.empty-title') }}</p>
          <i18n-t keypath="pro.reservations.empty-text" tag="p" class="empty-text" scope="global">
            <template #link>
              <NuxtLink to="/pro/page-edition">{{ $t('pro.reservations.empty-link') }}</NuxtLink>
            </template>
          </i18n-t>
        </template>
      </div>

      <template v-else>
        <SgiltButton
          v-if="!loading && activeFilter === 'toutes' && pastReservations.length > 0"
          variant="tertiary"
          class="history-toggle"
          @click="showHistory = !showHistory"
        >
          {{ showHistory ? $t('pro.reservations.history-hide') : $t('pro.reservations.history-show') }}
        </SgiltButton>

        <div v-if="!loading && filteredReservations.length === 0" class="empty">
          <p class="empty-text">{{ $t(`pro.reservations.filters-empty.${activeFilter}`) }}</p>
        </div>

        <ProReservationList
          v-else
          :reservations="filteredReservations"
          :loading="loading"
          group-by-month
        />
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useProReservations } from '~/data/reservation/useProReservations'
import {
  fetchProReservations,
  fetchProReservationsToHandle,
} from '~/data/reservation/service/reservationService'
import { PRO_RESERVATION_FILTERS } from '~/constants/reservation-status'
import type { ProReservationFilter } from '~/constants/reservation-status'
import ProReservationFilters from '~/components/pro/ProReservationFilters.vue'
import ProReservationList from '~/components/pro/ProReservationList.vue'
import SgiltButton from '~/components/basics/buttons/SgiltButton.vue'
import BecomeSgiltCard from '~/components/pro/BecomeSgiltCard.vue'
import { useMaFiche } from '~/data/prestataire/useMaFiche'
import type { ProReservationSummary } from '~/data/reservation/domain/ProReservationSummary'

definePageMeta({ layout: 'pro' })

const route = useRoute()
// prestataire externe ou non : décide du message de la liste vide (fiche chargée par la navigation)
const { fiche, isGuest } = useMaFiche()

// ── Filtre (URL) ───────────────────────────────────────────────────────────────
// Valeur absente ou inconnue : le premier filtre (à contacter).
const DEFAULT_FILTER: ProReservationFilter = PRO_RESERVATION_FILTERS[0]!.id

const activeFilter = computed<ProReservationFilter>({
  get: () => PRO_RESERVATION_FILTERS.find((f) => f.id === route.query.filtre)?.id ?? DEFAULT_FILTER,
  set: (id) => navigateTo({ query: id === DEFAULT_FILTER ? {} : { filtre: id } }, { replace: true }),
})

// Historique (filtre « Toutes » seulement) : les prestations passées, repliées par défaut.
const showHistory = computed<boolean>({
  get: () => route.query.historique === '1',
  set: (show) =>
    navigateTo({ query: { ...route.query, historique: show ? '1' : undefined } }, { replace: true }),
})

// ── Données ────────────────────────────────────────────────────────────────────
// À traiter : chargées d'office. Toutes : seulement une fois le filtre « Toutes » sélectionné.
const toHandle = useProReservations(fetchProReservationsToHandle)
const all = useProReservations(fetchProReservations, () => activeFilter.value === 'toutes')

const loading = computed<boolean>(() =>
  activeFilter.value === 'toutes' ? all.loading.value : toHandle.loading.value,
)
const error = computed<unknown>(() =>
  activeFilter.value === 'toutes' ? all.error.value : toHandle.error.value,
)

function toHandleWith(id: ProReservationFilter): ProReservationSummary[] {
  const statut = PRO_RESERVATION_FILTERS.find((f) => f.id === id)?.statut
  return toHandle.reservations.value.filter((r) => r.statut === statut)
}

// Début de la journée : une prestation du jour est encore à venir.
function startOfToday(): Date {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return today
}

const upcomingReservations = computed<ProReservationSummary[]>(() =>
  all.reservations.value.filter((r) => r.date >= startOfToday()),
)
const pastReservations = computed<ProReservationSummary[]>(() =>
  all.reservations.value.filter((r) => r.date < startOfToday()),
)

// « Toutes » : une seule liste, historique compris quand il est ouvert, pour qu'un mois à cheval
// sur aujourd'hui ne soit pas coupé en deux groupes.
const filteredReservations = computed<ProReservationSummary[]>(() => {
  if (activeFilter.value !== 'toutes') return toHandleWith(activeFilter.value)
  return showHistory.value ? all.reservations.value : upcomingReservations.value
})

// Pas de nombre tant que les réservations à traiter ne sont pas là (chargement ou échec).
const counts = computed<Partial<Record<ProReservationFilter, number>>>(() => {
  if (toHandle.loading.value || toHandle.error.value) return {}
  return {
    'a-contacter': toHandleWith('a-contacter').length,
    'a-conclure': toHandleWith('a-conclure').length,
  }
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

$desktop: $breakpoint-desktop;

.pro-board {
  min-height: 100%;
  background-color: $brand-background-alt;
  display: flex;
  flex-direction: column;

  // ── Filtres sticky ─────────────────────────────────────────────────────────────
  .filters {
    position: sticky;
    top: $app-header-height;
    z-index: $z-header;
    background: $surface-white;
    padding: $spacing-s $spacing-m;
    border-bottom: 1px solid rgba(0, 0, 0, 0.06);
    margin-bottom: $spacing-s;

    @media (min-width: $desktop) {
      padding: $spacing-s max($spacing-xl, calc((100% - 1200px) / 2));
    }
  }

  // ── Liste des réservations ───────────────────────────────────────────────────
  .bookings-list {
    display: flex;
    flex-direction: column;
    gap: $spacing-m;
    padding: 0 $spacing-m $spacing-m;

    @media (min-width: $desktop) {
      padding: $spacing-l max($spacing-xl, calc((100% - 1200px) / 2)) $spacing-xl;
    }

    .history-toggle {
      align-self: center;
    }

    .empty {
      display: flex;
      flex-direction: column;
      gap: $spacing-xs;
      text-align: center;
      padding: $spacing-xl $spacing-m;

      .become {
        margin-top: $spacing-m;
      }
    }

    .empty-title {
      font-size: 1rem;
      font-weight: $font-weight-medium;
      color: $text-primary;
      margin: 0;
    }

    .empty-text {
      font-size: 0.875rem;
      color: $text-secondary;
      margin: 0;

      a {
        color: $color-primary;
        text-decoration: underline;
      }
    }
  }
}
</style>
