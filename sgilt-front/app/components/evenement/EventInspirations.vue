<!--
  Bandeau « Des idées pour vous inspirer » (desktop), commun à l'accueil et aux rubriques, dans
  l'espace connecté comme dans le parcours public : texte, quelques vignettes de prestataires
  suggérés et une tuile de recherche (loupe) de la même taille. La page fournit le texte, les
  sous-catégories et décide de la navigation (recherche, clic sur une vignette). Sans prestataire
  trouvé, le bandeau reste, sans vignettes. Quand la place manque, il montre moins de vignettes
  (jamais rétrécies) ; la tuile de recherche reste toujours.
-->
<template>
  <section class="event-inspirations">
    <div class="text">
      <h2 class="title">{{ $t('evenement.home.inspirations.title') }}</h2>
      <p class="description">{{ description }}</p>
    </div>

    <span class="divider" aria-hidden="true" />

    <div class="thumbs">
      <template v-if="loading">
        <Sk v-for="n in THUMBS_COUNT" :key="n" class="thumb" />
      </template>
      <template v-else>
        <button
          v-for="provider in providers"
          :key="provider.id"
          class="thumb"
          type="button"
          :aria-label="provider.name"
          :title="provider.name"
          @click="$emit('select', provider)"
        >
          <SgiltImage :src="provider.image" :alt="provider.name" width="320" height="256" />
        </button>
      </template>

      <!-- Tuile de recherche, de la taille des vignettes. -->
      <button
        class="thumb search-tile"
        type="button"
        :aria-label="$t('evenement.home.inspirations.search')"
        :title="$t('evenement.home.inspirations.search')"
        @click="$emit('search')"
      >
        <span class="icon-wrap"><SearchIcon class="icon" aria-hidden="true" /></span>
      </button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { SearchIcon } from '@remixicons/vue/line'
import Sk from '~/components/basics/Sk.vue'
import SgiltImage from '~/components/basics/media/SgiltImage.vue'
import type { PrestataireCardDetail } from '~/data/prestataire/domain/PrestataireCardDetail'
import { usePrestataireSuggestions } from '~/data/prestataire/usePrestataireSuggestions'

const THUMBS_COUNT = 3

const props = defineProps<{
  // Texte sous le titre, propre à l'écran (accueil : tout le catalogue ; rubrique : ce qu'elle regroupe).
  description: string
  // Sous-catégories cherchées : vide, tout le catalogue ; null, pas encore connues (chargement).
  subcatKeys: string[] | null
}>()

defineEmits<{
  search: []
  select: [provider: PrestataireCardDetail]
}>()

const { providers, loading } = usePrestataireSuggestions(() => props.subcatKeys, THUMBS_COUNT)
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

// Largeurs servant au calcul des seuils d'affichage des vignettes (voir plus bas).
$thumb-width: 8.5rem;

.event-inspirations {
  // Les vignettes s'adaptent à la largeur du bandeau lui-même (accueil, rubrique…), pas de l'écran.
  container-type: inline-size;
  display: flex;
  align-items: center;
  gap: $spacing-l;
  padding: $spacing-l $spacing-xl;
  border-radius: $radius-lg;
  background: $surface-soft;

  .text {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: $spacing-xs;
    min-width: 12rem;

    .title {
      margin: 0;
      font-size: $font-size-lg;
      font-weight: $font-weight-bold;
      color: $text-primary;
    }

    .description {
      margin: 0;
      font-size: $font-size-sm;
      color: $text-secondary;
      line-height: 1.5;
    }
  }

  .divider {
    flex-shrink: 0;
    align-self: stretch;
    width: 1px;
    background: $divider-color;
  }

  .thumbs {
    display: flex;
    flex-shrink: 0;
    gap: $spacing-m;

    .thumb {
      display: block;
      flex-shrink: 0;
      width: $thumb-width;
      height: 6.5rem;
      padding: 0;
      border: none;
      border-radius: $radius-md;
      overflow: hidden;
      background: $surface-white;
      cursor: pointer;
      transition: transform 150ms ease;

      &:hover {
        transform: translateY(-2px);
      }

      &.search-tile {
        display: flex;
        align-items: center;
        justify-content: center;
        border: 1px solid rgba($brand-accent, 0.35);
        background: linear-gradient(145deg, $surface-white, rgba($brand-accent, 0.08));
        box-shadow: 0 1px 3px rgba(47, 42, 37, 0.05);
        color: $brand-primary;
        transition:
          transform 150ms ease,
          border-color 150ms ease,
          box-shadow 150ms ease;

        .icon-wrap {
          display: flex;
          align-items: center;
          justify-content: center;
          width: 3rem;
          height: 3rem;
          border-radius: 50%;
          background: rgba($brand-accent, 0.18);
          transition: background 150ms ease;

          .icon {
            width: 1.5rem;
            height: 1.5rem;
          }
        }

        &:hover {
          border-color: $brand-accent;
          box-shadow: 0 4px 12px rgba(47, 42, 37, 0.1);

          .icon-wrap {
            background: rgba($brand-accent, 0.32);
          }
        }
      }
    }
  }

  // ── Moins de vignettes quand la place manque ─────────────────────────────────
  // Largeur utile nécessaire (hors padding) : texte 12rem + 2 écarts de 1.5rem + séparateur
  // + n tuiles de 8.5rem séparées de 1rem. Soit 52.25rem pour 3 vignettes + la loupe, 42.75rem
  // pour 2, 33.25rem pour 1. En dessous, on masque la dernière vignette ; la loupe reste.
  @container (max-width: 52.25rem) {
    .thumbs .thumb:nth-child(3):not(.search-tile) {
      display: none;
    }
  }

  @container (max-width: 42.75rem) {
    .thumbs .thumb:nth-child(2):not(.search-tile) {
      display: none;
    }
  }

  @container (max-width: 33.25rem) {
    .thumbs .thumb:nth-child(1):not(.search-tile) {
      display: none;
    }
  }
}
</style>
