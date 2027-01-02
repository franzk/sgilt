<!--
  Pastille du statut d'une réservation (libellé + couleurs), en version prestataire (par défaut)
  ou client (context="client"). Utilisée dans les listes de demandes et de réservations du client.
-->
<template>
  <span class="status-badge" :style="{ background: config.pillBg, color: config.pillText }">
    {{ t(`${i18nPrefix}.${status}`) }}
  </span>
</template>

<script setup lang="ts">
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'
import { RESERVATION_STATUS_CONFIG, CLIENT_STATUS_CONFIG } from '~/constants/reservation-status'

const props = defineProps<{
  status: ReservationStatus
  context?: 'pro' | 'client'
}>()

const { t } = useI18n()

const config = computed(() =>
  props.context === 'client'
    ? CLIENT_STATUS_CONFIG[props.status]
    : RESERVATION_STATUS_CONFIG[props.status],
)

const i18nPrefix = computed(() =>
  props.context === 'client' ? 'client.reservation.statut' : 'reservation.statut',
)
</script>

<style scoped lang="scss">
.status-badge {
  display: inline-block;
  padding: 2px $spacing-xs;
  border-radius: $radius-sm;
  font-family: 'Inter', sans-serif;
  font-size: 0.7rem;
  font-weight: 600;
  white-space: nowrap;
  line-height: 1.4;
}
</style>
