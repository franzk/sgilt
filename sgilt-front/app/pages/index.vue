<!--
  Landing publique (/) : enchaîne les sections de la page d'accueil, dans l'ordre d'affichage
  (écran d'arrivée, frise des 3 étapes, idée, prestataires, ancrage local, conclusion, pied de page).
-->
<template>
  <div class="home-page">
    <HomeHeroSection />
    <HomeStartSection />
    <HomeIdeaSection />
    <HomeProvidersSection />
    <HomeLocalSection />
    <HomeClosingSection />
    <HomeFooter />
  </div>
</template>

<script setup lang="ts">
import HomeHeroSection from '~/components/landing/home/HomeHeroSection.vue'
import HomeStartSection from '~/components/landing/home/HomeStartSection.vue'
import HomeIdeaSection from '~/components/landing/home/HomeIdeaSection.vue'
import HomeProvidersSection from '~/components/landing/home/HomeProvidersSection.vue'
import HomeLocalSection from '~/components/landing/home/HomeLocalSection.vue'
import HomeClosingSection from '~/components/landing/home/HomeClosingSection.vue'
import HomeFooter from '~/components/landing/home/HomeFooter.vue'

useHead({ titleTemplate: '%s' })

useSeoMeta({
  title: 'Sgilt - Organisez votre événement en Alsace',

  description:
    "Trouvez les bons prestataires en Alsace pour votre mariage, anniversaire ou événement d'entreprise.",

  ogTitle: 'Organisez votre événement en Alsace avec Sgilt',

  ogDescription:
    'Trouvez les bons prestataires, échangez avec eux et suivez vos réservations au même endroit.',

  ogImage: 'https://sgilt.alsace/images/sgilt-social.jpeg',

  // Titre, description et image pour X : repris des balises Open Graph ci-dessus. Seul le format de
  // carte n'a pas d'équivalent Open Graph (sans lui, X affiche la petite carte).
  twitterCard: 'summary_large_image',
})
</script>

<style scoped lang="scss">
.home-page {
  width: 100%;
}
</style>
