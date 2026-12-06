<!--
  Appel « Vous avez déjà votre prestataire ? » : ajouter à l'événement un prestataire trouvé hors
  Sgilt (prestataire externe). Placé dans l'écran d'une rubrique (entre les réservations et les
  inspirations), en public comme en connecté ; l'event board a son propre bloc
  (EventCompleteOrganisation). La page décide de la navigation (formulaire d'ajout).
-->
<template>
  <section class="own-prestataire">
    <span class="icon-tile" aria-hidden="true">
      <UserAddIcon class="icon" />
    </span>
    <div class="text">
      <h2 class="title">{{ $t('evenement.own-prestataire.title') }}</h2>
      <p class="description">{{ $t('evenement.own-prestataire.description') }}</p>
    </div>
    <button class="add-btn" type="button" @click="$emit('add')">
      <AddIcon class="icon" aria-hidden="true" />
      {{ $t('evenement.own-prestataire.button') }}
    </button>
  </section>
</template>

<script setup lang="ts">
import { AddIcon, UserAddIcon } from '@remixicons/vue/line'

defineEmits<{
  add: []
}>()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

// En bordure pointillée : un ajout, pas une recherche.
.own-prestataire {
  display: grid;
  grid-template-columns: auto 1fr;
  align-items: center;
  gap: $spacing-m;
  padding: $spacing-m;
  border: 1.5px dashed $divider-color;
  border-radius: $radius-lg;
  background: $surface-white;

  @media (min-width: $breakpoint-desktop) {
    grid-template-columns: auto 1fr auto;
    padding: $spacing-m $spacing-l;
  }

  .icon-tile {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 2.75rem;
    height: 2.75rem;
    border-radius: 50%;
    background: rgba($brand-accent, 0.18);
    color: $text-primary;

    .icon {
      width: 1.375rem;
      height: 1.375rem;
    }
  }

  .text {
    display: flex;
    flex-direction: column;
    gap: $spacing-xxs;
    min-width: 0;

    .title {
      margin: 0;
      color: $text-primary;
      font-size: $font-size-md;
      font-weight: $font-weight-bold;
    }

    .description {
      margin: 0;
      color: $text-secondary;
      font-size: $font-size-sm;
      line-height: $line-height-normal;
    }
  }

  // Mobile : sous le texte, sur toute la largeur.
  .add-btn {
    display: inline-flex;
    grid-column: 1 / -1;
    align-items: center;
    justify-content: center;
    gap: $spacing-xs;
    padding: $spacing-s $spacing-l;
    border: 1.5px solid $text-primary;
    border-radius: 9999px;
    background: $surface-white;
    color: $text-primary;
    font-family: inherit;
    font-size: $font-size-sm;
    font-weight: $font-weight-semibold;
    cursor: pointer;

    @media (min-width: $breakpoint-desktop) {
      grid-column: auto;
    }

    &:hover {
      background: $surface-soft;
    }

    .icon {
      width: 1.125rem;
      height: 1.125rem;
    }
  }
}
</style>
