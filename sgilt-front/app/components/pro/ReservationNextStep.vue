<!--
  Carte « Prochaine étape » de la fiche d'une réservation côté prestataire (desktop, en haut de la
  sidebar) : ce qu'il a à faire selon le statut — contacter le client (nouvelle), conclure (en
  discussion), le compte à rebours avant la prestation (confirmée). Pas de bouton : les actions de
  statut sont dans le suivi. Rien pour les statuts terminés, ni pour une prestation passée.
-->
<template>
  <section v-if="message" class="next-step">
    <div class="head">
      <ShakeHandsIcon class="icon" aria-hidden="true" />
      <h3 class="title">{{ $t('pro.reservation-detail.next-step.title') }}</h3>
    </div>
    <p class="message">{{ message }}</p>
  </section>
</template>

<script setup lang="ts">
import { ShakeHandsIcon } from '@remixicons/vue/line'
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'

const props = defineProps<{
  status: ReservationStatus
  // Date de la prestation (compte à rebours d'une réservation confirmée).
  date?: Date
}>()

const { t } = useI18n()

const MS_PER_DAY = 24 * 60 * 60 * 1000

// Jours entre aujourd'hui et la prestation, au jour près (0 = aujourd'hui) ; null sans date.
const daysUntil = computed<number | null>(() => {
  if (!props.date) return null
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const day = new Date(props.date)
  day.setHours(0, 0, 0, 0)
  return Math.round((day.getTime() - today.getTime()) / MS_PER_DAY)
})

const message = computed<string | null>(() => {
  if (props.status === 'nouvelle') return t('pro.reservation-detail.next-step.nouvelle')
  if (props.status === 'en_discussion') return t('pro.reservation-detail.next-step.en_discussion')
  if (props.status === 'confirmee' && daysUntil.value !== null && daysUntil.value >= 0) {
    return t('pro.reservation-detail.next-step.confirmee', { count: daysUntil.value }, daysUntil.value)
  }
  return null
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.next-step {
  display: flex;
  flex-direction: column;
  gap: $spacing-xs;
  padding: $spacing-m;
  border: 1px solid rgba($brand-accent, 0.35);
  border-radius: $radius-lg;
  background: rgba($brand-accent, 0.1);

  .head {
    display: flex;
    align-items: center;
    gap: $spacing-s;

    .icon {
      flex-shrink: 0;
      width: 1.5rem;
      height: 1.5rem;
      color: $brand-accent;
    }

    .title {
      margin: 0;
      font-size: $font-size-md;
      font-weight: $font-weight-bold;
      color: $text-primary;
    }
  }

  .message {
    margin: 0;
    font-size: $font-size-sm;
    line-height: 1.5;
    color: $text-primary;
  }
}
</style>
