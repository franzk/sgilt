<!--
  Navigation basse de l'espace prestataire (mobile uniquement) : « Accueil » (/pro),
  « Réservations » (/pro/reservations), « Calendrier » (/pro/calendrier) et « Ma page »
  (/pro/ma-page ; « Mon profil », /pro/mon-profil, pour un prestataire externe), entrées partagées avec la sidebar desktop (useProNav). Notifications et profil
  passent par la cloche et l'avatar d'AppHeader.
-->
<template>
  <nav class="bottom-nav">
    <NuxtLink
      v-for="item in items"
      :key="item.to"
      :to="item.to"
      class="item"
      :class="{ active: item.active }"
    >
      <component :is="item.icon" class="icon" />
      <span class="label">{{ $t(item.labelKey) }}</span>
    </NuxtLink>
  </nav>
</template>

<script setup lang="ts">
import { useProNav } from '~/composables/useProNav'

const items = useProNav()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

$nav-h: $bottom-nav-h;

.bottom-nav {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  z-index: $z-header;
  height: calc($nav-h + env(safe-area-inset-bottom, 0px));
  padding-bottom: env(safe-area-inset-bottom, 0px);
  display: flex;
  align-items: stretch;
  background: $surface-white;
  border-top: 1px solid $divider-color;

  @media (min-width: $breakpoint-desktop) {
    display: none;
  }

  .item {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 0.1875rem;
    color: $brand-muted;
    transition: color 150ms ease;
    text-decoration: none;

    &.active {
      color: $brand-accent;
    }
  }

  .icon {
    width: 1.375rem;
    height: 1.375rem;
  }

  .label {
    font-size: 0.65rem;
    font-weight: 500;
    letter-spacing: 0.02em;
  }
}
</style>
