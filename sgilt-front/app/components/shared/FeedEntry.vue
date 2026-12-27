<!--
  Carte d'un élément du fil d'une réservation (frise « Notes & suivi »), commune au client et au
  prestataire. Trois blocs distincts dans le template, chacun dans la coquille FeedEntryCard
  (pastille, titre, date, auteur) : une note (de l'organisateur, du prestataire, d'un changement de
  statut ou de la création d'une réservation sans demande), la demande initiale, un envoi de documents (ses fichiers, chacun avec son menu : télécharger,
  supprimer le sien). Note système « invitation impossible » : prestataire externe saisi à la
  création de l'événement mais ajouté sans son e-mail (titre = son nom, contenu = l'e-mail saisi).
-->
<template>
  <!-- ══ Note (de l'organisateur, du prestataire, ou d'un changement de statut) ══ -->
  <FeedEntryCard
    v-if="item.type === 'note' && !item.isMessageInitial"
    :kind="kind"
    :icon="icon"
    :pastille-style="pastilleStyle"
    :title="noteTitle"
    :created-at="item.createdAt"
    :author="item.author"
    :is-own="isOwn"
  >
    <p v-if="noteContent" class="content">{{ noteContent }}</p>
    <template #foot>
      <span class="visibility" :class="{ private: item.isPersonal }">
        <LockIcon v-if="item.isPersonal" class="icon" aria-hidden="true" />
        {{ item.isPersonal ? $t('feed.visibility.private') : $t('feed.visibility.public') }}
      </span>
    </template>
  </FeedEntryCard>

  <!-- ══ Demande initiale (toujours partagée : pas de badge de visibilité) ══ -->
  <FeedEntryCard
    v-else-if="item.type === 'note'"
    kind="initial"
    :icon="icon"
    :title="$t('feed.note-initial-label')"
    :created-at="item.createdAt"
    :author="item.author"
    :is-own="isOwn"
  >
    <strong class="subtitle">{{ item.title }}</strong>
    <p v-if="item.content" class="content">{{ item.content }}</p>
  </FeedEntryCard>

  <!-- ══ Envoi de documents : ses fichiers, chacun avec ses actions dans le menu ⋮ ══ -->
  <FeedEntryCard
    v-else
    kind="document"
    :icon="icon"
    :title="$t('feed.document.title', files.length)"
    :created-at="item.createdAt"
    :author="item.author"
    :is-own="isOwn"
  >
    <ul class="files">
      <li v-for="file in files" :key="file.id">
        <DocumentFile
          :file="file"
          :can-delete="isOwn"
          @download="(url, fileName) => $emit('download', url, fileName)"
          @delete="(id) => $emit('delete', id)"
        />
      </li>
    </ul>
  </FeedEntryCard>
</template>

<script setup lang="ts">
import {
  AddCircleIcon,
  AttachmentIcon,
  ArrowRightCircleIcon,
  CheckboxCircleIcon,
  CloseCircleIcon,
  ErrorWarningIcon,
  FileTextIcon,
  FileUploadIcon,
  LockIcon,
} from '@remixicons/vue/line'
import type { Component } from 'vue'
import DocumentFile from '~/components/shared/DocumentFile.vue'
import FeedEntryCard from '~/components/shared/FeedEntryCard.vue'
import { RESERVATION_STATUS_CONFIG } from '~/constants/reservation-status'
import type { FeedItem } from '~/data/reservation/domain/FeedItem'
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'

const props = defineProps<{
  item: FeedItem
  currentUserRole: 'client' | 'prestataire'
}>()

defineEmits<{
  download: [url: string, fileName: string]
  delete: [id: string]
}>()

const { t } = useI18n()

// ── Type de carte ─────────────────────────────────────────────────────────────
type EntryKind = 'initial' | 'status' | 'note-client' | 'note-prestataire' | 'document' | 'error'

// Invitation impossible d'un prestataire externe (voir plus bas) : un échec, en rouge.
const INVITATION_FAILED_KEY_PREFIX = 'feed.system.invitation-failed.'
const isInvitationFailedNote = computed(
  () => !!props.item.generatedKey?.startsWith(INVITATION_FAILED_KEY_PREFIX),
)

const kind = computed<EntryKind>(() => {
  if (props.item.type === 'document') return 'document'
  if (props.item.isMessageInitial) return 'initial'
  if (isInvitationFailedNote.value) return 'error'
  if (props.item.generatedKey) return 'status'
  return props.item.author.role === 'prestataire' ? 'note-prestataire' : 'note-client'
})

// Note système (changement de statut, création d'une réservation externe) et le statut qu'elle
// annonce (couleur, icône).
const STATUS_OF_SYSTEM_NOTE: Record<string, ReservationStatus> = {
  'feed.system.added.nouvelle': 'nouvelle',
  'feed.system.added.en_discussion': 'en_discussion',
  'feed.system.added.confirmee': 'confirmee',
  'feed.system.contacted': 'en_discussion',
  'feed.system.confirmed': 'confirmee',
  'feed.system.cancelled': 'annulee',
  'feed.system.refused': 'refusee',
}
const STATUS_ICONS: Partial<Record<ReservationStatus, Component>> = {
  nouvelle: AddCircleIcon,
  en_discussion: ArrowRightCircleIcon,
  confirmee: CheckboxCircleIcon,
  annulee: CloseCircleIcon,
  refusee: CloseCircleIcon,
}
const status = computed(() =>
  props.item.generatedKey ? STATUS_OF_SYSTEM_NOTE[props.item.generatedKey] : undefined,
)

const ICONS: Record<Exclude<EntryKind, 'status'>, Component> = {
  initial: FileUploadIcon,
  'note-client': FileTextIcon,
  'note-prestataire': FileTextIcon,
  document: AttachmentIcon,
  error: ErrorWarningIcon,
}
const icon = computed(() =>
  kind.value === 'status'
    ? ((status.value && STATUS_ICONS[status.value]) ?? CheckboxCircleIcon)
    : ICONS[kind.value],
)

// Seule la couleur d'un changement de statut vient d'ailleurs (celle du statut) ; les autres sont
// dans les styles, par type.
const pastilleStyle = computed(() =>
  kind.value === 'status' && status.value
    ? { background: RESERVATION_STATUS_CONFIG[status.value].color }
    : undefined,
)

// ── Contenu ───────────────────────────────────────────────────────────────────
// Création d'une réservation externe : note système dont le titre (côté back) porte le nom du
// prestataire tel qu'à l'ajout ; la carte a un titre fixe et une phrase en contenu.
const ADDED_KEY_PREFIX = 'feed.system.added.'
const isCreationNote = computed(() => !!props.item.generatedKey?.startsWith(ADDED_KEY_PREFIX))

// Note : le titre saisi par l'auteur, ou celui de la note système.
const noteTitle = computed(() => {
  if (isCreationNote.value) return t('feed.system.added.title')
  if (isInvitationFailedNote.value) return t('feed.system.invitation-failed.title')
  return props.item.generatedKey
    ? t(props.item.generatedKey, { name: props.item.author.name })
    : props.item.title
})

// Note : le texte saisi, ou, pour la création d'une réservation externe, la phrase de l'ajout
// (« X a ajouté Y à son événement : statut »).
// Invitation impossible : la phrase qui l'explique, avec le nom du prestataire (titre de la note)
// et l'e-mail saisi (contenu de la note).
const noteContent = computed(() => {
  if (isCreationNote.value && status.value) {
    return t(`feed.system.added.content.${status.value}`, {
      name: props.item.author.name,
      prestataire: props.item.title,
    })
  }
  if (isInvitationFailedNote.value && props.item.generatedKey) {
    return t(props.item.generatedKey, {
      prestataire: props.item.title,
      email: props.item.content ?? '',
    })
  }
  return props.item.content
})

// Envoi de documents : ses fichiers.
const files = computed(() => props.item.files ?? [])

const isOwn = computed(() => props.item.author.role === props.currentUserRole)


</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

// Contenu des cartes (dans la coquille FeedEntryCard).
.subtitle {
  font-size: $font-size-sm;
  font-weight: $font-weight-bold;
  color: $text-primary;
}

.content {
  margin: 0;
  font-size: $font-size-sm;
  line-height: 1.55;
  color: $text-secondary;
  white-space: pre-wrap;
}

// ── Envoi de documents : ses fichiers, les uns sous les autres ─────────────────
.files {
  display: flex;
  flex-direction: column;
  gap: $spacing-xs;
  margin: 0;
  padding: 0;
  list-style: none;
}

// ── Note : visibilité, dans le pied ────────────────────────────────────────────
.visibility {
  display: inline-flex;
  align-items: center;
  gap: $spacing-xxs;
  padding: 0.125rem $spacing-s;
  border-radius: 9999px;
  background: $brand-subtle;
  color: $text-secondary;
  font-size: $font-size-xs;

  &.private {
    background: rgba(217, 48, 37, 0.08);
    color: #d93025;
  }

  .icon {
    width: 0.85rem;
    height: 0.85rem;
  }
}
</style>
