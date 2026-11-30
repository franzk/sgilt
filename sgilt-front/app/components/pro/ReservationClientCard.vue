<!--
  Carte « Client » de la fiche d'une réservation côté prestataire (desktop, dans la sidebar) :
  initiales, nom, rôle (organisateur), puis le mail (bouton : écrire au client) et le téléphone
  (pas d'appel sur desktop ; bouton WhatsApp pour un portable), chacun avec un bouton copier.
-->
<template>
  <section class="client-card">
    <div class="head">
      <UserIcon class="head-icon" aria-hidden="true" />
      <h3 class="title">{{ $t('pro.reservation-detail.client-card.title') }}</h3>
    </div>

    <div class="identity">
      <span class="avatar" aria-hidden="true">{{ initials }}</span>
      <div class="names">
        <span class="name">{{ fullName }}</span>
        <span class="role">{{ $t('pro.reservation-detail.client-card.role') }}</span>
      </div>
    </div>

    <ul class="contacts">
      <li v-if="clientInfo.email" class="contact">
        <MailIcon class="icon" aria-hidden="true" />
        <span class="value">{{ clientInfo.email }}</span>
        <a :href="mailtoHref" class="action" :aria-label="$t('pro.contact.write-mail')">
          <MailSendIcon class="action-icon" />
        </a>
        <button
          class="action"
          type="button"
          :aria-label="copyLabel('email')"
          @click="copy('email', clientInfo.email)"
        >
          <CheckIcon v-if="copied === 'email'" class="action-icon" />
          <FileCopyIcon v-else class="action-icon" />
        </button>
      </li>

      <li v-if="clientInfo.phone" class="contact">
        <PhoneIcon class="icon" aria-hidden="true" />
        <span class="value">{{ clientInfo.phone }}</span>
        <a
          v-if="whatsappHref"
          :href="whatsappHref"
          class="action whatsapp"
          target="_blank"
          rel="noopener"
          aria-label="WhatsApp"
        >
          <WhatsappIcon class="action-icon" />
        </a>
        <button
          class="action"
          type="button"
          :aria-label="copyLabel('phone')"
          @click="copy('phone', clientInfo.phone)"
        >
          <CheckIcon v-if="copied === 'phone'" class="action-icon" />
          <FileCopyIcon v-else class="action-icon" />
        </button>
      </li>
    </ul>
  </section>
</template>

<script setup lang="ts">
import {
  CheckIcon,
  FileCopyIcon,
  MailIcon,
  MailSendIcon,
  PhoneIcon,
  UserIcon,
  WhatsappIcon,
} from '@remixicons/vue/line'
import type { ClientContactInfo } from '~/data/reservation/domain/ClientContactInfo'
import { buildWhatsappHref, isMobilePhoneNumber } from '~/utils/phoneUtils'

type CopyKey = 'email' | 'phone'

const props = defineProps<{
  clientInfo: ClientContactInfo
  mailtoHref: string
}>()

const { t } = useI18n()

const fullName = computed(() =>
  [props.clientInfo.firstName, props.clientInfo.lastName].filter(Boolean).join(' '),
)
const initials = computed(() =>
  `${props.clientInfo.firstName.charAt(0)}${props.clientInfo.lastName.charAt(0)}`.toUpperCase(),
)

// WhatsApp : seulement pour un portable.
const whatsappHref = computed<string | null>(() =>
  isMobilePhoneNumber(props.clientInfo.phone) ? buildWhatsappHref(props.clientInfo.phone) : null,
)

// ── Copie d'une coordonnée ────────────────────────────────────────────────────
const copied = ref<CopyKey | null>(null)
let copiedTimer: ReturnType<typeof setTimeout> | null = null

function copyLabel(key: CopyKey): string {
  return copied.value === key
    ? t('pro.reservation-detail.client-card.copied')
    : t('pro.reservation-detail.client-card.copy')
}

async function copy(key: CopyKey, value: string): Promise<void> {
  try {
    await navigator.clipboard.writeText(value)
  } catch {
    return // copie refusée (contexte non sécurisé, permission) : pas de coche
  }
  copied.value = key
  if (copiedTimer) clearTimeout(copiedTimer)
  copiedTimer = setTimeout(() => (copied.value = null), 2000)
}

onUnmounted(() => {
  if (copiedTimer) clearTimeout(copiedTimer)
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.client-card {
  display: flex;
  flex-direction: column;
  gap: $spacing-m;
  padding: $spacing-m;
  border: 1px solid $divider-color;
  border-radius: $radius-lg;
  background: $surface-white;

  .head {
    display: flex;
    align-items: center;
    gap: $spacing-s;

    .head-icon {
      flex-shrink: 0;
      width: 1.25rem;
      height: 1.25rem;
      color: $text-secondary;
    }

    .title {
      margin: 0;
      font-size: $font-size-md;
      font-weight: $font-weight-bold;
      color: $text-primary;
    }
  }

  .identity {
    display: flex;
    align-items: center;
    gap: $spacing-s;

    .avatar {
      display: flex;
      flex-shrink: 0;
      align-items: center;
      justify-content: center;
      width: 2.75rem;
      height: 2.75rem;
      border-radius: 50%;
      background: rgba($brand-accent, 0.18);
      color: $brand-primary;
      font-size: $font-size-sm;
      font-weight: $font-weight-bold;
    }

    .names {
      display: flex;
      flex-direction: column;
      min-width: 0;

      .name {
        overflow: hidden;
        font-size: $font-size-md;
        font-weight: $font-weight-bold;
        color: $text-primary;
        text-overflow: ellipsis;
        white-space: nowrap;
      }

      .role {
        font-size: $font-size-xs;
        color: $text-secondary;
      }
    }
  }

  .contacts {
    display: flex;
    flex-direction: column;
    gap: $spacing-xs;
    margin: 0;
    padding: $spacing-s 0 0;
    border-top: 1px solid $divider-color;
    list-style: none;

    .contact {
      display: flex;
      align-items: center;
      gap: $spacing-s;

      .icon {
        flex-shrink: 0;
        width: 1.125rem;
        height: 1.125rem;
        color: $text-secondary;
      }

      .value {
        flex: 1;
        min-width: 0;
        overflow: hidden;
        font-size: $font-size-sm;
        color: $text-primary;
        text-overflow: ellipsis;
        white-space: nowrap;
      }

      .action {
        display: flex;
        flex-shrink: 0;
        align-items: center;
        justify-content: center;
        width: 2rem;
        height: 2rem;
        padding: 0;
        border: none;
        border-radius: 50%;
        background: none;
        color: $text-secondary;
        cursor: pointer;

        &:hover {
          background: $surface-soft;
        }

        &.whatsapp {
          color: #25d366;
        }

        .action-icon {
          width: 1rem;
          height: 1rem;
        }
      }
    }
  }
}
</style>
