<!--
  Ajout d'un prestataire trouvé hors Sgilt à l'événement local (parcours public,
  /evenement/ajouter-prestataire, ?rubrique= quand on vient d'une rubrique). Mêmes écrans qu'une
  demande à un prestataire Sgilt, l'étape dans l'URL (?etape=) : le formulaire (ExternalPrestataireForm),
  le récap de l'événement (?etape=recap), les coordonnées (?etape=coordonnees), puis la confirmation
  (/demande-envoyee). Le back ne crée rien avant la confirmation du compte (lien du mail) ; le
  prestataire est invité après. La saisie vit en mémoire (useDemande) : rafraîchi au-delà du
  formulaire, on y revient.
-->
<template>
  <DemandeCoordonnees
    v-if="step === 'coordonnees' && summary"
    :summary="summary"
    @back="goToStep('recap')"
    @send="onSend"
  />
  <DemandeRecapEvenement
    v-else-if="step === 'recap' && summary"
    :prestataire-name="summary.prestataireName"
    prestataire-image=""
    :back-to="formPath"
    external
    @continue="goToStep('coordonnees')"
  />
  <ExternalPrestataireForm
    v-else
    :rubrique-keys="rubriqueKeys"
    :fixed-rubrique-key="fixedRubriqueKey"
    :initial-draft="state.externe"
    @back="leave"
    @submit="onSubmit"
  />
</template>

<script setup lang="ts">
import DemandeCoordonnees from '~/components/demande/DemandeCoordonnees.vue'
import DemandeRecapEvenement from '~/components/demande/DemandeRecapEvenement.vue'
import ExternalPrestataireForm from '~/components/evenement/ExternalPrestataireForm.vue'
import { useDemande } from '~/composables/useDemande'
import { useEventTypeLabel } from '~/composables/useEventTypeLabel'
import type { ExternalPrestataireDraft } from '~/data/evenement/domain/ExternalPrestataireDraft'
import type { DemandeSummary } from '~/types/demande'

definePageMeta({ layout: 'evenement' })

const { t } = useI18n()
useHead({ title: t('evenement.external-form.page-title') })

const route = useRoute()
const { localEvent, reset: resetLocalEvent } = useLocalEvent()
const { state, confirmation, submitted, initExterne, submit, reset: resetDemande } = useDemande()
const { eventTypeLabel } = useEventTypeLabel()

const rubriqueKeys = computed(() => localEvent.rubriques.map((rubrique) => rubrique.key))

// Rubrique d'où l'on vient (?rubrique=), si l'événement l'a ; sinon, choisie dans le formulaire.
const fixedRubriqueKey = computed(() => {
  const raw = route.query.rubrique
  return typeof raw === 'string' && rubriqueKeys.value.includes(raw) ? raw : null
})

// ── Étapes (URL) ───────────────────────────────────────────────────────────────
// Absente ou inconnue : le formulaire. Les étapes suivantes n'existent qu'avec une saisie en
// mémoire (sinon, retour au formulaire). ?rubrique= est gardé d'une étape à l'autre.
type Step = 'form' | 'recap' | 'coordonnees'
const step = computed<Step>(() => {
  if (!state.externe) return 'form'
  if (route.query.etape === 'recap') return 'recap'
  if (route.query.etape === 'coordonnees') return 'coordonnees'
  return 'form'
})

const formPath = computed(() =>
  fixedRubriqueKey.value
    ? `${route.path}?rubrique=${encodeURIComponent(fixedRubriqueKey.value)}`
    : route.path,
)

async function goToStep(target: Exclude<Step, 'form'>) {
  const { rubrique } = route.query
  await navigateTo({ path: route.path, query: { ...(rubrique ? { rubrique } : {}), etape: target } })
  window.scrollTo({ top: 0 })
}

// Retour à la rubrique d'où l'on vient, sinon à l'accueil de l'événement.
function leave() {
  navigateTo(fixedRubriqueKey.value ? `/evenement/${fixedRubriqueKey.value}` : '/evenement')
}

// Formulaire valide : la saisie est gardée en mémoire, puis le récap de l'événement.
function onSubmit(draft: ExternalPrestataireDraft) {
  initExterne(draft)
  goToStep('recap')
}

// ── Synthèse et envoi ──────────────────────────────────────────────────────────
// Synthèse prestataire + événement des écrans coordonnées et confirmation : la rubrique tient
// lieu de catégorie.
const summary = computed<DemandeSummary | null>(() => {
  const externe = state.externe
  if (!externe) return null
  return {
    prestataireName: externe.name,
    prestataireImage: '',
    prestataireCategoryLine: t(`evenement.rubriques.${externe.rubriqueKey}`),
    evenement: {
      eventTypeLabel: eventTypeLabel(localEvent.eventType),
      date: localEvent.date,
      nbInvites: localEvent.nbInvites,
      ville: localEvent.ville,
    },
    external: true,
  }
})

// Comme pour une demande : la suite passe par le lien du mail. L'événement local et la saisie ne
// sont vidés qu'une fois sur l'écran de confirmation (sinon les champs se vident sous les yeux de
// l'utilisateur). En cas d'échec, l'erreur s'affiche sous le bouton. `replace` : le retour arrière
// ne ramène pas au formulaire.
async function onSend() {
  if (!summary.value) return
  const sentConfirmation = {
    summary: { ...summary.value, evenement: { ...summary.value.evenement } },
    email: state.email.trim(),
  }
  await submit()
  if (!submitted.value) return
  confirmation.value = sentConfirmation
  await navigateTo('/demande-envoyee', { replace: true })
  resetLocalEvent()
  resetDemande()
}

// Le type d'événement se choisit sur /fete : sans type (accès direct), on y renvoie. Côté client
// seulement : l'événement local vit dans le localStorage.
onMounted(() => {
  if (!localEvent.eventType) navigateTo('/fete', { replace: true })
})
</script>
