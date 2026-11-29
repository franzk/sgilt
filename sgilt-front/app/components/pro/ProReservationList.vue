<!--
  Liste de réservations côté prestataire (onglets Réservations et Calendrier) : les lignes
  ProReservationRow regroupées dans une carte, avec un séparateur entre chaque, comme les blocs de
  l'accueil /pro. Avec groupByMonth, les réservations sont triées par date de prestation (la plus
  ancienne d'abord) et réparties par mois : un intitulé (« Décembre 2026 ») puis une carte par mois.
  Lignes squelettes pendant le chargement. Les états vide et erreur restent à la page appelante.
-->
<template>
  <div class="pro-reservation-list">
    <div v-if="loading" class="card">
      <div v-for="i in SKELETON_COUNT" :key="i" class="row-skeleton">
        <Sk width="3.5rem" height="3.5rem" radius="0.625rem" />
        <div class="lines">
          <Sk width="60%" height="1rem" radius="0.25rem" />
          <Sk width="80%" height="0.875rem" radius="0.25rem" />
          <Sk width="35%" height="1.25rem" radius="2rem" />
        </div>
      </div>
    </div>

    <template v-else-if="groupByMonth">
      <section v-for="group in monthGroups" :key="group.key" class="month">
        <h2 class="month-title">{{ group.label }}</h2>
        <div class="card">
          <ProReservationRow v-for="r in group.reservations" :key="r.id" :reservation="r" />
        </div>
      </section>
    </template>

    <div v-else class="card">
      <ProReservationRow v-for="r in reservations" :key="r.id" :reservation="r" />
    </div>
  </div>
</template>

<script setup lang="ts">
import Sk from '~/components/basics/Sk.vue'
import ProReservationRow from '~/components/pro/ProReservationRow.vue'
import type { ProReservationSummary } from '~/data/reservation/domain/ProReservationSummary'

const SKELETON_COUNT = 3

interface MonthGroup {
  /** Année-mois (« 2026-11 »), clé stable du groupe. */
  key: string
  /** Intitulé affiché (« novembre 2026 », majuscule posée en CSS). */
  label: string
  reservations: ProReservationSummary[]
}

const props = defineProps<{
  reservations: ProReservationSummary[]
  loading?: boolean
  /** Trie par date de prestation et regroupe par mois, un intitulé par mois. */
  groupByMonth?: boolean
}>()

const monthGroups = computed<MonthGroup[]>(() => {
  const sorted = [...props.reservations].sort((a, b) => a.date.getTime() - b.date.getTime())
  const groups: MonthGroup[] = []
  for (const r of sorted) {
    const key = `${r.date.getFullYear()}-${r.date.getMonth() + 1}`
    let group = groups.at(-1)
    if (group?.key !== key) {
      group = {
        key,
        label: r.date.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' }),
        reservations: [],
      }
      groups.push(group)
    }
    group.reservations.push(r)
  }
  return groups
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.pro-reservation-list {
  display: flex;
  flex-direction: column;
  gap: $spacing-m;

  .month {
    display: flex;
    flex-direction: column;
    gap: $spacing-s;

    .month-title {
      margin: 0;
      padding: 0 0.25rem;
      font-size: 1.125rem;
      font-weight: 600;
      color: $text-primary;

      &::first-letter {
        text-transform: uppercase;
      }
    }
  }

  .card {
    display: flex;
    flex-direction: column;
    border-radius: $radius-lg;
    background: $surface-white;
    border: 1px solid $divider-color;
    box-shadow: 0 0.25rem 1rem $shadow-s;
    overflow: hidden;

    > * + * {
      border-top: 1px solid $divider-color;
    }

    .row-skeleton {
      display: flex;
      align-items: center;
      gap: $spacing-s;
      padding: $spacing-s $spacing-m;

      .lines {
        flex: 1;
        display: flex;
        flex-direction: column;
        gap: 0.375rem;
      }
    }
  }
}
</style>
