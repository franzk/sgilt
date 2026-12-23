<!--
  Onglet « Mon profil » d'un prestataire externe (GUEST), à la place de « Ma page » (/pro/ma-page) :
  il n'a pas de fiche publique. Il y corrige le nom sous lequel les organisateurs le voient (saisi
  par l'organisateur qui l'a ajouté), et trouve l'invitation à devenir prestataire Sgilt, qui passe
  par un contact avec Sgilt (le passage en prestataire publié reste une décision de Sgilt).
-->
<template>
  <div class="guest-profile">
    <h1 class="title">{{ $t('pro.guest-profile.title') }}</h1>

    <section class="card">
      <label class="field-group">
        <span class="field-label">{{ $t('pro.guest-profile.name-label') }}</span>
        <span class="field" :class="{ invalid: nameError }">
          <UserIcon class="icon" aria-hidden="true" />
          <input v-model="name" class="input" type="text" :maxlength="NAME_MAX_LENGTH" @input="saved = false" />
        </span>
        <span v-if="nameError" class="error">{{ nameError }}</span>
        <span v-else class="hint">{{ $t('pro.guest-profile.name-hint') }}</span>
      </label>
      <div class="actions">
        <SgiltButton :loading="saving" @click="saveName">{{ $t('pro.guest-profile.save') }}</SgiltButton>
        <span v-if="saved" class="saved">
          <CheckIcon class="icon" aria-hidden="true" />
          {{ $t('pro.guest-profile.saved') }}
        </span>
      </div>
    </section>

    <section class="card become">
      <Store2Icon class="become-icon" aria-hidden="true" />
      <h2 class="become-title">{{ $t('pro.guest-profile.become-title') }}</h2>
      <p class="become-text">{{ $t('pro.guest-profile.become-text') }}</p>
      <a class="become-cta" :href="contactHref">
        <MailIcon class="icon" aria-hidden="true" />
        {{ $t('pro.guest-profile.become-cta') }}
      </a>
    </section>
  </div>
</template>

<script setup lang="ts">
import { CheckIcon, MailIcon, Store2Icon, UserIcon } from '@remixicons/vue/line'
import SgiltButton from '~/components/basics/buttons/SgiltButton.vue'
import type { PrestataireDetail } from '~/data/prestataire/domain/PrestataireDetail'
import { renameMaFiche } from '~/data/prestataire/service/prestataireService'
import { invalidateMaFiche, loadMaFiche } from '~/data/prestataire/useMaFiche'

const props = defineProps<{
  fiche: PrestataireDetail
}>()

const { t } = useI18n()

// même limite que la saisie de l'organisateur (ExternalPrestataireForm)
const NAME_MAX_LENGTH = 120
const CONTACT_EMAIL = 'contact@sgilt.alsace'

const name = ref<string>(props.fiche.name)
const nameError = ref<string | null>(null)
const saving = ref(false)
const saved = ref(false)

// mail prêt à envoyer : objet et nom du prestataire, pour que Sgilt le retrouve
const contactHref = computed<string>(() => {
  const subject = encodeURIComponent(t('pro.guest-profile.become-mail-subject'))
  const body = encodeURIComponent(t('pro.guest-profile.become-mail-body', { name: props.fiche.name }))
  return `mailto:${CONTACT_EMAIL}?subject=${subject}&body=${body}`
})

async function saveName(): Promise<void> {
  const trimmed = name.value.trim()
  if (!trimmed) {
    nameError.value = t('pro.guest-profile.name-required')
    return
  }
  nameError.value = null
  if (trimmed === props.fiche.name) {
    name.value = trimmed
    saved.value = true
    return
  }

  saving.value = true
  try {
    await renameMaFiche(trimmed)
    // la fiche partagée (en-tête, accueil…) est rechargée avec le nouveau nom
    invalidateMaFiche()
    await loadMaFiche()
    name.value = trimmed
    saved.value = true
  } catch {
    nameError.value = t('pro.guest-profile.save-error')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.guest-profile {
  display: flex;
  flex-direction: column;
  gap: $spacing-m;
  min-height: 100%;
  padding: $spacing-m;
  background-color: $brand-background-alt;

  .title {
    margin: 0;
    color: $text-primary;
    font-family: 'Cormorant Garamond', serif;
    font-size: 1.75rem;
    font-weight: $font-weight-medium;
    line-height: 1.2;
  }

  .card {
    display: flex;
    flex-direction: column;
    gap: $spacing-m;
    padding: $spacing-m;
    border-radius: $radius-md;
    background: $surface-white;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);

    .field-group {
      display: flex;
      flex-direction: column;
      gap: $spacing-xs;
      min-width: 0;

      .field-label {
        color: $text-primary;
        font-size: $font-size-sm;
        font-weight: $font-weight-semibold;
      }

      .field {
        display: flex;
        align-items: center;
        gap: $spacing-s;
        height: 3.25rem;
        padding: 0 $spacing-m;
        border: 1.5px solid $divider-color;
        border-radius: $radius-lg;
        background: $surface-white;
        transition: border-color 180ms ease;

        &:focus-within {
          border-color: $brand-accent;
        }

        &.invalid {
          border-color: $state-error;
        }

        .icon {
          flex-shrink: 0;
          width: 1.25rem;
          height: 1.25rem;
          color: $text-primary;
        }

        .input {
          flex: 1;
          min-width: 0;
          height: 100%;
          border: none;
          background: transparent;
          color: $text-primary;
          font-family: inherit;
          font-size: $font-size-sm;
          outline: none;
        }
      }

      .error {
        color: $state-error;
        font-size: $font-size-xs;
      }

      .hint {
        color: $text-secondary;
        font-size: $font-size-xs;
      }
    }

    .actions {
      display: flex;
      align-items: center;
      gap: $spacing-m;

      .saved {
        display: inline-flex;
        align-items: center;
        gap: $spacing-xxs;
        color: $text-secondary;
        font-size: $font-size-sm;

        .icon {
          width: 1rem;
          height: 1rem;
        }
      }
    }

    &.become {
      gap: $spacing-s;
      align-items: flex-start;

      .become-icon {
        width: 1.75rem;
        height: 1.75rem;
        color: $brand-accent;
      }

      .become-title {
        margin: 0;
        color: $text-primary;
        font-size: $font-size-md;
        font-weight: $font-weight-semibold;
      }

      .become-text {
        margin: 0;
        color: $text-secondary;
        font-size: $font-size-sm;
        line-height: $line-height-normal;
      }

      .become-cta {
        display: inline-flex;
        align-items: center;
        gap: $spacing-xs;
        margin-top: $spacing-xs;
        color: $text-primary;
        font-size: $font-size-sm;
        font-weight: $font-weight-semibold;
        text-decoration: underline;

        .icon {
          width: 1rem;
          height: 1rem;
        }
      }
    }
  }
}
</style>
