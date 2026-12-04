<!--
  Écran d'erreur commun de l'application : une illustration, un grand titre, un texte, et les deux
  mêmes actions — « Se connecter » et « Contacter l'équipe Sgilt ». « Se connecter » peut être
  masqué quand la personne n'a pas de compte (showLogin à false).
  Mobile : illustration au-dessus du texte ; desktop : illustration à gauche, texte à droite.
  Utilisé par la page d'atterrissage des liens email (/onboarding/verify) ; à reprendre pour les 404.
-->
<template>
  <div class="error-screen">
    <img class="illustration" :src="image" alt="" />
    <div class="content">
      <!-- trois traits jaunes au-dessus du titre, comme les éclats de l'illustration -->
      <svg class="sparkle" viewBox="0 0 40 24" aria-hidden="true">
        <line x1="6" y1="10" x2="12" y2="18" />
        <line x1="20" y1="3" x2="20" y2="15" />
        <line x1="34" y1="10" x2="28" y2="18" />
      </svg>
      <h1 class="title">{{ title }}</h1>
      <p class="text">{{ text }}</p>
      <div class="actions">
        <button v-if="showLogin" type="button" class="btn-login" @click="handleLogin">
          <UserIcon class="icon" aria-hidden="true" />
          {{ $t('error-screen.login-cta') }}
        </button>
        <NuxtLink to="/m/nous-contacter" class="btn-contact">
          <MailIcon class="icon" aria-hidden="true" />
          {{ $t('error-screen.contact-cta') }}
        </NuxtLink>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { MailIcon, UserIcon } from '@remixicons/vue/line'

interface Props {
  // chemin de l'illustration (dossier public), ex. /images/errors/panneau-casse.png
  image: string
  title: string
  text: string
  // bouton « Se connecter » — à masquer quand la personne n'a pas de compte
  showLogin?: boolean
}

withDefaults(defineProps<Props>(), { showLogin: true })

const { login } = useKeycloak()

function handleLogin(): void {
  login({ redirectUri: window.location.origin + '/auth/redirect' })
}
</script>

<style lang="scss" scoped>
@use '@/assets/styles/base' as *;

.error-screen {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: $spacing-l;
  width: 100%;
  max-width: 30rem;

  @media (min-width: $breakpoint-desktop) {
    flex-direction: row;
    gap: $spacing-xxl;
    max-width: 64rem;
  }

  .illustration {
    display: block;
    width: 70%;
    max-width: 16rem;
    height: auto;

    @media (min-width: $breakpoint-desktop) {
      width: 26rem;
      max-width: none;
      flex-shrink: 0;
    }
  }

  .content {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: $spacing-m;
    width: 100%;

    .sparkle {
      width: 2.75rem;
      height: auto;
      margin-bottom: calc(-1 * #{$spacing-s});

      line {
        stroke: $brand-accent;
        stroke-width: 3.5;
        stroke-linecap: round;
      }
    }

    .title {
      font-family: 'Cormorant Garamond', serif;
      font-size: 2.6rem;
      font-weight: 700;
      color: $brand-primary;
      line-height: 1.05;
      margin: 0;

      @media (min-width: $breakpoint-desktop) {
        font-size: 3.2rem;
      }
    }

    .text {
      font-size: $font-size-md;
      color: $text-primary;
      line-height: 1.6;
      margin: 0;
      // retours à la ligne voulus dans les textes i18n (\n)
      white-space: pre-line;
    }

    .actions {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: $spacing-s;
      margin-top: $spacing-xs;

      .btn-login,
      .btn-contact {
        display: inline-flex;
        align-items: center;
        gap: $spacing-s;
        font-size: $font-size-md;
        font-weight: $font-weight-semibold;
        font-family: inherit;
        padding: $spacing-s $spacing-l;
        border-radius: $border-radius-xxl;
        color: $brand-primary;
        text-decoration: none;
        cursor: pointer;

        .icon {
          width: 1.25rem;
          height: 1.25rem;
          flex-shrink: 0;
        }
      }

      .btn-login {
        background: $brand-accent;
        border: $border-width-s solid $brand-accent;
      }

      .btn-contact {
        background: transparent;
        border: $border-width-s solid $brand-primary;
      }
    }
  }
}
</style>
