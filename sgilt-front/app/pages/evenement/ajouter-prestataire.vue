<!--
  Ajout d'un prestataire trouvé hors Sgilt à l'événement local (parcours public,
  /evenement/ajouter-prestataire, ?rubrique= quand on vient d'une rubrique) : le formulaire
  (ExternalPrestataireForm). Comme une demande à un prestataire Sgilt, l'ajout se poursuivra par
  les coordonnées et la création du compte (pas encore branché : brique à venir).
-->
<template>
  <ExternalPrestataireForm
    :rubrique-keys="rubriqueKeys"
    :fixed-rubrique-key="fixedRubriqueKey"
    :submit-error="submitError"
    @back="leave"
    @submit="onSubmit"
  />
</template>

<script setup lang="ts">
import ExternalPrestataireForm from '~/components/evenement/ExternalPrestataireForm.vue'

definePageMeta({ layout: 'evenement' })

const { t } = useI18n()
useHead({ title: t('evenement.external-form.page-title') })

const route = useRoute()
const { localEvent } = useLocalEvent()

const rubriqueKeys = computed(() => localEvent.rubriques.map((rubrique) => rubrique.key))

// Rubrique d'où l'on vient (?rubrique=), si l'événement l'a ; sinon, choisie dans le formulaire.
const fixedRubriqueKey = computed(() => {
  const raw = route.query.rubrique
  return typeof raw === 'string' && rubriqueKeys.value.includes(raw) ? raw : null
})

// Retour à la rubrique d'où l'on vient, sinon à l'accueil de l'événement.
function leave() {
  navigateTo(fixedRubriqueKey.value ? `/evenement/${fixedRubriqueKey.value}` : '/evenement')
}

// TODO brique « prestataire externe en public » : enchaîner sur les coordonnées et la création du
// compte, comme une demande. D'ici là, un message explicite plutôt qu'un bouton sans effet.
const submitError = ref<string | null>(null)

function onSubmit() {
  submitError.value = t('evenement.external-form.public-not-ready')
}

// Le type d'événement se choisit sur /fete : sans type (accès direct), on y renvoie. Côté client
// seulement : l'événement local vit dans le localStorage.
onMounted(() => {
  if (!localEvent.eventType) navigateTo('/fete', { replace: true })
})
</script>
