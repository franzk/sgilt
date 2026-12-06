<!--
  Page d'une rubrique, commune au parcours public (/evenement/:rubrique, événement local) et à
  l'espace connecté (/app/events/:id/:rubrique, événement en base) : en-tête (bouton retour rond
  en haut à gauche, comme SgiltHero ; icône, nom, accroche), réservations, ajout d'un prestataire
  trouvé hors Sgilt et inspirations (bandeau en desktop, carrousel en mobile).
  La page fournit la rubrique (et ses réservations) et décide de la navigation (retour, recherche
  d'un prestataire, ajout de son propre prestataire).
-->
<template>
  <div class="rubrique">
    <div class="content">
      <!-- ── En-tête ────────────────────────────────────────────────────────────── -->
      <section class="intro" :style="{ '--rubrique-color': rubriqueAccent(rubriqueKey) }">
        <button
          class="back"
          type="button"
          :aria-label="$t('evenement.rubrique.back-aria')"
          @click="$emit('back')"
        >
          <ArrowLeftIcon class="icon" />
        </button>
        <div class="intro-body">
          <span class="icon-tile" aria-hidden="true">
            <component :is="rubriqueIcon(rubriqueKey)" class="icon" />
          </span>
          <span class="separator" aria-hidden="true" />
          <div class="intro-text">
            <h1 class="name">{{ name }}</h1>
            <p class="tagline">{{ $t(`evenement.rubrique.content.${rubriqueKey}.tagline`) }}</p>
          </div>
        </div>
      </section>

      <!-- ── Mes réservations ─────────────────────────────────────────────────── -->
      <section class="reservations">
        <div class="section-head">
          <h2 class="section-title">
            <CalendarIcon class="title-icon" aria-hidden="true" />
            {{ $t('evenement.rubrique.reservations-title') }}
          </h2>
          <button class="add" type="button" @click="search">
            {{ $t('evenement.rubrique.add') }}
            <AddIcon class="icon" aria-hidden="true" />
          </button>
        </div>
        <!-- Rempli par la page quand l'événement a des réservations dans cette rubrique (Sgilt ou
             externes). Sinon : aucune réservation, et l'appel bien visible à chercher un prestataire. -->
        <slot name="reservations">
          <p class="empty">{{ $t('evenement.rubrique.empty') }}</p>
          <button class="search-cta" type="button" @click="search">
            <SearchIcon class="icon" aria-hidden="true" />
            {{ $t('evenement.rubrique.search-cta') }}
          </button>
        </slot>
      </section>

      <!-- ── Prestataire trouvé hors Sgilt ─────────────────────────────────────── -->
      <EventOwnPrestataireCta @add="$emit('add-own-prestataire')" />

      <!-- ── Inspirations : bandeau en desktop, carrousel en mobile ─────────────── -->
      <EventInspirations
        v-if="isDesktop"
        class="inspirations"
        :description="$t('evenement.home.inspirations.description-event')"
        :subcat-keys="inspirationSubcats"
        @search="search"
        @select="(provider) => $emit('open-provider', provider.slug)"
      />
      <PrestataireSuggestions
        v-if="isMobile"
        :subcat-keys="inspirationSubcats"
        :count="INSPIRATIONS_COUNT"
        :more-label="$t('evenement.rubrique.see-more')"
        hide-category
        @more="search"
        @select="(provider) => $emit('open-provider', provider.slug)"
      >
        <template #title>
          <h2 class="section-title">{{ $t('evenement.rubrique.inspirations-title') }}</h2>
        </template>
      </PrestataireSuggestions>
    </div>
  </div>
</template>

<script setup lang="ts">
import { AddIcon, ArrowLeftIcon, CalendarIcon, SearchIcon } from '@remixicons/vue/line'
import EventInspirations from '~/components/evenement/EventInspirations.vue'
import EventOwnPrestataireCta from '~/components/evenement/EventOwnPrestataireCta.vue'
import PrestataireSuggestions from '~/components/prestataire/PrestataireSuggestions.vue'
import { rubriqueAccent, rubriqueIcon } from '~/constants/event-rubriques'
import { fetchRubriqueContenu } from '~/data/template/service/templateService'
import type { RubriqueContenu } from '~/data/template/domain/RubriqueContenu'

const INSPIRATIONS_COUNT = 6

const props = defineProps<{
  rubriqueKey: string
  // Type de l'événement : son template définit ce que regroupe la rubrique (null : aucun type).
  eventType: string | null
}>()

// La page décide de la navigation : recherche d'un prestataire (restreinte à la rubrique : `path`),
// fiche d'une inspiration (en connecté, l'une comme l'autre passent par le flow d'ajout à
// l'événement), ou ajout d'un prestataire trouvé hors Sgilt dans cette rubrique.
const emit = defineEmits<{
  back: []
  search: [path: string]
  'open-provider': [slug: string]
  'add-own-prestataire': []
}>()

const { t } = useI18n()
const { isMobile, isDesktop } = useDevice()

const name = computed(() => t(`evenement.rubriques.${props.rubriqueKey}`))

useHead(() => ({ title: t('evenement.rubrique.page-title', { rubrique: name.value }) }))

// ── Inspirations ─────────────────────────────────────────────────────────────
// Prestataires de la rubrique (ce qu'elle regroupe dans le template du type) ; tous pour une
// rubrique qui ne regroupe rien (« autre ») ou dont le contenu n'a pas pu être chargé.
const inspirationSubcats = ref<string[] | null>(null)
const { subcategoriesOf } = useCategories()

// Contenu de la rubrique, partagé par les inspirations et la recherche ; null si son chargement a échoué.
let contenuPromise: Promise<RubriqueContenu | null> | null = null

onMounted(async () => {
  contenuPromise = fetchRubriqueContenu(props.eventType ?? 'autre', props.rubriqueKey).catch((e) => {
    console.error(e)
    return null
  })
  const contenu = await contenuPromise
  inspirationSubcats.value = contenu ? subcategoriesOf(contenu.categories, contenu.subcategories) : []
})

// ── Recherche ────────────────────────────────────────────────────────────────
// Restreinte à ce que regroupe la rubrique ; recherche normale si son contenu n'a pas pu être chargé.
async function search() {
  const contenu = await contenuPromise
  emit('search', contenu ? restrictedSearchPath(contenu) : '/search')
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.rubrique {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: $surface-white;

  .content {
    display: flex;
    flex-direction: column;
    gap: $spacing-xl;
    width: 100%;
    max-width: 45rem;
    margin: 0 auto;
    padding: $spacing-l $spacing-m $spacing-xl;

    // Desktop : toute la largeur, comme l'accueil de l'événement.
    @media (min-width: $breakpoint-desktop) {
      max-width: none;
      padding: $spacing-l $spacing-xl $spacing-xl;
    }

    // ── En-tête ────────────────────────────────────────────────────────────────
    .intro {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: $spacing-s;
      padding: $spacing-m;
      border-radius: $radius-lg;
      // Dans les tons de la rubrique (sa couleur d'accent, --rubrique-color), très éclaircie.
      background: linear-gradient(
        110deg,
        color-mix(in srgb, var(--rubrique-color) 5%, $surface-white) 30%,
        color-mix(in srgb, var(--rubrique-color) 18%, $surface-white)
      );

      @media (min-width: $breakpoint-desktop) {
        padding: $spacing-m $spacing-xl $spacing-l $spacing-m;
      }

      // Retour : bouton rond translucide en haut à gauche, comme celui de SgiltHero.
      .back {
        display: flex;
        flex-shrink: 0;
        align-items: center;
        justify-content: center;
        width: 2.2rem;
        height: 2.2rem;
        padding: 0;
        border: 1px solid color-mix(in srgb, var(--rubrique-color) 20%, $surface-white);
        border-radius: 50%;
        background: rgba(255, 255, 255, 0.7);
        backdrop-filter: blur(6px);
        color: $text-primary;
        cursor: pointer;
        transition: background 120ms ease;

        &:hover {
          background: $surface-white;
        }

        .icon {
          width: 1rem;
          height: 1rem;
        }
      }

      .intro-body {
        display: flex;
        align-items: center;
        gap: $spacing-m;
        width: 100%;

        @media (min-width: $breakpoint-desktop) {
          gap: $spacing-l;
          padding-left: $spacing-m;
        }

        .icon-tile {
          display: flex;
          flex-shrink: 0;
          align-items: center;
          justify-content: center;
          width: 3.5rem;
          height: 3.5rem;
          border-radius: $radius-lg;
          background: $surface-white;
          box-shadow: 0 0.25rem 0.75rem rgba($brand-primary, 0.08);
          color: var(--rubrique-color);

          @media (min-width: $breakpoint-desktop) {
            width: 5rem;
            height: 5rem;
          }

          .icon {
            width: 1.75rem;
            height: 1.75rem;

            @media (min-width: $breakpoint-desktop) {
              width: 2.5rem;
              height: 2.5rem;
            }
          }
        }

        .separator {
          flex-shrink: 0;
          align-self: stretch;
          width: 1px;
          background: color-mix(in srgb, var(--rubrique-color) 25%, $surface-white);
        }

        .intro-text {
          display: flex;
          flex-direction: column;
          gap: $spacing-xxs;
          min-width: 0;

          .name {
            margin: 0;
            font-family: 'Cormorant Garamond', serif;
            font-size: 1.75rem;
            font-weight: 600;
            line-height: 1.1;
            color: $text-primary;

            @media (min-width: $breakpoint-desktop) {
              font-size: 2.5rem;
            }
          }

          .tagline {
            margin: 0;
            color: $text-secondary;
            font-size: $font-size-sm;
            line-height: $line-height-normal;

            @media (min-width: $breakpoint-desktop) {
              font-size: $font-size-md;
            }
          }
        }
      }
    }

    .section-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: $spacing-s;
    }

    // Titres de section, dont celui des inspirations (slot de PrestataireSuggestions).
    .section-title {
      display: flex;
      align-items: center;
      gap: $spacing-s;
      margin: 0;
      font-family: 'Cormorant Garamond', serif;
      font-size: 1.6rem;
      font-weight: 600;
      color: $text-primary;

      .title-icon {
        flex-shrink: 0;
        width: 1.5rem;
        height: 1.5rem;
      }
    }

    // Bandeau d'inspiration (desktop) : un peu plus détaché des réservations.
    .inspirations {
      margin-top: $spacing-l;
    }

    // ── Mes réservations ──────────────────────────────────────────────────────
    .reservations {
      display: flex;
      flex-direction: column;
      gap: $spacing-s;

      .add {
        display: inline-flex;
        border: none;
        font-family: inherit;
        cursor: pointer;
        align-items: center;
        gap: $spacing-xxs;
        padding: $spacing-xs $spacing-s;
        border-radius: 9999px;
        background: $surface-soft;
        color: $text-primary;
        font-size: $font-size-sm;
        font-weight: $font-weight-semibold;
        text-decoration: none;

        .icon {
          width: 1.125rem;
          height: 1.125rem;
        }
      }

      .empty {
        margin: 0;
        color: $text-secondary;
        font-size: $font-size-sm;
      }

      // Même recherche que « Ajouter + », en couleur d'accent : le geste attendu quand la rubrique
      // est vide. Pleine largeur en mobile, à sa taille en desktop.
      .search-cta {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: $spacing-xs;
        margin-top: $spacing-xs;
        padding: $spacing-s $spacing-l;
        border: none;
        border-radius: 9999px;
        background: $brand-accent;
        color: $brand-primary;
        font-family: inherit;
        font-size: $font-size-sm;
        font-weight: $font-weight-bold;
        cursor: pointer;
        box-shadow: 0 0.25rem 0.625rem rgba($brand-primary, 0.18);

        @media (min-width: $breakpoint-desktop) {
          align-self: flex-start;
        }

        &:hover {
          filter: brightness(0.96);
        }

        &:focus-visible {
          outline: 3px solid $brand-primary;
          outline-offset: 4px;
        }

        .icon {
          width: 1.125rem;
          height: 1.125rem;
        }
      }
    }
  }
}
</style>
