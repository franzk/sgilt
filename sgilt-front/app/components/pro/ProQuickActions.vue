<!--
  Bloc « Actions rapides » de la fiche d'une réservation côté prestataire, sur mobile, avant
  confirmation : dans l'onglet Suivi, sous « + Note » / « + Document ». Repliable, ouvert par
  défaut. Il contient les actions de statut puis, avec `withContacts` (nouvelle demande), les
  boutons de contact du client (Appeler, Mail, et WhatsApp / SMS pour un portable) ; sinon le
  contact reste dans la barre compacte en bas. Il remplace les barres fixées en bas d'écran, trop
  hautes sur les petits écrans.
-->
<template>
  <section class="quick-actions">
    <button
      class="head"
      type="button"
      :aria-expanded="open"
      :aria-label="$t('pro.reservation-detail.quick-actions.toggle')"
      @click="open = !open"
    >
      <span class="title">{{ $t('pro.reservation-detail.quick-actions.title') }}</span>
      <ArrowUpSIcon v-if="open" class="chevron" aria-hidden="true" />
      <ArrowDownSIcon v-else class="chevron" aria-hidden="true" />
    </button>

    <div v-if="open" class="body">
      <ReservationStatusActions :actions="actions" @action="(key) => $emit('action', key)" />

      <div v-if="withContacts" class="contacts">
        <a :href="`tel:${phone}`" class="contact call">
          <PhoneIcon class="icon" aria-hidden="true" />
          <span class="label">{{ $t('pro.contact.call') }}</span>
        </a>
        <a :href="mailtoHref" class="contact">
          <MailIcon class="icon" aria-hidden="true" />
          <span class="label">{{ $t('pro.contact.mail') }}</span>
        </a>
        <template v-if="isMobilePhone">
          <a :href="whatsappHref" class="contact whatsapp" target="_blank" rel="noopener">
            <WhatsappIcon class="icon" aria-hidden="true" />
            <span class="label">{{ $t('pro.contact.whatsapp') }}</span>
          </a>
          <a :href="`sms:${phone}`" class="contact">
            <ChatSmileIcon class="icon" aria-hidden="true" />
            <span class="label">{{ $t('pro.contact.sms') }}</span>
          </a>
        </template>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import {
  ArrowDownSIcon,
  ArrowUpSIcon,
  ChatSmileIcon,
  MailIcon,
  PhoneIcon,
  WhatsappIcon,
} from '@remixicons/vue/line'
import ReservationStatusActions, {
  type StatusAction,
} from '~/components/shared/ReservationStatusActions.vue'
import type { ClientContactInfo } from '~/data/reservation/domain/ClientContactInfo'
import { buildWhatsappHref, isMobilePhoneNumber } from '~/utils/phoneUtils'

const props = defineProps<{
  actions: StatusAction[]
  clientInfo: ClientContactInfo
  mailtoHref: string
  withContacts: boolean
}>()

defineEmits<{
  action: [key: string]
}>()

const open = ref(true)

const phone = computed(() => props.clientInfo.phone.replace(/\s/g, ''))
const isMobilePhone = computed(() => isMobilePhoneNumber(props.clientInfo.phone))
const whatsappHref = computed(() => buildWhatsappHref(props.clientInfo.phone))
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.quick-actions {
  border: 1px solid $divider-color;
  border-radius: $radius-lg;
  background: $surface-white;

  .head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    width: 100%;
    padding: $spacing-s $spacing-m;
    border: none;
    background: none;
    font-family: inherit;
    cursor: pointer;

    .title {
      font-size: $font-size-md;
      font-weight: $font-weight-semibold;
      color: $text-secondary;
    }

    .chevron {
      flex-shrink: 0;
      width: 1.25rem;
      height: 1.25rem;
      color: $text-secondary;
    }
  }

  .body {
    display: flex;
    flex-direction: column;
    gap: $spacing-s;
    padding: 0 $spacing-m $spacing-m;

    .contacts {
      display: grid;
      grid-auto-columns: 1fr;
      grid-auto-flow: column;
      gap: $spacing-xs;

      .contact {
        display: flex;
        flex-direction: column;
        align-items: center;
        justify-content: center;
        gap: 0.25rem;
        padding: $spacing-s 0.25rem;
        border: 1px solid $divider-color;
        border-radius: $radius-md;
        background: $surface-white;
        color: $text-secondary;
        text-decoration: none;
        @include pressable;

        .icon {
          width: 1.25rem;
          height: 1.25rem;
        }

        .label {
          font-size: $font-size-xs;
          font-weight: $font-weight-semibold;
        }

        &.call {
          border-color: $brand-accent;
          background: $brand-accent;
          color: $brand-primary;
        }

        &.whatsapp {
          border-color: #25d366;
          color: #25d366;
        }
      }
    }
  }
}
</style>
