<!--
  Encart « Devenir prestataire Sgilt » pour un prestataire externe (GUEST), sans page publique :
  ce que lui apporterait une page Sgilt, et un lien vers la présentation de l'offre aux
  professionnels (/m/pour-les-professionnels), qui se termine par le contact Sgilt. Affiché sur
  Mon profil, l'accueil /pro et la liste de réservations vide.
-->
<template>
  <section class="become-sgilt">
    <Store2Icon class="icon" aria-hidden="true" />
    <h2 class="title">{{ $t('pro.become-sgilt.title') }}</h2>
    <p class="text">{{ $t('pro.become-sgilt.text') }}</p>
    <NuxtLink to="/m/pour-les-professionnels" class="cta">
      {{ $t('pro.become-sgilt.cta') }}
      <ArrowRightIcon class="cta-icon" aria-hidden="true" />
    </NuxtLink>
  </section>
</template>

<script setup lang="ts">
import { ArrowRightIcon, Store2Icon } from '@remixicons/vue/line'
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.become-sgilt {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: $spacing-s;
  padding: $spacing-m;
  border-radius: $radius-md;
  background: $surface-white;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  text-align: left;

  .icon {
    width: 1.75rem;
    height: 1.75rem;
    color: $brand-accent;
  }

  .title {
    margin: 0;
    color: $text-primary;
    font-size: $font-size-md;
    font-weight: $font-weight-semibold;
  }

  .text {
    margin: 0;
    color: $text-secondary;
    font-size: $font-size-sm;
    line-height: $line-height-normal;
  }

  .cta {
    display: inline-flex;
    align-items: center;
    gap: $spacing-xs;
    margin-top: $spacing-xs;
    color: $text-primary;
    font-size: $font-size-sm;
    font-weight: $font-weight-semibold;
    text-decoration: underline;

    .cta-icon {
      width: 1rem;
      height: 1rem;
    }
  }
}
</style>
