<!--
  Carte d'une rubrique dans « Votre organisation » du board desktop (EventBoardDesktop) : pastille,
  nom et état de la rubrique d'après ses réservations — « Réservé » dès qu'une est confirmée ou
  réalisée, sinon le nombre de réservations en cours (nouvelles ou en discussion), sinon « À définir ».
  Pendant desktop d'EventRubriqueItem.
-->
<template>
  <button class="rubrique-card" type="button">
    <span class="head">
      <span class="icon-wrap" :style="{ background: accentColor }" aria-hidden="true">
        <component :is="rubriqueIcon(rubriqueKey)" class="icon" />
      </span>
      <span class="name">{{ $t(`evenement.rubriques.${rubriqueKey}`) }}</span>
    </span>
    <span class="foot">
      <span v-if="reserved" class="state reserved">
        <CheckboxCircleIcon class="state-icon" aria-hidden="true" />
        {{ $t('evenement.rubriques.state-reserved') }}
      </span>
      <span v-else-if="ongoingCount > 0" class="state">
        {{ t('evenement.rubriques.reservation-count', { n: ongoingCount }, ongoingCount) }}
      </span>
      <span v-else class="state">{{ $t('evenement.rubriques.state-to-define') }}</span>
      <ArrowRightSIcon class="chevron" aria-hidden="true" />
    </span>
  </button>
</template>

<script setup lang="ts">
import { ArrowRightSIcon } from '@remixicons/vue/line'
import { CheckboxCircleIcon } from '@remixicons/vue/fill'
import { rubriqueAccent, rubriqueIcon } from '~/constants/event-rubriques'
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'
import type { ReservationSummary } from '~/data/reservation/domain/ReservationSummary'

// Statuts qui rendent la rubrique « Réservé ».
const RESERVED_STATUSES: ReservationStatus[] = ['confirmee', 'realisee']
// Statuts des réservations en cours, comptées tant que la rubrique n'est pas réservée.
const ONGOING_STATUSES: ReservationStatus[] = ['nouvelle', 'en_discussion']

const props = defineProps<{
  rubriqueKey: string
  // Réservations rangées dans la rubrique (toujours vide pour l'événement local).
  reservations: ReservationSummary[]
}>()

const { t } = useI18n()

const accentColor = computed(() => rubriqueAccent(props.rubriqueKey))

const reserved = computed(() =>
  props.reservations.some((reservation) => RESERVED_STATUSES.includes(reservation.status)),
)
const ongoingCount = computed(
  () =>
    props.reservations.filter((reservation) => ONGOING_STATUSES.includes(reservation.status))
      .length,
)
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.rubrique-card {
  appearance: none;
  display: flex;
  flex-direction: column;
  gap: $spacing-m;
  width: 100%;
  height: 100%;
  padding: $spacing-m;
  border: 1px solid $divider-color;
  border-radius: $radius-lg;
  background: $surface-white;
  font-family: 'Inter', sans-serif;
  text-align: left;
  color: $text-primary;
  cursor: pointer;
  transition: border-color 150ms ease;

  &:hover {
    border-color: $brand-primary;
  }

  .head {
    display: flex;
    align-items: center;
    gap: $spacing-s;

    .icon-wrap {
      display: flex;
      flex-shrink: 0;
      align-items: center;
      justify-content: center;
      width: 2.5rem;
      height: 2.5rem;
      border-radius: 50%;

      .icon {
        width: 1.25rem;
        height: 1.25rem;
        color: #fff;
      }
    }

    .name {
      font-size: $font-size-md;
      font-weight: $font-weight-semibold;
      line-height: 1.2;
    }
  }

  .foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: $spacing-s;
    margin-top: auto;

    .state {
      display: inline-flex;
      align-items: center;
      gap: $spacing-xxs;
      margin: 0 auto;
      padding: $spacing-xxs $spacing-s;
      border-radius: 999px;
      background: $brand-background-alt;
      color: $text-secondary;
      font-size: $font-size-sm;
      white-space: nowrap;

      &.reserved {
        background: rgba($state-success, 0.12);
        color: $state-success;
        font-weight: $font-weight-semibold;
      }

      .state-icon {
        width: 1rem;
        height: 1rem;
      }
    }

    .chevron {
      flex-shrink: 0;
      width: 1.125rem;
      height: 1.125rem;
      color: $text-secondary;
    }
  }
}
</style>
