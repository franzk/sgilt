<!--
  Sidebar desktop de l'espace prestataire : la même navigation que la barre du bas mobile
  (ProBottomNav, entrées partagées par useProNav), à gauche du contenu, sous le header. Même forme
  que la navigation de la sidebar d'un événement côté client (EventSidebar).
-->
<template>
  <aside class="pro-sidebar">
    <nav class="nav">
      <NuxtLink
        v-for="item in items"
        :key="item.to"
        :to="item.to"
        class="item"
        :class="{ active: item.active }"
      >
        <component :is="item.icon" class="item-icon" />
        <span class="label">{{ $t(item.labelKey) }}</span>
      </NuxtLink>
    </nav>
  </aside>
</template>

<script setup lang="ts">
import { useProNav } from '~/composables/useProNav'

const items = useProNav()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.pro-sidebar {
  position: sticky;
  top: $app-header-height;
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
    }
  }
}
</style>
