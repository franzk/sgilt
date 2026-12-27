<!--
  Écran coordonnées du tunnel public : synthèse, coordonnées du visiteur (sauf utilisateur connecté,
  `skipContact`) et message au prestataire, puis envoi. Pour un prestataire externe
  (`summary.external`) : textes de création de l'événement, pas de message, et l'adresse du
  prestataire refusée comme adresse du visiteur.
-->
<template>
  <div class="coordonnees">
    <div class="column">
      <DemandeHeader
        class="header"
        :prestataire-name="summary.prestataireName"
        :prestataire-image="summary.prestataireImage"
        :external="summary.external"
        @back="$emit('back')"
      />

      <h1 class="title">
        {{ summary.external ? $t('tunnel.externe.coordonnees-title') : $t('tunnel.coordonnees.title') }}
      </h1>
      <p class="subtitle">
        {{
          summary.external
            ? $t('tunnel.externe.coordonnees-subtitle', { name: summary.prestataireName })
            : $t('tunnel.coordonnees.subtitle', { name: summary.prestataireName })
        }}
      </p>

      <DemandeSummaryCard class="summary" :summary="summary" />

      <!-- ── Vos coordonnées (connues pour un utilisateur connecté) ─────────────── -->
      <section v-if="!skipContact" class="section">
        <h2 class="section-title">{{ $t('tunnel.coordonnees.contact-title') }}</h2>
        <p class="section-subtitle">
          {{
            summary.external
              ? $t('tunnel.externe.contact-subtitle')
              : $t('tunnel.coordonnees.contact-subtitle')
          }}
        </p>

        <div class="name-row">
          <label class="field-group">
            <span class="field-label">
              {{ $t('tunnel.coordonnees.field-prenom') }}<span class="required">*</span>
            </span>
            <span class="field" :class="{ invalid: errors.prenom }">
              <UserIcon class="icon" aria-hidden="true" />
              <input
                ref="prenomInput"
                v-model="state.prenom"
                class="input"
                type="text"
                name="given-name"
                autocomplete="given-name"
                :placeholder="$t('tunnel.coordonnees.prenom-placeholder')"
              />
            </span>
            <span v-if="errors.prenom" class="error">{{ errors.prenom }}</span>
          </label>

          <label class="field-group">
            <span class="field-label">
              {{ $t('tunnel.coordonnees.field-nom') }}<span class="required">*</span>
            </span>
            <span class="field" :class="{ invalid: errors.nom }">
              <UserIcon class="icon" aria-hidden="true" />
              <input
                ref="nomInput"
                v-model="state.nom"
                class="input"
                type="text"
                name="family-name"
                autocomplete="family-name"
                :placeholder="$t('tunnel.coordonnees.nom-placeholder')"
              />
            </span>
            <span v-if="errors.nom" class="error">{{ errors.nom }}</span>
          </label>
        </div>

        <label class="field-group">
          <span class="field-label">
            {{ $t('tunnel.coordonnees.field-email') }}<span class="required">*</span>
          </span>
          <span class="field" :class="{ invalid: errors.email }">
            <MailIcon class="icon" aria-hidden="true" />
            <input
              ref="emailInput"
              v-model="state.email"
              class="input"
              type="email"
              name="email"
              autocomplete="email"
              :placeholder="$t('tunnel.coordonnees.email-placeholder')"
            />
          </span>
          <span v-if="errors.email" class="error">{{ errors.email }}</span>
        </label>

        <label class="field-group">
          <span class="field-label">
            {{ $t('tunnel.coordonnees.field-phone') }}<span class="required">*</span>
          </span>
          <span class="field" :class="{ invalid: errors.telephone }">
            <PhoneIcon class="icon" aria-hidden="true" />
            <input
              ref="telephoneInput"
              v-model="state.telephone"
              class="input"
              type="tel"
              name="tel"
              autocomplete="tel"
              :placeholder="$t('tunnel.coordonnees.phone-placeholder')"
            />
          </span>
          <span v-if="errors.telephone" class="error">{{ errors.telephone }}</span>
        </label>
      </section>

      <!-- ── Votre message (pas pour un prestataire externe : rien ne lui est envoyé) ── -->
      <section v-if="!summary.external" class="section">
        <h2 class="section-title">{{ $t('tunnel.coordonnees.message-title') }}</h2>
        <p class="section-subtitle">
          {{ $t('tunnel.coordonnees.message-subtitle', { name: summary.prestataireName }) }}
        </p>
        <span class="message-field">
          <Chat3Icon class="icon" aria-hidden="true" />
          <textarea
            v-model="state.prestataireMessage"
            class="textarea"
            rows="4"
            :maxlength="MESSAGE_MAX_LENGTH"
            :aria-label="$t('tunnel.coordonnees.message-title')"
            :placeholder="$t('tunnel.coordonnees.message-placeholder')"
          />
          <span class="counter">
            {{ (state.prestataireMessage ?? '').length }}/{{ MESSAGE_MAX_LENGTH }}
          </span>
        </span>
      </section>

      <!-- ── Actions ─────────────────────────────────────────────────────────── -->
      <button class="cta primary" type="button" @click="onSubmit">
        <SendPlaneIcon class="icon" aria-hidden="true" />
        {{ summary.external ? $t('tunnel.externe.submit') : $t('tunnel.coordonnees.submit') }}
      </button>
      <p v-if="submitError" class="submit-error">{{ submitError }}</p>
      <button class="cta secondary" type="button" @click="$emit('back')">
        <ArrowLeftIcon class="icon" aria-hidden="true" />
        {{ $t('tunnel.coordonnees.back-to-recap') }}
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import {
  ArrowLeftIcon,
  Chat3Icon,
  MailIcon,
  PhoneIcon,
  SendPlaneIcon,
  UserIcon,
} from '@remixicons/vue/line'
import DemandeHeader from '~/components/demande/DemandeHeader.vue'
import DemandeSummaryCard from '~/components/demande/DemandeSummaryCard.vue'
import { useDemande } from '~/composables/useDemande'
import type { DemandeSummary } from '~/types/demande'
import { validateEmail, validatePhone } from '~/utils/contactValidation'

// Même limite que la validation back (InitOnboardingRequest.prestataireMessage).
const MESSAGE_MAX_LENGTH = 1000

const props = defineProps<{
  summary: DemandeSummary
  // Utilisateur connecté : ses coordonnées sont celles de son compte, seul le message est demandé.
  skipContact?: boolean
}>()

const emit = defineEmits<{
  back: []
  send: []
}>()

const { t } = useI18n()
const { state, submitting, submitError } = useDemande()

// ── Validation ────────────────────────────────────────────────────────────────
// Erreurs affichées au clic sur « Envoyer », puis mises à jour en direct.

type ContactField = 'prenom' | 'nom' | 'email' | 'telephone'

// Ordre d'affichage : le défilement va à la première erreur.
const CONTACT_FIELDS: ContactField[] = ['prenom', 'nom', 'email', 'telephone']

const submitAttempted = ref(false)

const errors = computed<Record<ContactField, string | null>>(() => {
  if (!submitAttempted.value) return { prenom: null, nom: null, email: null, telephone: null }
  const required = t('tunnel.coordonnees.error-required')
  return {
    prenom: state.prenom.trim() ? null : required,
    nom: state.nom.trim() ? null : required,
    email: !state.email.trim()
      ? required
      : !validateEmail(state.email)
        ? t('tunnel.coordonnees.error-email')
        : isPrestataireEmail(state.email)
          ? t('tunnel.externe.error-prestataire-email')
          : null,
    telephone: !state.telephone.trim()
      ? required
      : validatePhone(state.telephone)
        ? null
        : t('tunnel.coordonnees.error-phone'),
  }
})

// Prestataire externe : l'adresse saisie pour lui ne peut pas être celle de l'organisateur.
function isPrestataireEmail(value: string): boolean {
  const prestataireEmail = state.externe?.email
  return !!prestataireEmail && value.trim().toLowerCase() === prestataireEmail.trim().toLowerCase()
}

const inputs = {
  prenom: useTemplateRef<HTMLInputElement>('prenomInput'),
  nom: useTemplateRef<HTMLInputElement>('nomInput'),
  email: useTemplateRef<HTMLInputElement>('emailInput'),
  telephone: useTemplateRef<HTMLInputElement>('telephoneInput'),
}

// Coordonnées valides : la page envoie la demande (POST /onboarding/demande, ou /onboarding/externe
// pour un prestataire externe).
function onSubmit() {
  if (submitting.value) return
  if (props.skipContact) {
    emit('send')
    return
  }
  submitAttempted.value = true
  const firstError = CONTACT_FIELDS.find((field) => errors.value[field])
  if (firstError) {
    const input = inputs[firstError].value
    input?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    input?.focus({ preventScroll: true })
    return
  }
  emit('send')
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.submit-error {
  font-size: 0.85rem;
  color: $state-error;
  margin: 0;
}

.coordonnees {
  display: flex;
  justify-content: center;
  flex: 1;
  background: $surface-white;

  .column {
    display: flex;
    flex-direction: column;
    width: 100%;
    max-width: 30rem;
    padding: $spacing-m $section-padding-x $spacing-xl;

    .header {
      margin-bottom: $spacing-l;
    }

    .title {
      margin: 0;
      color: $text-primary;
      font-family: 'Cormorant Garamond', serif;
      font-size: clamp(1.75rem, 7vw, 2.25rem);
      font-weight: $font-weight-medium;
      line-height: 1.2;
    }

    .subtitle {
      margin: $spacing-xs 0 0;
      color: $text-secondary;
      font-size: $font-size-md;
      line-height: $line-height-normal;
    }

    .summary {
      margin-top: $spacing-l;
    }

    // ── Sections ───────────────────────────────────────────────────────────────
    .section {
      display: flex;
      flex-direction: column;
      gap: $spacing-s;
      margin-top: $spacing-l;

      .section-title {
        margin: 0;
        color: $text-primary;
        font-size: $font-size-xs;
        font-weight: $font-weight-semibold;
        letter-spacing: 0.14em;
        text-transform: uppercase;
      }

      .section-subtitle {
        margin: 0;
        color: $text-secondary;
        font-size: $font-size-sm;
        line-height: $line-height-normal;
      }

      .name-row {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: $spacing-s;
      }

      .field-group {
        display: flex;
        flex-direction: column;
        gap: $spacing-xs;
        min-width: 0;

        .field-label {
          color: $text-primary;
          font-size: $font-size-sm;
          font-weight: $font-weight-semibold;

          .required {
            margin-left: 0.25rem;
            color: $state-error;
          }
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

            &::placeholder {
              color: $text-secondary;
              opacity: 0.6;
            }
          }
        }

        .error {
          color: $state-error;
          font-size: $font-size-xs;
        }
      }

      .message-field {
        position: relative;
        display: flex;
        gap: $spacing-s;
        padding: $spacing-m $spacing-m 2rem;
        border: 1.5px solid $divider-color;
        border-radius: $radius-lg;
        background: $surface-white;
        transition: border-color 180ms ease;

        &:focus-within {
          border-color: $brand-accent;
        }

        .icon {
          flex-shrink: 0;
          width: 1.25rem;
          height: 1.25rem;
          color: $text-primary;
        }

        .textarea {
          flex: 1;
          min-height: 6rem;
          border: none;
          background: transparent;
          color: $text-primary;
          font-family: inherit;
          font-size: $font-size-sm;
          line-height: $line-height-normal;
          resize: none;
          outline: none;

          &::placeholder {
            color: $text-secondary;
            opacity: 0.6;
          }
        }

        .counter {
          position: absolute;
          right: $spacing-m;
          bottom: $spacing-s;
          color: $text-secondary;
          font-size: $font-size-xs;
          pointer-events: none;
        }
      }
    }

    // ── Actions ────────────────────────────────────────────────────────────────
    .cta {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: $spacing-xs;
      width: 100%;
      height: 3.25rem;
      border-radius: 9999px;
      font-family: inherit;
      cursor: pointer;

      &:focus-visible {
        outline: 3px solid $brand-primary;
        outline-offset: 4px;
      }

      .icon {
        width: 1.25rem;
        height: 1.25rem;
      }

      // Même bouton que le CTA du tunnel /organisation.
      &.primary {
        margin-top: $spacing-l;
        border: none;
        background: $brand-accent;
        color: $brand-primary;
        font-size: $font-size-md;
        font-weight: $font-weight-bold;
        box-shadow: 0 0.25rem 0.625rem rgba($brand-primary, 0.18);
      }

      &.secondary {
        margin-top: $spacing-s;
        border: 1.5px solid $divider-color;
        background: $surface-white;
        color: $text-primary;
        font-size: $font-size-sm;
      }
    }
  }
}
</style>
