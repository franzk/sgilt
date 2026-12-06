<!--
  Accueil de l'événement local (parcours public, /evenement).
  Mobile : le board (couverture et réglages, rubriques) autour du texte d'accueil, de par où commencer
  et des idées de prestataires. Desktop : le board desktop (bandeau de couverture, rubriques) autour des
  mêmes texte d'accueil et par où commencer, puis le bandeau des idées de prestataires.
-->
<template>
  <!-- ── Mobile : le board (couverture, réglages, rubriques), avec l'accueil autour ─── -->
  <EventBoard
    v-if="isMobile"
    :event-meta="localEvent"
    :rubriques="localEvent.rubriques"
    :cover-image="coverImage"
    @settings="navigateTo('/evenement/parametres')"
    @rubrique="(rubriqueKey) => navigateTo(`/evenement/${rubriqueKey}`)"
    @add-own-prestataire="navigateTo('/evenement/ajouter-prestataire')"
    @search="navigateTo('/search')"
  >
    <template #intro>
      <div class="board-intro">
        <div class="hero-text">
          <h2 class="title">{{ $t(`evenement.home.hero.title.${typeKey}`) }}</h2>
          <p class="intro">{{ $t('evenement.home.hero.intro') }}</p>
        </div>
        <EvenementStartCards>
          <template #title>
            <h2 class="section-title">{{ $t('evenement.home.start.title') }}</h2>
          </template>
        </EvenementStartCards>
      </div>
    </template>

    <PrestataireSuggestions
      class="mobile-inspirations"
      :subcat-keys="inspirationSubcats"
      :count="INSPIRATIONS_COUNT"
      :more-label="$t('evenement.home.inspirations.see-all')"
      @more="navigateTo('/search')"
      @select="(provider) => navigateTo(`/${provider.slug}`)"
    >
      <template #title>
        <h2 class="section-title">{{ $t('evenement.home.inspirations.title') }}</h2>
      </template>
    </PrestataireSuggestions>
  </EventBoard>

  <!-- ── Desktop : le board desktop (bandeau), avec l'accueil autour ───────────────── -->
  <EventBoardDesktop
    v-if="isDesktop"
    :event-meta="localEvent"
    :rubriques="localEvent.rubriques"
    :cover-image="coverImage"
    @settings="navigateTo('/evenement/parametres')"
    @rubrique="(rubriqueKey) => navigateTo(`/evenement/${rubriqueKey}`)"
    @add-own-prestataire="navigateTo('/evenement/ajouter-prestataire')"
    @search="navigateTo('/search')"
  >
    <template #intro>
      <div class="board-intro">
        <div class="hero-text">
          <h2 class="title">{{ $t(`evenement.home.hero.title.${typeKey}`) }}</h2>
          <p class="intro">{{ $t('evenement.home.hero.intro') }}</p>
        </div>
        <EvenementStartCards>
          <template #title>
            <h2 class="section-title">{{ $t('evenement.home.start.title') }}</h2>
          </template>
        </EvenementStartCards>
      </div>
    </template>

    <EventInspirations
      :description="$t('evenement.home.inspirations.description-event')"
      :subcat-keys="inspirationSubcats"
      @search="navigateTo('/search')"
      @select="(provider) => navigateTo(`/${provider.slug}`)"
    />
  </EventBoardDesktop>
</template>

<script setup lang="ts">
import EventBoard from '~/components/evenement/EventBoard.vue'
import EventBoardDesktop from '~/components/evenement/EventBoardDesktop.vue'
import EventInspirations from '~/components/evenement/EventInspirations.vue'
import EvenementStartCards from '~/components/evenement/EvenementStartCards.vue'
import PrestataireSuggestions from '~/components/prestataire/PrestataireSuggestions.vue'
import { fetchRubriqueContenu } from '~/data/template/service/templateService'
import { eventTypeKey } from '~/types/evenement'

defineProps<{
  coverImage: string
}>()

const INSPIRATIONS_COUNT = 4

const { isMobile, isDesktop } = useDevice()
const { localEvent } = useLocalEvent()

const typeKey = computed(() => eventTypeKey(localEvent.eventType) ?? 'autre')

// ── Des idées pour vous inspirer ─────────────────────────────────────────────
// Prestataires de ce que regroupent les rubriques de l'événement ; tous si elles ne regroupent rien,
// si l'événement n'a pas de rubrique ou si leur contenu n'a pas pu être chargé. Recalculé quand les
// rubriques changent (copiées du template à la première arrivée, après le montage).
const inspirationSubcats = ref<string[] | null>(null)
const { subcategoriesOf } = useCategories()
const rubriqueKeys = computed(() => localEvent.rubriques.map((rubrique) => rubrique.key))

async function loadInspirationSubcats(keys: string[]) {
  inspirationSubcats.value = null
  try {
    const contenus = await Promise.all(keys.map((key) => fetchRubriqueContenu(typeKey.value, key)))
    // Rubriques changées entre-temps : la recherche suivante l'emporte.
    if (keys !== rubriqueKeys.value) return
    inspirationSubcats.value = subcategoriesOf(
      contenus.flatMap((contenu) => contenu.categories),
      contenus.flatMap((contenu) => contenu.subcategories),
    )
  } catch (e) {
    console.error(e)
    if (keys === rubriqueKeys.value) inspirationSubcats.value = []
  }
}

onMounted(() => {
  watch(rubriqueKeys, loadInspirationSubcats, { immediate: true })
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

// Titres de section, sur mobile comme sur desktop (dont ceux passés aux slots des sections).
.section-title {
  margin: 0;
  font-size: $font-size-lg;
  font-weight: $font-weight-bold;
  color: $text-primary;
}

// ── Texte d'accueil et par où commencer, sous la couverture (mobile et desktop) ──
.board-intro {
  display: flex;
  flex-direction: column;
  gap: $spacing-l;

  .hero-text {
    display: flex;
    flex-direction: column;
    gap: $spacing-xs;

    .title {
      margin: 0;
      font-family: 'Cormorant Garamond', serif;
      font-size: $font-size-2xl;
      font-weight: $font-weight-semibold;
      color: $text-primary;
      line-height: 1.1;
    }

    .intro {
      margin: 0;
      color: $text-secondary;
      font-size: $font-size-sm;
      line-height: 1.5;
    }
  }
}
</style>
