<!--
  Event board desktop, commun au parcours public (/evenement, événement local) et à l'espace connecté
  (/app/events/:id, événement en base) : bandeau de couverture (titre, date, ville, invités,
  « Modifier »), accueil propre à la page (slot `intro`, rempli par le parcours public),
  « Votre organisation » (les rubriques et leur état, puis « Compléter mon organisation » : ajout
  d'un prestataire trouvé hors Sgilt, recherche) puis le contenu de la page.
  Pendant desktop d'EventBoard ; la page fournit les données et décide de la navigation (réglages,
  rubrique, ajout, recherche).
-->
<template>
  <div class="board-desktop">
    <!-- ── Bandeau de couverture ──────────────────────────────────────────────── -->
    <div class="cover" :style="{ backgroundImage: `url(${coverImage})` }">
      <div class="overlay" />
      <div class="cover-content">
        <h1 class="title">{{ eventMeta.title }}</h1>
        <div class="info-lines">
          <span v-if="eventMeta.date" class="info-line">
            <CalendarEventIcon class="icon" />{{ formatDate(eventMeta.date) }}
          </span>
          <span v-if="eventMeta.ville" class="info-line">
            <MapPin2Icon class="icon" />{{ eventMeta.ville }}
          </span>
          <span v-if="eventMeta.nbInvites" class="info-line">
            <GroupIcon class="icon" />{{ nbInvitesLabel(eventMeta.nbInvites) }}
          </span>
        </div>
      </div>
      <button class="edit-btn" type="button" @click="$emit('settings')">
        <PencilIcon class="icon" aria-hidden="true" />{{ $t('common.edit') }}
      </button>
    </div>

    <!-- ── Accueil propre à la page (parcours public) ─────────────────────────── -->
    <slot name="intro" />

    <!-- ── Votre organisation : les rubriques ─────────────────────────────────── -->
    <section class="rubriques">
      <h2 class="section-title">
        <StackIcon class="title-icon" aria-hidden="true" />{{ $t('evenement.rubriques-title') }}
      </h2>
      <ul class="grid">
        <li v-for="rubrique in rubriques" :key="rubrique.key">
          <EventRubriqueCard
            :rubrique-key="rubrique.key"
            :reservations="rubrique.reservations"
            @click="$emit('rubrique', rubrique.key)"
          />
        </li>
      </ul>
      <EventCompleteOrganisation @add="$emit('add-own-prestataire')" @search="$emit('search')" />
    </section>

    <slot />
  </div>
</template>

<script setup lang="ts">
import {
  CalendarEventIcon,
  GroupIcon,
  MapPin2Icon,
  PencilIcon,
  StackIcon,
} from '@remixicons/vue/line'
import EventCompleteOrganisation from '~/components/evenement/EventCompleteOrganisation.vue'
import EventRubriqueCard from '~/components/evenement/EventRubriqueCard.vue'
import type { BoardEventMeta } from '~/components/evenement/EventBoard.vue'
import type { EventRubrique } from '~/data/evenement/domain/EventRubrique'
import { formatDate } from '~/utils/dateUtils'
import { useNbInvitesLabel } from '~/composables/useNbInvitesLabel'

const { nbInvitesLabel } = useNbInvitesLabel()

defineProps<{
  eventMeta: BoardEventMeta
  // Rubriques dans l'ordre d'affichage.
  rubriques: EventRubrique[]
  coverImage: string
}>()

defineEmits<{
  settings: []
  rubrique: [rubriqueKey: string]
  // Ajout d'un prestataire trouvé hors Sgilt (rubrique choisie dans le formulaire).
  'add-own-prestataire': []
  // Recherche dans tout le réseau Sgilt, sans passer par une rubrique.
  search: []
}>()
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.board-desktop {
  display: flex;
  flex-direction: column;
  gap: $spacing-xl;
  padding: $spacing-l $spacing-xl $spacing-xl;

  // ── Bandeau de couverture ──────────────────────────────────────────────────
  .cover {
    position: relative;
    display: flex;
    align-items: flex-end;
    justify-content: space-between;
    gap: $spacing-m;
    min-height: 12.5rem;
    padding: $spacing-l $spacing-xl;
    border-radius: $radius-lg;
    overflow: hidden;
    background-size: cover;
    background-position: center;

    .overlay {
      position: absolute;
      inset: 0;
      background: linear-gradient(to right, rgba(47, 42, 37, 0.7), rgba(47, 42, 37, 0.15));
      pointer-events: none;
    }

    .cover-content {
      position: relative;
      display: flex;
      flex-direction: column;
      gap: $spacing-s;
      min-width: 0;

      .title {
        margin: 0;
        font-family: 'Cormorant Garamond', serif;
        font-size: 2.625rem;
        font-weight: 600;
        line-height: 1.1;
        color: #fff;
        text-shadow: 0 1px 4px rgba(0, 0, 0, 0.3);
      }

      .info-lines {
        display: flex;
        flex-direction: column;
        gap: $spacing-xs;

        .info-line {
          display: inline-flex;
          align-items: center;
          gap: $spacing-s;
          font-size: $font-size-md;
          font-weight: $font-weight-semibold;
          color: rgba(255, 255, 255, 0.95);
          text-shadow: 0 1px 3px rgba(0, 0, 0, 0.35);

          .icon {
            flex-shrink: 0;
            width: 1.25rem;
            height: 1.25rem;
          }
        }
      }
    }

    .edit-btn {
      position: relative;
      display: inline-flex;
      flex-shrink: 0;
      align-items: center;
      gap: $spacing-xs;
      padding: $spacing-s $spacing-m;
      border: none;
      border-radius: 999px;
      background: $surface-white;
      color: $text-primary;
      font-family: 'Inter', sans-serif;
      font-size: $font-size-sm;
      font-weight: $font-weight-semibold;
      cursor: pointer;

      .icon {
        width: 1.125rem;
        height: 1.125rem;
      }
    }
  }

  // ── Votre organisation ─────────────────────────────────────────────────────
  .rubriques {
    display: flex;
    flex-direction: column;
    gap: $spacing-m;

    .section-title {
      display: flex;
      align-items: center;
      gap: $spacing-s;
      margin: 0;
      font-family: 'Cormorant Garamond', serif;
      font-size: 1.75rem;
      font-weight: 600;
      color: $text-primary;

      .title-icon {
        flex-shrink: 0;
        width: 1.75rem;
        height: 1.75rem;
      }
    }

    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr));
      gap: $spacing-m;
      margin: 0;
      padding: 0;
      list-style: none;
    }
  }
}
</style>
