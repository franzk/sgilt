<!--
  Accueil d'un événement de l'espace connecté (/app/events/{eventId}).
  Desktop : le board desktop (bandeau de couverture, rubriques et leur état) et le bandeau des idées
  de prestataires sans filtre, avec la recherche dans tout le catalogue.
  Mobile : le board (couverture, réglages, rubriques), les cartes « Page publique » et « Billetterie »
  si le back-office les a activées, puis les idées en carrousel.
  Sur les deux, « Compléter mon organisation » (fin des rubriques) ouvre l'ajout d'un prestataire
  externe ou la recherche ; la recherche et les idées démarrent le parcours d'ajout d'un prestataire
  à l'événement.
-->
<template>
  <div class="event-page">
    <!-- ── Desktop ────────────────────────────────────────────────────────────── -->
    <template v-if="isDesktop">
      <EventBoardDesktop
        v-if="!pending && event"
        :event-meta="event"
        :rubriques="rubriques"
        :cover-image="coverImage"
        @settings="navigateTo(`/app/events/${eventId}/parametres`)"
        @rubrique="(rubriqueKey) => navigateTo(`/app/events/${eventId}/${rubriqueKey}`)"
        @add-own-prestataire="navigateTo(`/app/events/${eventId}/ajouter-prestataire`)"
        @search="startAddPrestataireFlow()"
      >
        <EventInspirations
          :description="$t('evenement.home.inspirations.description')"
          :subcat-keys="ALL_SUBCATS"
          @search="startAddPrestataireFlow()"
          @select="(provider) => startAddPrestataireFlow(`/${provider.slug}`)"
        />
      </EventBoardDesktop>
      <!-- Pendant le chargement : la place du bandeau, comme sur mobile. -->
      <div v-else class="desktop-skeleton">
        <Sk class="banner-skeleton" light />
      </div>
    </template>

    <!-- ── Mobile : même board que le parcours public ─────────────────────────── -->
    <template v-if="isMobile">
      <EventBoard
        v-if="!pending && event"
        :event-meta="event"
        :rubriques="rubriques"
        :cover-image="coverImage"
        @settings="navigateTo(`/app/events/${eventId}/parametres`)"
        @rubrique="(rubriqueKey) => navigateTo(`/app/events/${eventId}/${rubriqueKey}`)"
        @add-own-prestataire="navigateTo(`/app/events/${eventId}/ajouter-prestataire`)"
        @search="startAddPrestataireFlow()"
      >
        <PublicPageCard
          v-if="event.publicPageStatus"
          :status="event.publicPageStatus"
          @open="navigateTo(`/app/events/${eventId}/page-publique`)"
        />

        <BilletterieCard
          v-if="event.billetterieEnabled"
          @open="navigateTo(`/app/events/${eventId}/billetterie`)"
        />

        <PrestataireSuggestions
          :subcat-keys="ALL_SUBCATS"
          :count="INSPIRATIONS_COUNT"
          :more-label="$t('evenement.home.inspirations.see-all')"
          @more="startAddPrestataireFlow()"
          @select="(provider) => startAddPrestataireFlow(`/${provider.slug}`)"
        >
          <template #title>
            <h2 class="section-title">{{ $t('evenement.home.inspirations.title') }}</h2>
          </template>
        </PrestataireSuggestions>
      </EventBoard>
      <Sk v-else class="cover-banner-skeleton" light />
    </template>
  </div>
</template>

<script setup lang="ts">
import Sk from '~/components/basics/Sk.vue'
import EventBoard from '~/components/evenement/EventBoard.vue'
import EventBoardDesktop from '~/components/evenement/EventBoardDesktop.vue'
import EventInspirations from '~/components/evenement/EventInspirations.vue'
import BilletterieCard from '~/components/evenement/BilletterieCard.vue'
import PublicPageCard from '~/components/evenement/PublicPageCard.vue'
import PrestataireSuggestions from '~/components/prestataire/PrestataireSuggestions.vue'
import { useEventContext } from '~/data/evenement/useEventContext'
import { defaultCoverPath } from '~/utils/eventCovers'

definePageMeta({ layout: 'app' })

const INSPIRATIONS_COUNT = 4
// Idées sans filtre (tout le catalogue). Constante : un littéral [] dans le template changerait
// d'identité à chaque rendu (ex. rechargement des rubriques) et relancerait la recherche.
const ALL_SUBCATS: string[] = []

const { eventId, event, rubriques, pending } = useEventContext()

const { isMobile, isDesktop } = useDevice()

// ── Cover image ────────────────────────────────────────────────────────────────
const { toUrl } = useImageUrl()
const coverImage = computed(() =>
  event.value ? toUrl(event.value.coverImage || defaultCoverPath(event.value.eventType)) : '',
)

// ── Flow ajout prestataire ────────────────────────────────────────────────────
const { start } = useFlow()
// Démarre par la recherche sans préfiltre, ou par la fiche d'une idée de prestataire (`to`).
const startAddPrestataireFlow = (to?: string) => {
  start(
    'add-prestataire',
    `Ajouter à ${event.value?.title ?? "l'événement"}`,
    {
      id: event.value?.id,
      nom: event.value?.title,
      date: event.value?.date ?? null,
      ville: event.value?.ville,
      ambiance: event.value?.ambiance,
      invites: event.value?.nbInvites,
    },
    to,
  )
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

// Titres de section (dont ceux passés aux slots des sections).
.section-title {
  margin: 0;
  font-size: $font-size-lg;
  font-weight: $font-weight-bold;
  color: $text-primary;
}

.event-page {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.cover-banner-skeleton {
  height: 12.5rem;
}

// Mêmes marges et même bandeau que le board desktop (EventBoardDesktop).
.desktop-skeleton {
  padding: $spacing-l $spacing-xl $spacing-xl;

  .banner-skeleton {
    height: 12.5rem;
    border-radius: $radius-lg;
  }
}
</style>
