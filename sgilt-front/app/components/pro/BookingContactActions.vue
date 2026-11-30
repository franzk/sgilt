<!--
  Barre de contact du client côté prestataire, sur mobile : fixée en bas d'écran, quatre boutons
  icône (appel, mail, WhatsApp, SMS). Utilisée par la fiche d'une réservation (ReservationBoard),
  sauf dans le Suivi d'une nouvelle demande où le contact est dans les actions rapides.
-->
<template>
  <div class="bca-bar">
    <a :href="`tel:${phone}`" class="btn call" aria-label="Appeler">
      <PhoneIcon class="icon" />
    </a>
    <a :href="mailtoHref" class="btn" aria-label="Envoyer un mail">
      <MailSendIcon class="icon" />
    </a>
    <a :href="whatsappHref" class="btn" target="_blank" rel="noopener" aria-label="WhatsApp">
      <WhatsappIcon class="icon" />
    </a>
    <a :href="smsHref" class="btn" aria-label="SMS">
      <ChatSmileIcon class="icon" />
    </a>
  </div>
</template>

<script setup lang="ts">
import type { ClientContactInfo } from '~/data/reservation/domain/ClientContactInfo'
import { ChatSmileIcon, MailSendIcon, PhoneIcon, WhatsappIcon } from '@remixicons/vue/line'
import { buildWhatsappHref } from '~/utils/phoneUtils'

const props = defineProps<{
  clientInfo: ClientContactInfo
  mailtoHref: string
}>()

const phone = computed(() => props.clientInfo.phone.replace(/\s/g, ''))

const whatsappHref = computed(() => buildWhatsappHref(props.clientInfo.phone))

const smsHref = computed(() => `sms:${phone.value}`)
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.bca-bar {
  @media (min-width: $breakpoint-desktop) {
    display: none;
  }

  position: fixed;
  left: 0;
  right: 0;
  bottom: env(safe-area-inset-bottom, 0px);
  z-index: $z-sticky-bar;
  height: 56px;

  display: flex;
  align-items: stretch;

  background: #fff;
  border-top: 1px solid $divider-color;

  .btn {
    flex: 1;
    display: flex;
    align-items: center;
    justify-content: center;
    border: none;
    background: none;
    color: $text-secondary;
    text-decoration: none;
    cursor: pointer;
    @include pressable;

    &.call {
      color: $brand-accent;
    }

    &:active {
      background: $surface-soft;
    }
  }

  .icon {
    width: 22px;
    height: 22px;
    flex-shrink: 0;
  }
}
</style>
