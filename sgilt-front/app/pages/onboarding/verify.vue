<!--
  Page d'atterrissage du lien reçu par email (/onboarding/verify?token=…) : inscription client,
  invitation client depuis le BO, onboarding prestataire. Vérifie le lien puis fait créer le mot de
  passe ; sinon affiche l'erreur adaptée (lien invalide, expiré, déjà utilisé, remplacé) dans
  l'écran d'erreur commun (ErrorScreen).
  Le lien d'invitation d'un prestataire externe porte aussi &reservation=<id> : transmis à la
  confirmation, c'est le back qui décide d'y faire atterrir (réservation bien à ce prestataire).
-->
<template>
  <div class="verify-page">
    <div v-if="status === 'idle' || status === 'pending'" class="state-center">
      <p class="state-text">{{ $t('common.loading') }}</p>
    </div>

    <div v-else-if="pageError" class="state-center">
      <ErrorScreen
        :image="pageError.image"
        :title="pageError.title"
        :text="pageError.text"
        :show-login="pageError.showLogin"
      />
    </div>

    <template v-else>
      <div class="verify-content">
        <!-- ── Hero ────────────────────────────────────────────────────────────── -->
        <div class="hero">
          <div class="hero__top">
            <div class="hero__left">
              <span class="badge">
                <CheckboxCircleIcon class="badge__icon" />
                {{ $t('confirmation.badge') }}
              </span>
              <h1 class="hero__title">
                {{ $t('confirmation.hero-title-line1') }}<br />{{
                  $t('confirmation.hero-title-line2')
                }}
              </h1>
            </div>

            <div class="hero__illustration" aria-hidden="true">
              <OnboardingSuccess />
            </div>
          </div>

          <p class="hero__sub">{{ $t('confirmation.hero-sub') }}</p>
        </div>

        <!-- ── Card formulaire ─────────────────────────────────────────────────── -->
        <div class="card-wrapper">
          <form class="card" @submit.prevent="submit">
            <div class="card__header">
              <h2 class="card__title">{{ $t('confirmation.form.card-title') }}</h2>
              <p class="card__subtitle">{{ $t('confirmation.form.card-subtitle') }}</p>
            </div>

            <div class="email-row">
              <UserIcon class="email-row__icon" />
              <div class="email-row__text">
                <span class="email-row__label">{{
                  $t('confirmation.form.email-connected-label')
                }}</span>
                <span class="email-row__value">{{ email }}</span>
              </div>
            </div>

            <div class="field">
              <label class="label">{{ $t('confirmation.form.password-label') }}</label>
              <div class="input-wrapper">
                <input
                  v-model="password"
                  class="input"
                  :type="showPassword ? 'text' : 'password'"
                  required
                  autocomplete="new-password"
                  @blur="passwordTouched = true"
                />
                <button
                  type="button"
                  class="eye-btn"
                  :aria-label="
                    showPassword
                      ? $t('confirmation.form.hide-password')
                      : $t('confirmation.form.show-password')
                  "
                  @click="showPassword = !showPassword"
                >
                  <EyeOffIcon v-if="showPassword" />
                  <EyeIcon v-else />
                </button>
              </div>
              <ul v-if="passwordTouched" class="password-rules">
                <li
                  v-for="rule in passwordRules.filter((r) => !r.met)"
                  :key="rule.key"
                  class="rule"
                >
                  {{ $t(rule.key) }}
                </li>
              </ul>
            </div>

            <div class="field">
              <label class="label">{{ $t('confirmation.form.password-confirm-label') }}</label>
              <div class="input-wrapper">
                <input
                  v-model="passwordConfirm"
                  class="input"
                  :type="showPasswordConfirm ? 'text' : 'password'"
                  required
                  autocomplete="new-password"
                />
                <button
                  type="button"
                  class="eye-btn"
                  :aria-label="showPasswordConfirm ? 'Masquer' : 'Afficher'"
                  @click="showPasswordConfirm = !showPasswordConfirm"
                >
                  <EyeOffIcon v-if="showPasswordConfirm" />
                  <EyeIcon v-else />
                </button>
              </div>
            </div>

            <label class="terms">
              <input v-model="acceptedTerms" type="checkbox" class="terms__checkbox" />
              <i18n-t keypath="confirmation.form.terms-label" tag="span" scope="global">
                <template #cgu>
                  <a href="/m/cgu" target="_blank" rel="noopener">{{
                    $t('confirmation.form.terms-cgu')
                  }}</a>
                </template>
                <template #privacy>
                  <a href="/m/confidentialite" target="_blank" rel="noopener">{{
                    $t('confirmation.form.terms-privacy')
                  }}</a>
                </template>
              </i18n-t>
            </label>

            <p v-if="submitError" class="submit-error">{{ submitError }}</p>

            <button class="btn-submit" type="submit" :disabled="submitting || !acceptedTerms">
              ✨ {{ submitting ? $t('common.saving') : $t('confirmation.form.cta') }}
            </button>

            <p class="hint">{{ $t('confirmation.form.hint') }}</p>
          </form>

          <p class="security-note">🔒 {{ $t('confirmation.form.security-note') }}</p>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { FetchError } from 'ofetch'
import { CheckboxCircleIcon, UserIcon, EyeIcon, EyeOffIcon } from '@remixicons/vue/line'
import ErrorScreen from '~/components/shared/ErrorScreen.vue'
import { confirmOnboardingAccount } from '~/data/onboarding/api/onboardingApi'
import type { TokenExpiredResponseDto, VerifyTokenResponseDto } from '~/data/onboarding/dto/OnboardingDto'
import OnboardingSuccess from '~/assets/svg/OnboardingSuccess.vue'

const route = useRoute()
const { t } = useI18n()

// layout sans barre de navigation basse : la personne n'est pas encore connectée à son espace
definePageMeta({ layout: 'account' })
// titre d'onglet : celui de l'écran d'erreur quand le lien n'est pas utilisable
useHead(() => ({ title: pageError.value?.title ?? t('confirmation.page-title') }))

const token = Array.isArray(route.query.token) ? route.query.token[0] : route.query.token

// Réservation où atterrir après l'activation (lien d'invitation d'un prestataire externe). Simple
// indication, hors de la signature du lien : seul un UUID est transmis, le back vérifie qu'elle
// appartient bien au prestataire ; sinon (absente, trafiquée) l'atterrissage par défaut s'applique.
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const rawReservation = Array.isArray(route.query.reservation)
  ? route.query.reservation[0]
  : route.query.reservation
const reservationId =
  typeof rawReservation === 'string' && UUID_PATTERN.test(rawReservation) ? rawReservation : null

const {
  data,
  error: fetchError,
  status,
} = useApiFetch<VerifyTokenResponseDto>('/onboarding/verify', {
  query: { token },
})

const email = computed(() => data.value?.email ?? null)
const setPasswordToken = computed(() => data.value?.setPasswordToken ?? null)

// illustrations de l'écran d'erreur : panneau cassé par défaut, panneau validé quand le compte
// existe déjà (lien déjà utilisé), sablier quand le lien a expiré, emails en double quand le lien a
// été remplacé par une demande plus récente
const BROKEN_SIGN_IMAGE = '/images/errors/panneau-casse.png'
const CHECK_SIGN_IMAGE = '/images/errors/panneau-check.png'
const TIME_OUT_IMAGE = '/images/errors/time-out.png'
const DUPLICATE_EMAILS_IMAGE = '/images/errors/duplicate-emails.png'

// illustration, titre et texte de l'écran d'erreur ; « Se connecter » masqué quand la personne
// n'a pas de compte (showLogin à false), « Contacter » toujours présent
interface VerifyErrorState {
  image: string
  title: string
  text: string
  showLogin?: boolean
}

const pageError = computed<VerifyErrorState | null>(() => {
  if (!fetchError.value) return null
  const code = fetchError.value.statusCode
  // 400 — signature HMAC invalide ou JWT malformé (lien altéré/tronqué)
  if (code === 400) {
    return {
      image: BROKEN_SIGN_IMAGE,
      title: t('confirmation.error.invalid-title'),
      text: t('confirmation.error.invalid'),
    }
  }
  // 403 — lien déjà utilisé, tous flows confondus : cas typique, l'invité reclique sur son lien
  // d'invitation pour se connecter alors que son compte est déjà créé.
  // 404 — même cas : lien bien signé (sinon 400) mais introuvable, c'est-à-dire consommé avant que
  // les liens utilisés soient conservés en base (USED) — ils étaient alors supprimés, et seule la
  // création du compte les supprimait
  if (code === 403 || code === 404) {
    return {
      image: CHECK_SIGN_IMAGE,
      title: t('confirmation.error.already-used-title'),
      text: t('confirmation.error.already-used'),
    }
  }
  // 409 — lien d'inscription client remplacé par une demande plus récente : pas de compte (pas de
  // « Se connecter »), le bon lien est dans le dernier email reçu
  if (code === 409) {
    return {
      image: DUPLICATE_EMAILS_IMAGE,
      title: t('confirmation.error.cancelled-title'),
      text: t('confirmation.error.cancelled'),
      showLogin: false,
    }
  }
  if (code === 410) {
    // 410 — session/token expiré
    const flow = (fetchError.value.data as TokenExpiredResponseDto | undefined)?.flow
    // invitation client / prestataire : le compte existe déjà (sans mot de passe) → « mot de passe oublié »
    if (flow === 'PRESTATAIRE') {
      return {
        image: TIME_OUT_IMAGE,
        title: t('confirmation.error.expired-title'),
        text: t('confirmation.error.expired-prestataire'),
      }
    }
    // inscription client depuis le site : pas de compte, la demande reste en base (l'équipe peut
    // prolonger la session) → pas de « Se connecter »
    return {
      image: TIME_OUT_IMAGE,
      title: t('confirmation.error.expired-title'),
      text: t('confirmation.error.expired'),
      showLogin: false,
    }
  }
  // autres codes (500...) — pas d'état dédié
  return {
    image: BROKEN_SIGN_IMAGE,
    title: t('errors.generic.title'),
    text: t('confirmation.error.server'),
  }
})

const password = ref('')
const passwordConfirm = ref('')
const passwordTouched = ref(false)
const showPassword = ref(false)
const showPasswordConfirm = ref(false)
const acceptedTerms = ref(false)
const submitting = ref(false)
const submitError = ref<string | null>(null)

const passwordRules = computed(() => [
  { key: 'confirmation.form.password-rules.length', met: password.value.length >= 8 },
  { key: 'confirmation.form.password-rules.upper', met: /[A-Z]/.test(password.value) },
  { key: 'confirmation.form.password-rules.lower', met: /[a-z]/.test(password.value) },
  { key: 'confirmation.form.password-rules.digit', met: /[0-9]/.test(password.value) },
  { key: 'confirmation.form.password-rules.special', met: /[^A-Za-z0-9]/.test(password.value) },
  {
    key: 'confirmation.form.password-rules.not-email',
    met: !!password.value && password.value.toLowerCase() !== email.value?.toLowerCase(),
  },
])

const passwordValid = computed(() => passwordRules.value.every((r) => r.met))

async function submit(): Promise<void> {
  if (!passwordValid.value) {
    passwordTouched.value = true
    return
  }

  if (password.value !== passwordConfirm.value) {
    submitError.value = t('confirmation.submit.error.password-mismatch')
    return
  }

  if (!acceptedTerms.value) {
    return
  }

  submitting.value = true
  submitError.value = null

  try {
    const response = await confirmOnboardingAccount({
      setPasswordToken: setPasswordToken.value!,
      password: password.value,
      acceptedTerms: acceptedTerms.value,
      reservationId,
    })
    window.location.href = response.loginUrl
  } catch (e: unknown) {
    if (e instanceof FetchError) {
      if (e.statusCode === 400) {
        submitError.value = t('confirmation.submit.error.invalid-token')
      } else if (e.statusCode === 410) {
        submitError.value = t('confirmation.submit.error.session-expired')
      } else {
        submitError.value = t('confirmation.error.server')
      }
    } else {
      submitError.value = t('confirmation.error.server')
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style lang="scss" scoped>
@use '@/assets/styles/base' as *;

.verify-page {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  background: $surface-soft;

  @media (min-width: $breakpoint-desktop) {
    align-items: center;
    justify-content: center;
    padding: $spacing-xl $spacing-m;
  }
}

// ── Wrapper desktop deux colonnes ─────────────────────────────────────────────
.verify-content {
  display: contents;

  @media (min-width: $breakpoint-desktop) {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: $spacing-xxl;
    align-items: center;
    width: 100%;
    max-width: 960px;
  }
}

// ── États chargement / erreur ─────────────────────────────────────────────────
.state-center {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: $spacing-xl $spacing-m;

  .state-text {
    font-size: $font-size-md;
    color: $text-secondary;
    text-align: center;
  }
}

// ── Hero ──────────────────────────────────────────────────────────────────────
.hero {
  display: flex;
  flex-direction: column;
  padding: $spacing-l $spacing-m calc(#{$spacing-xxl} + #{$spacing-l});
  gap: $spacing-s;

  @media (min-width: $breakpoint-desktop) {
    padding: 0;
    gap: $spacing-l;
    justify-content: center;
  }

  &__top {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: $spacing-s;

    @media (min-width: $breakpoint-desktop) {
      flex-direction: column-reverse;
      align-items: flex-start;
      gap: $spacing-l;
    }
  }

  &__left {
    display: flex;
    flex-direction: column;
    gap: $spacing-s;
  }

  &__title {
    font-family: 'Cormorant Garamond', serif;
    font-size: 2.4rem;
    font-weight: 700;
    color: $brand-primary;
    margin: 0;
    line-height: 1.1;

    @media (min-width: $breakpoint-desktop) {
      font-size: 3.2rem;
    }
  }

  &__sub {
    font-size: $font-size-sm;
    color: $text-secondary;
    margin: 0;
    line-height: 1.55;

    @media (min-width: $breakpoint-desktop) {
      font-size: $font-size-md;
      max-width: 380px;
    }
  }

  &__illustration {
    flex: 1;
    display: flex;
    justify-content: center;

    margin-top: $spacing-xs;

    @media (min-width: $breakpoint-desktop) {
      width: 200px;
      margin-top: 0;
      justify-content: unset;
    }

    img {
      width: 100%;
      height: auto;
      display: block;
    }
  }
}

// ── Badge ─────────────────────────────────────────────────────────────────────
.badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px 4px 8px;
  background: rgba($state-success, 0.12);
  color: $state-success;
  border-radius: 999px;
  font-size: 0.75rem;
  font-weight: 600;
  width: fit-content;

  &__icon {
    width: 14px;
    height: 14px;
  }
}

// ── Card formulaire ───────────────────────────────────────────────────────────
.card-wrapper {
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 0 $spacing-m $spacing-xl;
  gap: $spacing-m;

  @media (max-width: #{$breakpoint-desktop - 1px}) {
    margin-top: calc(-1 * #{$spacing-xxl});
  }

  @media (min-width: $breakpoint-desktop) {
    flex: none;
    padding: 0;
  }
}

.card {
  background: $surface-white;
  border-radius: $radius-lg;
  box-shadow: 0 4px 24px $shadow-m;
  padding: $spacing-l $spacing-m;
  display: flex;
  flex-direction: column;
  gap: $spacing-m;

  @media (max-width: #{$breakpoint-desktop - 1px}) {
    border-radius: $radius-lg $radius-lg 0 0;
    box-shadow: 0 -4px 32px rgba(0, 0, 0, 0.08);
    padding: $spacing-l $spacing-m $spacing-xxl;
  }

  @media (min-width: $breakpoint-desktop) {
    padding: $spacing-xl $spacing-l;
  }

  &__header {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }

  &__title {
    font-family: 'Cormorant Garamond', serif;
    font-size: 1.35rem;
    font-weight: 700;
    color: $brand-primary;
    margin: 0;
  }

  &__subtitle {
    font-size: $font-size-sm;
    color: $text-secondary;
    margin: 0;
  }
}

// ── Email row ─────────────────────────────────────────────────────────────────
.email-row {
  display: flex;
  align-items: center;
  gap: $spacing-s;
  padding: $spacing-s $spacing-m;
  background: $surface-soft;
  border-radius: $radius-md;

  &__icon {
    width: 1.1rem;
    height: 1.1rem;
    color: $text-secondary;
    flex-shrink: 0;
  }

  &__text {
    display: flex;
    flex-direction: column;
    gap: 1px;
  }

  &__label {
    font-size: 0.7rem;
    color: $text-secondary;
    text-transform: uppercase;
    letter-spacing: 0.04em;
    font-weight: 500;
  }

  &__value {
    font-size: $font-size-sm;
    color: $text-primary;
    font-weight: 500;
  }
}

// ── Champ ─────────────────────────────────────────────────────────────────────
.field {
  display: flex;
  flex-direction: column;
  gap: $spacing-xxs;
}

.label {
  font-size: $font-size-sm;
  font-weight: $font-weight-medium;
  color: $text-secondary;
}

.input-wrapper {
  position: relative;
  display: flex;
  align-items: center;

  .input {
    width: 100%;
    padding-right: 2.75rem;
  }

  .eye-btn {
    position: absolute;
    right: $spacing-s;
    display: flex;
    align-items: center;
    justify-content: center;
    background: none;
    border: none;
    cursor: pointer;
    color: $text-secondary;
    padding: 0;

    svg {
      width: 1.1rem;
      height: 1.1rem;
    }

    &:hover {
      color: $text-primary;
    }
  }
}

.input {
  font-size: $font-size-md;
  padding: $spacing-s $spacing-m;
  border: $input-border;
  border-radius: $input-border-radius;
  box-shadow: $input-box-shadow;
  outline: none;
  width: 100%;
  font-family: inherit;
  background: $surface-white;

  &:focus {
    border-color: $input-focus-border-color;
    box-shadow: $input-focus-box-shadow;
  }
}

// ── Acceptation CGU ───────────────────────────────────────────────────────────
.terms {
  display: flex;
  align-items: flex-start;
  gap: $spacing-xs;
  font-size: $font-size-sm;
  color: $text-secondary;
  line-height: 1.5;
  cursor: pointer;

  &__checkbox {
    margin-top: 3px;
    width: 1rem;
    height: 1rem;
    flex-shrink: 0;
    cursor: pointer;
    accent-color: $brand-primary;
  }

  a {
    color: $text-primary;
    text-decoration: underline;
    text-decoration-color: $brand-accent;
    text-underline-offset: 2px;

    &:hover {
      color: $brand-accent;
    }
  }
}

.password-rules {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: $spacing-xxs;

  .rule {
    font-size: $font-size-sm;
    color: $state-error;
  }
}

// ── Bouton submit ─────────────────────────────────────────────────────────────
.btn-submit {
  font-size: $font-size-md;
  font-weight: $font-weight-semibold;
  font-family: inherit;
  padding: $spacing-s $spacing-l;
  background: $brand-primary;
  color: $text-inverted;
  border: none;
  border-radius: $border-radius-xxl;
  cursor: pointer;
  width: 100%;
  letter-spacing: 0.01em;

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

// ── Textes secondaires ────────────────────────────────────────────────────────
.submit-error {
  font-size: $font-size-sm;
  color: $state-error;
  margin: 0;
}

.hint {
  font-size: 0.75rem;
  color: $text-secondary;
  margin: 0;
  line-height: 1.5;
  text-align: center;
}

.security-note {
  font-size: 0.75rem;
  color: $text-secondary;
  text-align: center;
  margin: 0;
}
</style>
