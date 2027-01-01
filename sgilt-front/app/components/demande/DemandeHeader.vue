<!--
  En-tête des écrans du tunnel public (récap, coordonnées) : retour, et le prestataire concerné
  (« Demande à … » avec sa photo, ou « Ajout de … » pour un prestataire externe).
-->
<template>
  <div class="demande-header">
    <button class="back" type="button" @click="$emit('back')">
      <ArrowLeftIcon class="icon" aria-hidden="true" />
      {{ $t('tunnel.demande-header.back') }}
    </button>
    <span class="prestataire">
      <span class="prestataire-name">
        {{
          external
            ? $t('tunnel.externe.header', { name: prestataireName })
            : $t('tunnel.demande-header.request-to', { name: prestataireName })
        }}
      </span>
      <!-- Image servie par le front (pas par le bucket) : simple <img>. -->
      <img
        v-if="external"
        class="prestataire-avatar"
        :src="EXTERNAL_PRESTATAIRE_COVER"
        :alt="prestataireName"
      />
      <SgiltImage
        v-else
        class="prestataire-avatar"
        :src="prestataireImage"
        :alt="prestataireName"
        width="96"
        height="96"
      />
    </span>
  </div>
</template>

<script setup lang="ts">
import { ArrowLeftIcon } from '@remixicons/vue/line'
import SgiltImage from '~/components/basics/media/SgiltImage.vue'
import { EXTERNAL_PRESTATAIRE_COVER } from '~/constants/external-prestataire'

defineProps<{
  prestataireName: string
  prestataireImage: string
  // Prestataire externe : « Ajout de … » et la vignette des prestataires externes.
  external?: boolean
}>()

defineEmits<{
  back: []
}>()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.demande-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: $spacing-m;

  .back {
    display: inline-flex;
    align-items: center;
    gap: $spacing-xxs;
    padding: 0;
    border: none;
    background: none;
    color: $text-primary;
    font-family: inherit;
    font-size: $font-size-sm;
    cursor: pointer;

    .icon {
      width: 1.125rem;
      height: 1.125rem;
    }
  }

  .prestataire {
    display: flex;
    align-items: center;
    gap: $spacing-xs;
    min-width: 0;

    .prestataire-name {
      overflow: hidden;
      color: $text-secondary;
      font-size: $font-size-xs;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .prestataire-avatar {
      flex-shrink: 0;
      width: 2.5rem;
      height: 2.5rem;
      border-radius: 50%;
      overflow: hidden;
      object-fit: cover;
    }
  }
}
</style>
