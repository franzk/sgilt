<!--
  Formulaire d'ajout d'un prestataire trouvé hors Sgilt (prestataire externe), commun au parcours
  public (/evenement/ajouter-prestataire) et à l'espace connecté
  (/app/events/:id/ajouter-prestataire) : nom (obligatoire), e-mail (facultatif : le prestataire est
  alors invité), où en est l'organisateur avec lui (statut de départ, obligatoire) et, quand on ne
  vient pas d'une rubrique, la rubrique où le ranger (celles de l'événement, puis « Autre »).
  Les erreurs s'affichent au clic sur le bouton, puis se mettent à jour en direct. La page envoie
  l'ajout (`submit`) et décide de la navigation. En connecté, l'e-mail de l'organisateur lui-même
  (`organizerEmail`) est refusé sur le champ. `initialDraft` : saisie à reprendre (retour depuis
  les écrans suivants du parcours public).
-->
<template>
  <div class="external-prestataire-form">
    <div class="column">
      <button class="back" type="button" @click="$emit('back')">
        <ArrowLeftIcon class="icon" aria-hidden="true" />
        {{ $t('tunnel.demande-header.back') }}
      </button>

      <h1 class="title">{{ $t('evenement.external-form.title') }}</h1>
      <p class="subtitle">{{ $t('evenement.external-form.subtitle') }}</p>

      <!-- Venue d'une rubrique : rappel de la rubrique, non modifiable ici. -->
      <span
        v-if="fixedRubriqueKey"
        class="rubrique-chip"
        :style="{ '--rubrique-color': rubriqueAccent(fixedRubriqueKey) }"
      >
        <component :is="rubriqueIcon(fixedRubriqueKey)" class="icon" aria-hidden="true" />
        {{ $t(`evenement.rubriques.${fixedRubriqueKey}`) }}
      </span>

      <!-- ── Le prestataire ──────────────────────────────────────────────────── -->
      <section class="section">
        <label class="field-group">
          <span class="field-label">
            {{ $t('evenement.external-form.name-label') }}<span class="required">*</span>
          </span>
          <span class="field" :class="{ invalid: errors.name }">
            <UserIcon class="icon" aria-hidden="true" />
            <input
              ref="nameInput"
              v-model="name"
              class="input"
              type="text"
              :maxlength="NAME_MAX_LENGTH"
              :placeholder="$t('evenement.external-form.name-placeholder')"
            />
          </span>
          <span v-if="errors.name" class="error">{{ errors.name }}</span>
        </label>

        <label class="field-group">
          <span class="field-label">
            {{ $t('evenement.external-form.email-label') }}
            <span class="optional">{{ $t('evenement.external-form.optional') }}</span>
          </span>
          <span class="field" :class="{ invalid: errors.email }">
            <MailIcon class="icon" aria-hidden="true" />
            <input
              ref="emailInput"
              v-model="email"
              class="input"
              type="email"
              autocomplete="off"
              :placeholder="$t('evenement.external-form.email-placeholder')"
            />
          </span>
          <span v-if="errors.email" class="error">{{ errors.email }}</span>
          <span v-else class="hint">{{ $t('evenement.external-form.email-hint') }}</span>
        </label>
      </section>

      <!-- ── Où en êtes-vous ? ───────────────────────────────────────────────── -->
      <fieldset ref="statusFieldset" class="section choices">
        <legend class="field-label">
          {{ $t('evenement.external-form.status-label') }}<span class="required">*</span>
        </legend>
        <label
          v-for="option in EXTERNAL_RESERVATION_START_STATUSES"
          :key="option"
          class="choice"
          :class="{ selected: status === option, invalid: errors.status }"
        >
          <input v-model="status" class="radio" type="radio" name="status" :value="option" />
          <span class="choice-text">
            <span class="choice-label">
              {{ $t(`evenement.external-form.statuses.${option}.label`) }}
            </span>
            <span class="choice-description">
              {{ $t(`evenement.external-form.statuses.${option}.description`) }}
            </span>
          </span>
        </label>
        <span v-if="errors.status" class="error">{{ errors.status }}</span>
      </fieldset>

      <!-- ── Rubrique (quand on ne vient pas d'une rubrique) ──────────────────── -->
      <fieldset v-if="!fixedRubriqueKey" ref="rubriqueFieldset" class="section choices">
        <legend class="field-label">
          {{ $t('evenement.external-form.rubrique-label') }}<span class="required">*</span>
        </legend>
        <label
          v-for="key in rubriqueOptions"
          :key="key"
          class="choice compact"
          :class="{ selected: rubriqueKey === key, invalid: errors.rubrique }"
          :style="{ '--rubrique-color': rubriqueAccent(key) }"
        >
          <input v-model="rubriqueKey" class="radio" type="radio" name="rubrique" :value="key" />
          <component :is="rubriqueIcon(key)" class="rubrique-icon" aria-hidden="true" />
          <span class="choice-label">{{ $t(`evenement.rubriques.${key}`) }}</span>
        </label>
        <span v-if="errors.rubrique" class="error">{{ errors.rubrique }}</span>
      </fieldset>

      <!-- ── Envoi ───────────────────────────────────────────────────────────── -->
      <button class="cta" type="button" :disabled="submitting" @click="onSubmit">
        <span v-if="submitting" class="spinner" aria-hidden="true" />
        <AddIcon v-else class="icon" aria-hidden="true" />
        {{ $t('evenement.external-form.submit') }}
      </button>
      <p v-if="submitError" class="submit-error">{{ submitError }}</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { AddIcon, ArrowLeftIcon, MailIcon, UserIcon } from '@remixicons/vue/line'
import { rubriqueAccent, rubriqueIcon } from '~/constants/event-rubriques'
import {
  EXTERNAL_RESERVATION_START_STATUSES,
  type ExternalPrestataireDraft,
  type ExternalReservationStartStatus,
} from '~/data/evenement/domain/ExternalPrestataireDraft'
import { validateEmail } from '~/utils/contactValidation'

// Rubrique de ce qu'aucune rubrique du template ne regroupe (TemplateService.RUBRIQUE_AUTRE côté back).
const RUBRIQUE_AUTRE = 'autre'
const NAME_MAX_LENGTH = 120

const props = defineProps<{
  // Rubriques de l'événement, dans l'ordre d'affichage : les choix de rubrique (« Autre » en plus).
  rubriqueKeys: string[]
  // Rubrique d'où l'on vient : imposée, le choix de rubrique n'est pas affiché.
  fixedRubriqueKey: string | null
  // Envoi en cours (bouton désactivé avec un spinner) et son échec éventuel.
  submitting?: boolean
  submitError?: string | null
  // E-mail de l'organisateur connecté : refusé comme e-mail du prestataire.
  organizerEmail?: string | null
  // Saisie précédente, reprise à l'ouverture du formulaire.
  initialDraft?: ExternalPrestataireDraft | null
}>()

const emit = defineEmits<{
  back: []
  submit: [draft: ExternalPrestataireDraft]
}>()

const { t } = useI18n()

const name = ref(props.initialDraft?.name ?? '')
const email = ref(props.initialDraft?.email ?? '')
const status = ref<ExternalReservationStartStatus | null>(props.initialDraft?.status ?? null)
const rubriqueKey = ref<string | null>(props.initialDraft?.rubriqueKey ?? null)

const rubriqueOptions = computed(() =>
  props.rubriqueKeys.includes(RUBRIQUE_AUTRE)
    ? props.rubriqueKeys
    : [...props.rubriqueKeys, RUBRIQUE_AUTRE],
)

// ── Validation ────────────────────────────────────────────────────────────────
// Erreurs affichées au clic sur le bouton, puis mises à jour en direct.

const submitAttempted = ref(false)

const errors = computed(() => {
  if (!submitAttempted.value) return { name: null, email: null, status: null, rubrique: null }
  const required = t('tunnel.coordonnees.error-required')
  return {
    name: name.value.trim() ? null : required,
    email: emailError(),
    status: status.value ? null : t('evenement.external-form.error-choice'),
    rubrique:
      props.fixedRubriqueKey || rubriqueKey.value
        ? null
        : t('evenement.external-form.error-choice'),
  }
})

// E-mail facultatif ; s'il est saisi : bien formé, et pas celui de l'organisateur lui-même.
function emailError(): string | null {
  const value = email.value.trim()
  if (!value) return null
  if (!validateEmail(value)) return t('tunnel.coordonnees.error-email')
  if (props.organizerEmail && value.toLowerCase() === props.organizerEmail.trim().toLowerCase()) {
    return t('evenement.external-form.error-own-email')
  }
  return null
}

const nameInput = useTemplateRef<HTMLInputElement>('nameInput')
const emailInput = useTemplateRef<HTMLInputElement>('emailInput')
const statusFieldset = useTemplateRef<HTMLFieldSetElement>('statusFieldset')
const rubriqueFieldset = useTemplateRef<HTMLFieldSetElement>('rubriqueFieldset')

// Amène la première erreur à l'écran (ordre d'affichage), et y place le focus pour un champ texte.
function revealFirstError() {
  const firstError = [
    errors.value.name && nameInput.value,
    errors.value.email && emailInput.value,
    errors.value.status && statusFieldset.value,
    errors.value.rubrique && rubriqueFieldset.value,
  ].find((el): el is HTMLElement => el instanceof HTMLElement)
  firstError?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  if (firstError instanceof HTMLInputElement) firstError.focus({ preventScroll: true })
}

function onSubmit() {
  if (props.submitting) return
  submitAttempted.value = true
  const chosenRubrique = props.fixedRubriqueKey ?? rubriqueKey.value
  if (Object.values(errors.value).some(Boolean) || !status.value || !chosenRubrique) {
    revealFirstError()
    return
  }
  emit('submit', {
    name: name.value.trim(),
    email: email.value.trim() || null,
    status: status.value,
    rubriqueKey: chosenRubrique,
  })
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.external-prestataire-form {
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

    // Même retour que l'en-tête de la demande (DemandeHeader).
    .back {
      display: inline-flex;
      align-self: flex-start;
      align-items: center;
      gap: $spacing-xxs;
      margin-bottom: $spacing-l;
      padding: 0;
      border: none;
      background: none;
      color: $text-primary;
      font-family: inherit;
      font-size: $font-size-sm;
      cursor: pointer;

      .icon {
        width: 1.125rem;
        height: 1.125rem;
      }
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

    // Rubrique imposée, dans ses tons (--rubrique-color).
    .rubrique-chip {
      display: inline-flex;
      align-self: flex-start;
      align-items: center;
      gap: $spacing-xs;
      margin-top: $spacing-m;
      padding: $spacing-xs $spacing-s;
      border-radius: 9999px;
      background: color-mix(in srgb, var(--rubrique-color) 12%, $surface-white);
      color: $text-primary;
      font-size: $font-size-sm;
      font-weight: $font-weight-semibold;

      .icon {
        width: 1.125rem;
        height: 1.125rem;
        color: var(--rubrique-color);
      }
    }

    // ── Sections ───────────────────────────────────────────────────────────────
    .section {
      display: flex;
      flex-direction: column;
      gap: $spacing-m;
      margin: $spacing-l 0 0;
      padding: 0;
      border: none;
      min-width: 0;
    }

    .field-label {
      padding: 0;
      color: $text-primary;
      font-size: $font-size-sm;
      font-weight: $font-weight-semibold;

      .required {
        margin-left: 0.25rem;
        color: $state-error;
      }

      .optional {
        margin-left: $spacing-xxs;
        color: $text-secondary;
        font-weight: $font-weight-regular;
      }
    }

    .error {
      color: $state-error;
      font-size: $font-size-xs;
    }

    // Champs texte : mêmes champs que les coordonnées de la demande (DemandeCoordonnees).
    .field-group {
      display: flex;
      flex-direction: column;
      gap: $spacing-xs;
      min-width: 0;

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

      .hint {
        color: $text-secondary;
        font-size: $font-size-xs;
        line-height: $line-height-normal;
      }
    }

    // Choix uniques (statut, rubrique) : cartes cliquables, la sélection en bordure d'accent.
    .choices {
      gap: $spacing-s;

      .choice {
        display: flex;
        align-items: center;
        gap: $spacing-s;
        padding: $spacing-s $spacing-m;
        border: 1.5px solid $divider-color;
        border-radius: $radius-lg;
        background: $surface-white;
        cursor: pointer;
        transition: border-color 180ms ease;

        &.invalid {
          border-color: $state-error;
        }

        &.selected {
          border-color: $brand-accent;
          background: rgba($brand-accent, 0.06);
        }

        .radio {
          flex-shrink: 0;
          width: 1.125rem;
          height: 1.125rem;
          margin: 0;
          accent-color: $brand-primary;
        }

        .choice-text {
          display: flex;
          flex-direction: column;
          gap: 0.125rem;
          min-width: 0;
        }

        .choice-label {
          color: $text-primary;
          font-size: $font-size-sm;
          font-weight: $font-weight-semibold;
        }

        .choice-description {
          color: $text-secondary;
          font-size: $font-size-xs;
          line-height: $line-height-normal;
        }

        .rubrique-icon {
          flex-shrink: 0;
          width: 1.25rem;
          height: 1.25rem;
          color: var(--rubrique-color);
        }

        &.compact {
          padding-block: $spacing-xs;
        }
      }
    }

    // ── Envoi ──────────────────────────────────────────────────────────────────
    // Même bouton que le CTA du tunnel de demande.
    .cta {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: $spacing-xs;
      width: 100%;
      height: 3.25rem;
      margin-top: $spacing-l;
      border: none;
      border-radius: 9999px;
      background: $brand-accent;
      color: $brand-primary;
      font-family: inherit;
      font-size: $font-size-md;
      font-weight: $font-weight-bold;
      cursor: pointer;
      box-shadow: 0 0.25rem 0.625rem rgba($brand-primary, 0.18);

      &:disabled {
        cursor: progress;
        opacity: 0.8;
      }

      &:focus-visible {
        outline: 3px solid $brand-primary;
        outline-offset: 4px;
      }

      .icon {
        width: 1.25rem;
        height: 1.25rem;
      }

      .spinner {
        width: 1.125rem;
        height: 1.125rem;
        border: 2px solid rgba($brand-primary, 0.3);
        border-top-color: $brand-primary;
        border-radius: 50%;
        animation: spin 0.8s linear infinite;
      }
    }

    .submit-error {
      margin: $spacing-s 0 0;
      color: $state-error;
      font-size: 0.85rem;
    }
  }
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
