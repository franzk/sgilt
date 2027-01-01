<!--
  Ajout d'un prestataire trouvé hors Sgilt à un événement de l'espace connecté
  (/app/events/:eventId/ajouter-prestataire, ?rubrique= quand on vient d'une rubrique) : le
  formulaire (ExternalPrestataireForm), puis la réservation créée s'ouvre dans sa rubrique.
-->
<template>
  <ExternalPrestataireForm
    v-if="!pending"
    :rubrique-keys="rubriqueKeys"
    :fixed-rubrique-key="fixedRubriqueKey"
    :submitting="submitting"
    :submit-error="submitError"
    :organizer-email="currentUser.email"
    @back="leave"
    @submit="onSubmit"
  />
  <Sk v-else class="skeleton" />
</template>

<script setup lang="ts">
import Sk from '~/components/basics/Sk.vue'
import ExternalPrestataireForm from '~/components/evenement/ExternalPrestataireForm.vue'
import type { ExternalPrestataireDraft } from '~/data/evenement/domain/ExternalPrestataireDraft'
import {
  addExternalReservation,
  toExternalReservationFailure,
} from '~/data/evenement/service/evenementService'
import { useEventContext } from '~/data/evenement/useEventContext'

definePageMeta({ layout: 'app' })

const { t } = useI18n()
useHead({ title: t('evenement.external-form.page-title') })

const route = useRoute()
const { eventId, rubriques, pending, refresh } = useEventContext()
const currentUser = useCurrentUser()

const rubriqueKeys = computed(() => rubriques.value.map((rubrique) => rubrique.key))

// Rubrique d'où l'on vient (?rubrique=), si l'événement l'a ; sinon, choisie dans le formulaire.
const fixedRubriqueKey = computed(() => {
  const raw = route.query.rubrique
  return typeof raw === 'string' && rubriqueKeys.value.includes(raw) ? raw : null
})

// Retour à la rubrique d'où l'on vient, sinon à l'accueil de l'événement.
function leave() {
  navigateTo(
    fixedRubriqueKey.value
      ? `/app/events/${eventId}/${fixedRubriqueKey.value}`
      : `/app/events/${eventId}`,
  )
}

const submitting = ref(false)
const submitError = ref<string | null>(null)

// La réservation créée s'ouvre dans sa rubrique, une fois l'événement rechargé (une rubrique
// absente, « Autre » par exemple, y apparaît). `replace` : le retour arrière ne ramène pas au
// formulaire. Seul l'échec de la création s'affiche sous le formulaire : une fois la réservation
// créée, un échec du rechargement ne doit pas inviter à la créer une seconde fois — on l'ouvre
// quand même.
async function onSubmit(draft: ExternalPrestataireDraft) {
  submitting.value = true
  submitError.value = null
  let reservationId: string
  try {
    reservationId = await addExternalReservation(eventId, draft)
  } catch (e) {
    console.error(e)
    submitError.value =
      toExternalReservationFailure(e) === 'EMAIL_UNAVAILABLE'
        ? t('evenement.external-form.error-email-unavailable')
        : t('evenement.external-form.error-submit')
    submitting.value = false
    return
  }
  try {
    await refresh()
  } catch (e) {
    console.error(e)
  }
  await navigateTo(`/app/events/${eventId}/${draft.rubriqueKey}/${reservationId}`, {
    replace: true,
  })
  submitting.value = false
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.skeleton {
  width: 100%;
  max-width: 30rem;
  height: 20rem;
  margin: $spacing-m auto;
}
</style>
