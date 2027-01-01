<!--
  Panneau qui s'ouvre sur place sur desktop (sous l'élément qui le précède) et en bottom sheet
  sur mobile. Son contenu n'existe que panneau ouvert : il est recréé à chaque ouverture.
  Le choix se fait à la résolution (useDevice), inconnue côté serveur : le tout est rendu dans
  <ClientOnly>, sinon le serveur (ni mobile ni desktop) et le client divergent à l'hydratation
  (Hydration node mismatch). Le panneau étant fermé au chargement, le HTML serveur n'y perd rien.
-->
<template>
  <ClientOnly>
    <!-- ── Mobile : bottom sheet ────────────────────────────────────────────────── -->
    <SgiltBottomSheet v-if="isMobile" v-model:open="open" :title="title" overlay>
      <slot />
    </SgiltBottomSheet>

    <!-- ── Desktop : déroulé sur place, à l'endroit où le panneau est posé ─────── -->
    <Transition v-if="isDesktop" name="sgilt-inline-panel">
      <div v-if="open" class="sgilt-inline-panel">
        <slot />
      </div>
    </Transition>
  </ClientOnly>
</template>

<script setup lang="ts">
import SgiltBottomSheet from '~/components/basics/sheets/SgiltBottomSheet.vue'

const open = defineModel<boolean>('open', { required: true })

defineProps<{
  // Titre du bottom sheet (mobile).
  title: string
}>()

const { isMobile, isDesktop } = useDevice()
</script>

<style scoped lang="scss">
.sgilt-inline-panel-enter-active,
.sgilt-inline-panel-leave-active {
  transition:
    opacity 200ms ease,
    transform 200ms ease;
}

.sgilt-inline-panel-enter-from,
.sgilt-inline-panel-leave-to {
  opacity: 0;
  transform: translateY(-0.5rem);
}
</style>
