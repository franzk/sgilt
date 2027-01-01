<!--
  Onglet « Mon profil » de l'espace prestataire (/pro/mon-profil), réservé au prestataire externe
  (GUEST, sans fiche publique ; middleware pro-profile) : son nom et l'invitation à devenir
  prestataire Sgilt (GuestProfile). Le prestataire Sgilt a, lui, « Ma page » (/pro/ma-page).
-->
<template>
  <GuestProfile v-if="prestataire" :fiche="prestataire" />
</template>

<script setup lang="ts">
import GuestProfile from '~/components/pro/GuestProfile.vue'
import { useMaFiche } from '~/data/prestataire/useMaFiche'

definePageMeta({ layout: 'pro', middleware: 'pro-profile' })
useHead({ title: 'Mon profil' })

const { fiche: prestataire } = useMaFiche()
</script>
