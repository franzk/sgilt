<!--
  Confirmation d'envoi du tunnel public (/demande-envoyee) : demande à un prestataire Sgilt ou ajout
  de son prestataire externe. Copie en mémoire seulement : rafraîchie, la page renvoie à l'accueil.
-->
<template>
  <DemandeEnvoyee v-if="confirmation" :summary="confirmation.summary" :email="confirmation.email" />
</template>

<script setup lang="ts">
import DemandeEnvoyee from '~/components/demande/DemandeEnvoyee.vue'
import { useDemande } from '~/composables/useDemande'

const { t } = useI18n()

// La confirmation n'existe qu'en mémoire, juste après l'envoi : un rafraîchissement ou un
// accès direct n'a rien à afficher et renvoie à la landing.
const { confirmation } = useDemande()

useHead({
  title: () =>
    confirmation.value?.summary.external
      ? t('tunnel.externe.envoyee-page-title')
      : t('tunnel.envoyee.page-title'),
})

if (!confirmation.value) {
  await navigateTo('/', { replace: true })
}

// En quittant la page, plus rien de la demande ne reste côté navigateur.
onUnmounted(() => {
  confirmation.value = null
})
</script>
