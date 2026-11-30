<!--
  Layout de l'espace prestataire (/pro) : header commun, contenu, et navigation — barre du bas en
  mobile (ProBottomNav), sidebar à gauche du contenu en desktop (ProSidebar). Une page peut se
  passer de la sidebar (meta `proSidebar: false`, ex. la fiche d'une réservation, pleine largeur avec
  sa propre sidebar). L'édition de la fiche (/pro/page-edition) est en plein écran, hors de ce layout.
-->
<template>
  <AppHeader />
  <div class="pro-shell">
    <ProSidebar v-if="isDesktop && route.meta.proSidebar !== false" class="sidebar" />
    <main class="pro-content">
      <slot />
    </main>
  </div>
  <ProBottomNav />
</template>

<script setup lang="ts">
import AppHeader from '~/components/AppHeader.vue'
import ProBottomNav from '~/components/pro/ProBottomNav.vue'
import ProSidebar from '~/components/pro/ProSidebar.vue'

const route = useRoute()
const { isDesktop } = useDevice()
</script>

<style lang="scss">
@use '@/assets/styles/base' as *;

.pro-shell {
  flex: 1;
  display: flex;
  padding-top: $app-header-height;

  .sidebar {
    flex-shrink: 0;
  }

  .pro-content {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    padding-bottom: calc($bottom-nav-h + env(safe-area-inset-bottom, 0px));

    @media (min-width: $breakpoint-desktop) {
      padding-bottom: 0;
    }
  }
}
</style>
