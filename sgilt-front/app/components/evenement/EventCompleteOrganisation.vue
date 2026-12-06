<!--
  Bloc « Compléter mon organisation », à la fin de la liste des rubriques de l'event board (mobile
  et desktop, public et connecté) : ajouter un prestataire trouvé hors Sgilt (prestataire externe)
  ou rechercher dans le réseau Sgilt, sans passer par une rubrique. La page décide de la navigation
  (formulaire d'ajout, recherche).
-->
<template>
  <section class="complete-organisation">
    <h2 class="title">{{ $t('evenement.complete-organisation.title') }}</h2>
    <div class="actions">
      <button class="add-btn" type="button" @click="$emit('add')">
        <AddIcon class="icon" aria-hidden="true" />
        {{ $t('evenement.complete-organisation.add') }}
      </button>
      <button class="search-btn" type="button" @click="$emit('search')">
        <SearchIcon class="icon" aria-hidden="true" />
        {{ $t('evenement.complete-organisation.search') }}
      </button>
    </div>
    <p class="description">{{ $t('evenement.complete-organisation.description') }}</p>
  </section>
</template>

<script setup lang="ts">
import { AddIcon, SearchIcon } from '@remixicons/vue/line'

defineEmits<{
  add: []
  search: []
}>()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.complete-organisation {
  display: flex;
  flex-direction: column;
  gap: $spacing-m;
  padding: $spacing-l $spacing-m;
  border-radius: $radius-lg;
  background: $surface-soft;

  @media (min-width: $breakpoint-desktop) {
    padding: $spacing-l;
  }

  .title {
    margin: 0;
    color: $text-primary;
    font-size: $font-size-lg;
    font-weight: $font-weight-bold;
  }

  // Deux boutons de même largeur, côte à côte : l'ajout (contour) puis la recherche (accent).
  .actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: $spacing-s;

    @media (min-width: $breakpoint-desktop) {
      display: flex;
    }

    .add-btn,
    .search-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: $spacing-xs;
      min-height: 3.25rem;
      padding: $spacing-s $spacing-m;
      border-radius: $radius-lg;
      font-family: inherit;
      font-size: $font-size-sm;
      font-weight: $font-weight-semibold;
      line-height: 1.25;
      text-align: left;
      cursor: pointer;

      .icon {
        flex-shrink: 0;
        width: 1.25rem;
        height: 1.25rem;
      }
    }

    .add-btn {
      border: 1px solid $text-primary;
      background: $surface-white;
      color: $text-primary;

      &:hover {
        background: $surface-soft;
      }
    }

    .search-btn {
      border: 1px solid $brand-accent;
      background: $brand-accent;
      color: $brand-primary;

      &:hover {
        filter: brightness(0.96);
      }
    }
  }

  .description {
    margin: 0;
    color: $text-secondary;
    font-size: $font-size-sm;
    line-height: $line-height-normal;
  }
}
</style>
