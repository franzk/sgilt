<!--
  Page d'erreur de l'application (convention Nuxt) : remplace la page pour toute erreur non
  rattrapée — URL inconnue, slug inconnu (createError 404), erreur serveur. Dans le layout par
  défaut, avec l'en-tête, pour que le visiteur ne soit pas perdu. Écran d'erreur commun
  (ErrorScreen) en deux variantes :
  - 404 : page introuvable, un seul bouton, retour à l'accueil ;
  - tout autre statut (500…) : erreur générique, retour à l'accueil et contact.
-->
<template>
  <NuxtLayout>
    <div class="error-page">
      <ErrorScreen
        :image="notFound ? NOT_FOUND_IMAGE : GENERIC_IMAGE"
        :title="$t(`errors.${messageKey}.title`)"
        :text="$t(`errors.${messageKey}.message`)"
        :show-login="false"
        :show-contact="!notFound"
        show-home
      />
    </div>
  </NuxtLayout>
</template>

<script setup lang="ts">
import type { NuxtError } from '#app'
import ErrorScreen from '~/components/shared/ErrorScreen.vue'

const props = defineProps<{ error: NuxtError }>()

const NOT_FOUND_IMAGE = '/images/errors/panneaux-404.png'
const GENERIC_IMAGE = '/images/errors/engrenages-500.png'

const { t } = useI18n()

const notFound = computed(() => props.error.statusCode === 404)
const messageKey = computed(() => (notFound.value ? 'not-found' : 'generic'))

useHead({ title: computed(() => t(`errors.${messageKey.value}.title`)) })
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.error-page {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: $spacing-xl $spacing-m;
}
</style>
