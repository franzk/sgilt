<!--
  Fiche d'une réservation, la même pour le client et le prestataire. Affiche l'en-tête, la barre
  d'onglets et l'onglet ouvert — Suivi (actions de statut, frise, lien vers les actions spéciales),
  Détails, Documents, Prestataire — ou, sur le segment /actions, la page des actions spéciales.
  Pas d'onglet Prestataire pour un prestataire externe (sans fiche publique, donc sans slug).
  Prestataire, desktop : sous l'en-tête, une sidebar à gauche — prochaine étape, client, et une
  carte Événement avec tout le contenu de l'onglet Détails (qui disparaît alors des onglets) ; la
  barre d'onglets et l'onglet ouvert à droite.
-->
<template>
  <!-- ── Actions spéciales : page à part (annulation après confirmation) ─────── -->
  <ReservationSpecialActions
    v-if="segment === SPECIAL_ACTIONS_SEGMENT"
    :status="reservation?.status ?? null"
    :cancelling="specialCancelling"
    @back="navigateTo(reservationPath)"
    @cancel="onSpecialCancel"
  />

  <div
    v-else
    class="reservation-board"
    :class="{
      'with-contact-bar': hasStickyContactBar,
      'with-status-bar': hasFixedStatusBar,
      'with-sidebar': hasSidebar,
    }"
  >
    <!-- ── En-tête : le prestataire côté client, l'événement côté prestataire ─── -->
    <ReservationMeta
      v-if="isClient"
      :reservation="reservation"
      :loading="metaPending"
      @back="$emit('back')"
    />
    <ProReservationCover
      v-else
      class="cover"
      :reservation="proReservation"
      @back="$emit('back')"
    />

    <!-- ── Prestataire, desktop : prochaine étape, client, événement ────────────── -->
    <aside v-if="hasSidebar && proReservation" class="sidebar">
      <ReservationNextStep :status="proReservation.status" :date="proReservation.event.date" />
      <ReservationClientCard :client-info="proReservation.clientInfo" :mailto-href="mailtoHref" />
      <ReservationEventDetails
        :event="proReservation.event"
        :client-info="proReservation.clientInfo"
        variant="sidebar"
        hide-empty
      />
    </aside>

    <ReservationTabs
      v-if="tab"
      class="tabs"
      :reservation-path="reservationPath"
      :active="tab"
      :tabs="visibleTabs"
    />

    <!-- ── Suivi ─────────────────────────────────────────────────────────────── -->
    <div v-if="tab === 'suivi'" class="suivi">
      <div class="main">
        <ReservationFeed
          :items="feed"
          :loading="feedPending"
          :current-user-role="role"
          :can-add-note="canEditFeed"
          :can-upload-document="canEditFeed"
          :uploading-document="uploading"
          :upload-failed-files="uploadFailedFiles"
          :adding-note="addingNote"
          :add-note-failed="addNoteFailed"
          :show-personal-toggle="true"
          @add-note="addNote"
          @upload-document="(files) => uploadDocuments(files, false)"
          @download-document="download"
          @delete-document="deleteDocument"
        >
          <!-- Desktop : à droite du titre. Mobile : fixés en bas d'écran (essai, voir plus bas). -->
          <template v-if="isDesktop" #header-actions>
            <ReservationStatusActions :actions="statusActions" @action="onStatusAction" />
          </template>
          <!-- Prestataire, mobile, avant confirmation : actions de statut dans le fil (et contact
               du client pour une nouvelle demande). -->
          <template v-if="hasQuickActions && proReservation" #after-actions>
            <ProQuickActions
              :actions="statusActions"
              :client-info="proReservation.clientInfo"
              :mailto-href="mailtoHref"
              :with-contacts="hasQuickContacts"
              @action="onStatusAction"
            />
          </template>
        </ReservationFeed>

        <ReservationSpecialActionsLink
          v-if="reservation?.status === 'confirmee'"
          :to="`${reservationPath}/${SPECIAL_ACTIONS_SEGMENT}`"
        />
      </div>
    </div>
    <!-- ── Détails : l'événement et les coordonnées partagées ─────────────────── -->
    <div v-else-if="tab === 'details'" class="tab-content">
      <ReservationEventDetails
        v-if="details"
        :event="details.event"
        :client-info="details.clientInfo"
        :edit-path="details.editPath"
        :hide-empty="isPro"
      />
    </div>

    <!-- ── Documents : tous les documents de la réservation ──────────────────── -->
    <div v-else-if="tab === 'documents'" class="tab-content">
      <ReservationDocuments
        :items="feed"
        :current-user-role="role"
        :loading="feedPending"
        :can-upload="canEditFeed"
        :uploading="uploading"
        :upload-failed-files="uploadFailedFiles"
        @upload="(files) => uploadDocuments(files, false)"
        @download="download"
        @delete="deleteDocument"
      />
    </div>

    <!-- ── Prestataire : sa fiche publique, en lecture seule ─────────────────── -->
    <div v-else-if="tab === 'prestataire'" class="tab-content">
      <ReservationPrestataire v-if="prestataireSlug" :slug="prestataireSlug" />
    </div>

    <!-- ── Mobile, onglet Suivi : actions de statut fixées en bas (essai) ──────────
         Client : au-dessus de la barre de navigation de l'événement. Prestataire : au-dessus de la
         barre de contact compacte (avant confirmation : dans les actions rapides du fil). -->
    <div
      v-if="hasFixedStatusBar"
      class="status-bar"
      :class="{ 'above-contact': isPro }"
    >
      <ReservationStatusActions :actions="statusActions" @action="onStatusAction" />
    </div>

    <!-- ── Prestataire, mobile : contact du client fixé en bas, sur tous les onglets (sauf le
         Suivi d'une nouvelle demande : dans les actions rapides) ── -->
    <BookingContactActions
      v-if="hasStickyContactBar && proReservation"
      :client-info="proReservation.clientInfo"
      :mailto-href="mailtoHref"
    />
  </div>

  <!-- ── Contact déclaré : « le prestataire m'a contacté·e » (« a été contacté » s'il est externe) / « j'ai contacté le client » ── -->
  <SgiltConfirmDialog
    v-model:open="contactedOpen"
    :title="t(`${statusStepPrefix}.mark-contacted-dialog.title`)"
    :message="t(`${statusStepPrefix}.mark-contacted-dialog.body`)"
    :confirm-label="t(`${statusStepPrefix}.mark-contacted-dialog.confirm`)"
    :cancel-label="t(`${statusStepPrefix}.mark-contacted-dialog.cancel`)"
    :confirm-loading="roleData?.declaringContacted.value"
    max-width="400px"
    @confirm="onDeclareContacted"
  />

  <!-- ── Confirmation déclarée, par le client (textes neutres s'il est externe) ou par le prestataire ── -->
  <SgiltConfirmDialog
    v-model:open="confirmDialogOpen"
    :title="t(`${statusStepPrefix}.confirm-dialog.title`)"
    :message="t(`${statusStepPrefix}.confirm-dialog.body`)"
    :confirm-label="t(`${statusStepPrefix}.confirm-dialog.confirm`)"
    :cancel-label="t(`${statusStepPrefix}.confirm-dialog.cancel`)"
    :confirm-loading="roleData?.confirming.value"
    max-width="400px"
    @confirm="onConfirm"
  />

  <!-- ── Étape déjà franchie par l'autre partie, ou échec technique ──────────────── -->
  <SgiltDialog
    v-model:open="statusStepErrorOpen"
    :title="statusStepFailure ? t(`reservation.status-step-error.${statusStepFailure}.title`) : ''"
    max-width="400px"
  >
    <div class="status-step-error">
      <p v-if="statusStepFailure" class="message">
        {{ t(`reservation.status-step-error.${statusStepFailure}.message`) }}
      </p>
      <SgiltButton @click="statusStepFailure = null">{{ t('reservation.status-step-error.close') }}</SgiltButton>
    </div>
  </SgiltDialog>

  <!-- ── Sortie avant confirmation : annulation (client) ou refus (prestataire) ─ -->
  <SgiltConfirmDialog
    v-model:open="exitDialogOpen"
    :title="isClient ? t('reservation.cancel-dialog.title') : t('pro.reservation-detail.refusal-modal.title')"
    :message="isClient ? t('reservation.cancel-dialog.body') : t('pro.reservation-detail.refusal-modal.lead')"
    :confirm-label="
      isClient ? t('reservation.cancel-dialog.confirm') : t('pro.reservation-detail.refusal-modal.submit')
    "
    :cancel-label="
      isClient ? t('reservation.cancel-dialog.keep') : t('pro.reservation-detail.refusal-modal.cancel')
    "
    :confirm-loading="exiting"
    destructive
    max-width="400px"
    @confirm="onExit"
  >
    <textarea
      v-model="exitReason"
      class="confirm-reason"
      :placeholder="
        isClient
          ? t('reservation.cancel-dialog.reason-placeholder')
          : t('pro.reservation-detail.refusal-modal.placeholder')
      "
      rows="3"
    />
    <label v-if="isClient" class="confirm-personal-toggle">
      <input v-model="exitIsPersonal" type="checkbox" />
      <span>{{ $t('feed.add-note-dialog.private-toggle') }}</span>
    </label>
  </SgiltConfirmDialog>
</template>

<script setup lang="ts">
import { CloseCircleIcon, ShakeHandsIcon, UserVoiceIcon } from '@remixicons/vue/line'
import ReservationMeta from '~/components/app/ReservationMeta.vue'
import SgiltButton from '~/components/basics/buttons/SgiltButton.vue'
import SgiltConfirmDialog from '~/components/basics/dialogs/SgiltConfirmDialog.vue'
import SgiltDialog from '~/components/basics/dialogs/SgiltDialog.vue'
import BookingContactActions from '~/components/pro/BookingContactActions.vue'
import ProQuickActions from '~/components/pro/ProQuickActions.vue'
import ProReservationCover from '~/components/pro/ProReservationCover.vue'
import ReservationClientCard from '~/components/pro/ReservationClientCard.vue'
import ReservationNextStep from '~/components/pro/ReservationNextStep.vue'
import ReservationDocuments from '~/components/shared/ReservationDocuments.vue'
import ReservationEventDetails from '~/components/shared/ReservationEventDetails.vue'
import ReservationPrestataire from '~/components/shared/ReservationPrestataire.vue'
import ReservationFeed from '~/components/shared/ReservationFeed.vue'
import ReservationSpecialActions from '~/components/shared/ReservationSpecialActions.vue'
import ReservationSpecialActionsLink from '~/components/shared/ReservationSpecialActionsLink.vue'
import ReservationStatusActions, {
  type StatusAction,
} from '~/components/shared/ReservationStatusActions.vue'
import ReservationTabs from '~/components/shared/ReservationTabs.vue'
import { useCurrentUser } from '~/composables/useCurrentUser'
import {
  RESERVATION_TABS,
  SPECIAL_ACTIONS_SEGMENT,
  reservationTabOf,
} from '~/constants/reservation-tabs'
import type { FeedItem } from '~/data/reservation/domain/FeedItem'
import type { ReservationMeta as ReservationMetaData } from '~/data/reservation/domain/ReservationMeta'
import { useEventContext } from '~/data/evenement/useEventContext'
import { useProReservationDetail } from '~/data/reservation/useProReservationDetail'
import { useReservation } from '~/data/reservation/useReservation'
import { useReservationFeed } from '~/data/reservation/useReservationFeed'
import { toStatusStepFailure } from '~/data/reservation/service/reservationService'
import { buildReservationMailto } from '~/utils/reservationMailto'

const props = defineProps<{
  role: 'client' | 'prestataire'
  reservationId: string
  // Chemin de la réservation (onglet Suivi), base des onglets et des actions spéciales.
  reservationPath: string
  // Segment d'URL après la réservation : un onglet, 'actions', ou rien (Suivi).
  segment?: string
  // Titre de l'événement, pour le titre de l'onglet du navigateur (client).
  eventTitle?: string
}>()

defineEmits<{
  back: []
}>()

const { t } = useI18n()
const { isMobile, isDesktop } = useDevice()

const isClient = props.role === 'client'
const isPro = props.role === 'prestataire'

// ── Données : appels au back propres à chaque rôle ──────────────────────────────
const clientData = isClient ? useReservation(props.reservationId) : null
const proData = isPro ? useProReservationDetail(props.reservationId) : null

const reservation = computed<ReservationMetaData | null>(
  () => clientData?.reservation.value ?? proData?.reservation.value ?? null,
)
const proReservation = computed(() => proData?.reservation.value ?? null)

// L'événement et les coordonnées du client : dans la réservation côté prestataire ; côté client,
// dans l'événement en cours (la fiche est toujours ouverte sous /app/events/:eventId).
const eventContext = isClient ? useEventContext() : null
const details = computed(() => {
  if (eventContext) {
    const event = eventContext.event.value
    const clientInfo = eventContext.clientInfo.value
    if (!event || !clientInfo) return null
    return { event, clientInfo, editPath: `/app/events/${eventContext.eventId}/parametres?from=reservation` }
  }
  if (!proReservation.value) return null
  return {
    event: proReservation.value.event,
    clientInfo: proReservation.value.clientInfo,
    editPath: undefined,
  }
})
const metaPending = computed(() => clientData?.pending.value ?? proData?.loading.value ?? false)
const status = computed(() => reservation.value?.status ?? '')

// Titre de l'onglet : côté client, le prestataire et l'événement (titre passé par la page) ; côté
// prestataire, le client et l'événement, tous deux dans la réservation (comme le bandeau).
useHead(
  computed(() => {
    if (proReservation.value) {
      const { clientInfo, event } = proReservation.value
      return { title: `${clientInfo.firstName} ${clientInfo.lastName} / ${event.title}` }
    }
    return {
      title:
        reservation.value && props.eventTitle
          ? `${reservation.value.prestataireName} / ${props.eventTitle}`
          : '',
    }
  }),
)

const {
  feed,
  pending: feedPending,
  load: reloadFeed,
  uploading,
  uploadFailedFiles,
  addingNote,
  addNoteFailed,
  addNote,
  uploadDocuments,
  download,
  deleteDocument,
} = useReservationFeed(props.reservationId)

// Le client écrit toujours dans le fil ; le prestataire plus une fois la réservation terminée.
const canEditFeed = computed(
  () => isClient || !['refusee', 'annulee', 'realisee'].includes(status.value),
)

// ── Onglet ────────────────────────────────────────────────────────────────────
const tab = computed(() => reservationTabOf(props.segment))

// Slug du prestataire, pour sa fiche publique (onglet Prestataire, côté client seulement).
const currentUser = useCurrentUser()
const prestataireSlug = computed(() => reservation.value?.prestataireSlug)

// ── Contact du client (prestataire) ───────────────────────────────────────────
// Prestataire, desktop : sidebar (contact + détails) ; l'onglet Détails n'est plus proposé.
const hasSidebar = computed(() => isPro && isDesktop.value)
// Prestataire externe : pas de fiche publique (pas de slug), une fois la réservation chargée.
const withoutPublicPage = computed(() => isClient && !!reservation.value && !prestataireSlug.value)
// Onglets proposés : le prestataire n'a pas Prestataire (sa propre fiche), ni Détails en desktop ;
// le client n'a pas Prestataire pour un prestataire externe.
const visibleTabs = computed(() =>
  RESERVATION_TABS.filter(
    (t) =>
      !((isPro || withoutPublicPage.value) && t === 'prestataire') &&
      !(hasSidebar.value && t === 'details'),
  ),
)
// Segment inconnu (URL tapée à la main) ou onglet non proposé (/prestataire côté prestataire ou
// pour un prestataire externe, /details en desktop) : retour au Suivi. /actions n'est pas un onglet mais reste servi.
watch(
  [() => props.segment, tab, visibleTabs],
  () => {
    if (props.segment === SPECIAL_ACTIONS_SEGMENT) return
    if (!tab.value || !visibleTabs.value.includes(tab.value)) {
      navigateTo(props.reservationPath, { replace: true })
    }
  },
  { immediate: true },
)
const mailtoHref = computed(() =>
  proReservation.value ? buildReservationMailto(proReservation.value) : '#',
)

// ── Note système optimiste ────────────────────────────────────────────────────
// Le contenu d'une note système (contacté/confirmé/annulé) est entièrement déductible côté front :
// pas besoin d'aller-retour serveur pour l'afficher immédiatement.

function pushSystemNote(generatedKey: string, content?: string, isPersonal = false) {
  const item: FeedItem = {
    type: 'note',
    id: crypto.randomUUID(),
    title: '',
    author: {
      id: '',
      name: `${currentUser.firstName} ${currentUser.lastName}`.trim(),
      photo: currentUser.photo ?? undefined,
      role: props.role,
    },
    createdAt: new Date(),
    content: content ?? null,
    isPersonal,
    generatedKey,
  }
  feed.value.unshift(item)
}

// ── Actions de statut (au-dessus de la frise) ──────────────────────────────────
// Client comme prestataire : l'étape suivante (contacté, puis confirmé — le premier qui la déclare
// fait avancer le statut), puis la sortie avant confirmation (annuler / refuser). Après
// confirmation, la sortie passe par les actions spéciales.
const contactedOpen = ref(false)
const confirmDialogOpen = ref(false)
const exitDialogOpen = ref(false)

// Textes des boutons et fenêtres de l'étape suivante, propres à chaque rôle.
const dialogPrefix = isClient ? 'reservation' : 'pro.reservation-detail'
// Étapes avec un prestataire externe (prise de contact, confirmation) : c'est l'organisateur qui
// les déclare seul (il a contacté le prestataire, il a conclu la réservation) — textes neutres à part.
const statusStepPrefix = computed(() =>
  withoutPublicPage.value ? 'reservation.external' : dialogPrefix,
)

const statusActions = computed<StatusAction[]>(() => {
  const beforeConfirmation = ['nouvelle', 'en_discussion'].includes(status.value)
  return [
    ...(status.value === 'nouvelle'
      ? [
          {
            key: 'contacted',
            label: t(`${statusStepPrefix.value}.mark-contacted-btn`),
            icon: UserVoiceIcon,
            kind: 'main' as const,
          },
        ]
      : []),
    ...(status.value === 'en_discussion'
      ? [
          {
            key: 'confirm',
            label: t(`${statusStepPrefix.value}.confirm-btn`),
            icon: ShakeHandsIcon,
            kind: 'main' as const,
          },
        ]
      : []),
    ...(beforeConfirmation
      ? [
          {
            key: 'exit',
            label: isClient ? t('reservation.cancel-btn') : t('pro.reservation-detail.refuse-btn'),
            icon: CloseCircleIcon,
            kind: 'exit' as const,
          },
        ]
      : []),
  ]
})

// Prestataire, mobile, onglet Suivi, avant confirmation (nouvelle, en discussion) : actions de statut
// dans le bloc « Actions rapides » du fil, plutôt que dans des barres fixées en bas (trop hautes
// sur les petits écrans). Nouvelle demande : le contact du client y est aussi ; en discussion, il
// reste dans la barre compacte en bas.
const hasQuickActions = computed(
  () =>
    isPro &&
    isMobile.value &&
    tab.value === 'suivi' &&
    ['nouvelle', 'en_discussion'].includes(status.value),
)
const hasQuickContacts = computed(() => hasQuickActions.value && status.value === 'nouvelle')
// Prestataire, mobile : barre de contact compacte, sauf quand le contact est dans les actions rapides.
const hasStickyContactBar = computed(() => isPro && isMobile.value && !hasQuickContacts.value)

// Essai : sur mobile, les actions de statut sont fixées en bas de l'onglet Suivi (sauf quand elles
// sont dans les actions rapides).
const hasFixedStatusBar = computed(
  () =>
    isMobile.value &&
    tab.value === 'suivi' &&
    statusActions.value.length > 0 &&
    !hasQuickActions.value,
)

function onStatusAction(key: string) {
  if (key === 'contacted') contactedOpen.value = true
  else if (key === 'confirm') confirmDialogOpen.value = true
  else if (key === 'exit') {
    exitReason.value = ''
    exitIsPersonal.value = false
    exitDialogOpen.value = true
  }
}

// Échec d'une étape (contacté, confirmé) : motif affiché dans une fenêtre, null sinon.
const statusStepFailure = ref<'ALREADY_ADVANCED' | 'TECHNICAL' | null>(null)
const statusStepErrorOpen = computed<boolean>({
  get: () => statusStepFailure.value !== null,
  set: (open) => {
    if (!open) statusStepFailure.value = null
  },
})

// Les données du rôle courant (l'une des deux est toujours présente).
const roleData = clientData ?? proData

async function onDeclareContacted() {
  if (roleData) await runStatusStep(roleData.declareContacted, 'feed.system.contacted')
  contactedOpen.value = false
}

async function onConfirm() {
  if (roleData) await runStatusStep(roleData.confirm, 'feed.system.confirmed')
  confirmDialogOpen.value = false
}

// Déclare une étape. Le client affiche tout de suite sa note système ; le prestataire recharge le fil,
// la note étant signée au nom de sa structure (comme pour le refus). Si l'autre partie a déjà fait
// avancer le statut (le premier qui déclare gagne), la fiche et le fil sont rechargés et l'erreur
// est expliquée.
async function runStatusStep(declare: () => Promise<void>, generatedKey: string) {
  try {
    await declare()
    if (clientData) pushSystemNote(generatedKey)
    else await reloadFeed()
  } catch (e) {
    statusStepFailure.value = toStatusStepFailure(e)
    if (statusStepFailure.value === 'ALREADY_ADVANCED') {
      await Promise.all([roleData?.load(), reloadFeed()])
    }
  }
}

// ── Sortie avant confirmation : annulation (client) ou refus (prestataire) ────────
const exitReason = ref('')
const exitIsPersonal = ref(false)
const exiting = ref(false)

async function onExit() {
  if (exiting.value) return
  exiting.value = true
  const reason = exitReason.value.trim() || undefined
  try {
    if (clientData) {
      await clientData.cancel(reason, exitIsPersonal.value)
      pushSystemNote('feed.system.cancelled', reason, exitIsPersonal.value)
    } else if (proData) {
      await proData.refuse(reason ?? '')
      await reloadFeed()
    }
    exitDialogOpen.value = false
  } finally {
    exiting.value = false
  }
}

// ── Après confirmation, depuis les actions spéciales ───────────────────────────
// Client : retour sur Suivi ; prestataire : retour à ses réservations.
const specialCancelling = ref(false)

async function onSpecialCancel(reason: string | undefined, isPersonal: boolean) {
  specialCancelling.value = true
  try {
    if (clientData) {
      await clientData.cancel(reason, isPersonal)
      pushSystemNote('feed.system.cancelled', reason, isPersonal)
      navigateTo(props.reservationPath)
    } else if (proData) {
      await proData.cancelByPro(reason, isPersonal)
      navigateTo('/pro/reservations')
    }
  } finally {
    specialCancelling.value = false
  }
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

$desktop: $breakpoint-desktop;

// Fenêtre « étape déjà franchie / échec technique » (hors du bloc de la fiche).
.status-step-error {
  display: flex;
  flex-direction: column;
  gap: $spacing-l;
  padding: $spacing-m $spacing-m $spacing-l;

  .message {
    margin: 0;
    font-size: 0.95rem;
    color: $text-primary;
  }
}
// Hauteur de la barre de contact fixée en bas (prestataire, mobile) : le contenu ne passe pas dessous.
$contact-bar-h: 12.5rem;

.reservation-board {
  min-height: 100%;
  background-color: $brand-background-alt;

  &.with-contact-bar {
    padding-bottom: $contact-bar-h;
  }

  // ── Prestataire, desktop : en-tête pleine largeur, sidebar à gauche, onglets à droite ──
  &.with-sidebar {
    display: grid;
    grid-template-columns: 22rem minmax(0, 1fr);
    grid-template-rows: auto auto 1fr;

    .cover {
      grid-column: 1 / -1;
    }

    .sidebar {
      grid-column: 1;
      grid-row: 2 / span 2;
      // Suit le défilement de la page : pas de défilement propre à la sidebar.
      display: flex;
      flex-direction: column;
      gap: $spacing-m;
      padding: $spacing-l;
      border-right: 1px solid $divider-color;
    }

    .tabs,
    .suivi,
    .tab-content {
      grid-column: 2;
    }

    // Écarté de la sidebar même quand la colonne est étroite.
    .suivi,
    .tab-content {
      padding-right: $spacing-l;
      padding-left: $spacing-l;
    }
  }

  // ── Suivi ──────────────────────────────────────────────────────────────────────
  .suivi {
    padding: $spacing-m $spacing-m calc($bottom-nav-h + env(safe-area-inset-bottom, 0px) + $spacing-m);

    @media (min-width: $desktop) {
      width: 100%;
      max-width: 47.5rem;
      margin: 0 auto;
      padding: $spacing-l 0;
    }

    .main {
      display: flex;
      flex-direction: column;
      gap: $spacing-m;
      min-width: 0;
    }
  }

  // ── Onglets sans colonnes (Détails…) ───────────────────────────────────────────
  .tab-content {
    padding: $spacing-m $spacing-m calc($bottom-nav-h + env(safe-area-inset-bottom, 0px) + $spacing-m);

    @media (min-width: $desktop) {
      width: 100%;
      max-width: 47.5rem;
      margin: 0 auto;
      padding: $spacing-l 0;
    }
  }

  // ── Mobile : actions de statut fixées en bas (essai) ───────────────────────────
  // Client : au-dessus de la barre de navigation de l'événement ; prestataire : au-dessus de la
  // barre de contact compacte (56px).
  &.with-status-bar .suivi {
    // Jusqu'à deux boutons empilés (pleine largeur) dans la barre.
    padding-bottom: calc(#{$bottom-nav-h} + env(safe-area-inset-bottom, 0px) + 7rem);
  }

  .status-bar {
    position: fixed;
    right: 0;
    bottom: calc(#{$bottom-nav-h} + env(safe-area-inset-bottom, 0px));
    left: 0;
    z-index: 100;
    padding: $spacing-s $spacing-m;
    border-top: 1px solid rgba(0, 0, 0, 0.06);
    background: rgba(245, 245, 243, 0.85);
    backdrop-filter: blur(12px);
    -webkit-backdrop-filter: blur(12px);

    &.above-contact {
      bottom: calc(3.5rem + env(safe-area-inset-bottom, 0px));
    }
  }
}
</style>
