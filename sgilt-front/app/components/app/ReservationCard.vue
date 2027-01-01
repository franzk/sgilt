<!--
  Réservation d'un événement, en ligne : vignette du prestataire (sa photo, ou l'image « prestataire
  invité » pour un prestataire externe sans photo), nom, statut, et le repère « Invitation
  impossible » d'un prestataire externe ajouté sans son e-mail.
-->
<template>
  <button class="reservation-card" type="button">
    <!-- La pastille compte les notes non lues : seul signal qu'un prestataire a écrit. -->
    <BadgeableComponent class="thumb" :count="reservation.unreadNotesCount">
      <!-- Image servie par le front (pas par le bucket) : simple <img>. -->
      <img
        v-if="isExternalWithoutPhoto"
        class="image external"
        :src="EXTERNAL_PRESTATAIRE_COVER"
        :alt="reservation.prestataireName"
      />
      <SgiltImage
        v-else
        class="image"
        :src="reservation.prestatairePhoto"
        :alt="reservation.prestataireName"
      />
    </BadgeableComponent>
    <span class="text">
      <span class="name">{{ reservation.prestataireName }}</span>
      <StatusBadge :status="reservation.status" context="client" />
      <span v-if="reservation.invitationFailed" class="invitation-failed">
        <ErrorWarningIcon class="icon" aria-hidden="true" />
        {{ $t('reservation.invitation-failed') }}
      </span>
    </span>
    <ArrowRightSIcon class="chevron" aria-hidden="true" />
  </button>
</template>

<script setup lang="ts">
// Réservation d'un événement, en ligne : page rubrique de l'espace connecté (et, à venir, liste
// des réservations de l'événement).
import { ArrowRightSIcon, ErrorWarningIcon } from '@remixicons/vue/line'
import BadgeableComponent from '~/components/basics/BadgeableComponent.vue'
import SgiltImage from '~/components/basics/media/SgiltImage.vue'
import StatusBadge from '~/components/basics/StatusBadge.vue'
import { EXTERNAL_PRESTATAIRE_COVER } from '~/constants/external-prestataire'
import type { ReservationSummary } from '~/data/reservation/domain/ReservationSummary'

const props = defineProps<{
  reservation: ReservationSummary
}>()

// Prestataire externe (sans fiche publique, donc sans slug) qui n'a pas de photo.
const isExternalWithoutPhoto = computed(
  () => !props.reservation.prestataireSlug && !props.reservation.prestatairePhoto,
)
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.reservation-card {
  appearance: none;
  display: flex;
  align-items: center;
  gap: $spacing-m;
  width: 100%;
  padding: $spacing-s;
  border: none;
  border-radius: $radius-lg;
  background: $surface-white;
  box-shadow: 0 0.125rem 0.75rem rgba(0, 0, 0, 0.08);
  font-family: 'Inter', sans-serif;
  text-align: left;
  color: $text-primary;
  cursor: pointer;
  transition: background 120ms ease;

  &:active {
    background: $surface-soft;
  }

  .thumb {
    flex-shrink: 0;
    width: 4.5rem;
    height: 4.5rem;

    .image {
      border-radius: $radius-md;

      &.external {
        display: block;
        width: 100%;
        height: 100%;
        object-fit: cover;
      }
    }
  }

  .text {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: $spacing-xxs;
    min-width: 0;

    .name {
      max-width: 100%;
      overflow: hidden;
      font-size: 0.95rem;
      font-weight: 600;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .invitation-failed {
      display: inline-flex;
      align-items: center;
      gap: $spacing-xxs;
      font-size: 0.75rem;
      font-weight: 600;
      color: $state-danger;

      .icon {
        width: 0.875rem;
        height: 0.875rem;
      }
    }
  }

  .chevron {
    flex-shrink: 0;
    width: 1.125rem;
    height: 1.125rem;
    color: $text-secondary;
  }
}
</style>
