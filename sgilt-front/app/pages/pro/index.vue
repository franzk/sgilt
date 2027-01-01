<!--
  Accueil de l'espace prestataire (/pro) : salutation et tuiles de compteurs, puis trois blocs
  condensés de réservations (3 chacun, la date la plus proche d'abord) avec un lien vers la liste
  complète — À contacter et À conclure vers l'onglet Réservations filtré, Vos prochaines
  prestations vers le Calendrier — et un bloc Activité récente (3 dernières notifications, lien
  vers la page des notifications). Pour un prestataire externe (GUEST), l'encart « Devenir
  prestataire Sgilt » en bas.
-->
<template>
  <div class="pro-home">
    <ProBoardGreeting
      :loading="loading"
      :error="error"
      :counts="counts"
      :background-image="heroImage"
    />

    <div class="blocks">
      <p v-if="error" class="error">{{ $t('pro.home.error') }}</p>

      <template v-else>
        <ProHomeBlock
          :title="$t('pro.home.blocks.a-contacter.title')"
          :count="loading ? undefined : aContacter.length"
          to="/pro/reservations"
          :link-label="$t('pro.home.see-all')"
          :empty="aContacter.length === 0"
          :empty-text="$t('pro.home.blocks.a-contacter.empty')"
          :loading="loading"
        >
          <ProReservationRow v-for="r in aContacter.slice(0, MAX_ITEMS)" :key="r.id" :reservation="r" />
        </ProHomeBlock>

        <ProHomeBlock
          :title="$t('pro.home.blocks.a-conclure.title')"
          :count="loading ? undefined : aConclure.length"
          to="/pro/reservations?filtre=a-conclure"
          :link-label="$t('pro.home.see-all')"
          :empty="aConclure.length === 0"
          :empty-text="$t('pro.home.blocks.a-conclure.empty')"
          :loading="loading"
        >
          <ProReservationRow v-for="r in aConclure.slice(0, MAX_ITEMS)" :key="r.id" :reservation="r" />
        </ProHomeBlock>

        <ProHomeBlock
          :title="$t('pro.home.blocks.prochaines.title')"
          to="/pro/calendrier"
          :link-label="$t('pro.home.calendar-link')"
          :empty="upcoming.length === 0"
          :empty-text="$t('pro.home.blocks.prochaines.empty')"
          :loading="loading"
        >
          <ProReservationRow v-for="r in upcoming.slice(0, MAX_ITEMS)" :key="r.id" :reservation="r" />
        </ProHomeBlock>
      </template>

      <ProHomeBlock
        :title="$t('pro.home.blocks.activite.title')"
        to="/account/notifications"
        :link-label="$t('pro.home.see-all')"
        :empty="activity.length === 0"
        :empty-text="
          notificationsError
            ? $t('pro.home.blocks.activite.error')
            : $t('pro.home.blocks.activite.empty')
        "
        :loading="notificationsLoading && activity.length === 0"
      >
        <NotificationItem
          v-for="n in activity"
          :key="n.id"
          :notification="n"
          @click="onNotificationClick"
        />
      </ProHomeBlock>

      <BecomeSgiltCard v-if="isGuest" />
    </div>
  </div>
</template>

<script setup lang="ts">
import ProBoardGreeting from '~/components/pro/ProBoardGreeting.vue'
import ProHomeBlock from '~/components/pro/ProHomeBlock.vue'
import BecomeSgiltCard from '~/components/pro/BecomeSgiltCard.vue'
import ProReservationRow from '~/components/pro/ProReservationRow.vue'
import NotificationItem from '~/components/notifications/NotificationItem.vue'
import { useNotifications } from '~/data/notification/useNotifications'
import { useProReservations } from '~/data/reservation/useProReservations'
import {
  fetchProReservationsToHandle,
  fetchProConfirmedReservations,
} from '~/data/reservation/service/reservationService'
import type { ProReservationSummary } from '~/data/reservation/domain/ProReservationSummary'
import { ficheCoverImageRef } from '~/data/prestataire/ficheUtils'
import { useMaFiche } from '~/data/prestataire/useMaFiche'

definePageMeta({ layout: 'pro' })

const MAX_ITEMS = 3

// ── Image de la fiche (filigrane du header) ─────────────────────────────────────
const currentUser = useCurrentUser()
const { fiche: prestataire, isGuest, loadMaFiche } = useMaFiche()
const { toUrl } = useImageUrl()

watch(
  () => currentUser.slug,
  (slug) => {
    if (slug) loadMaFiche()
  },
  { immediate: true },
)

const heroImage = computed<string | undefined>(() => {
  const ref = prestataire.value ? ficheCoverImageRef(prestataire.value) : undefined
  return ref ? toUrl(ref) : undefined
})

// ── Réservations ───────────────────────────────────────────────────────────────
const toHandle = useProReservations(fetchProReservationsToHandle)
const confirmed = useProReservations(fetchProConfirmedReservations)

const loading = computed<boolean>(() => toHandle.loading.value || confirmed.loading.value)
const error = computed<boolean>(() => !!toHandle.error.value || !!confirmed.error.value)

function byDate(list: ProReservationSummary[]): ProReservationSummary[] {
  return [...list].sort((a, b) => a.date.getTime() - b.date.getTime())
}

const aContacter = computed<ProReservationSummary[]>(() =>
  byDate(toHandle.reservations.value.filter((r) => r.statut === 'nouvelle')),
)

const aConclure = computed<ProReservationSummary[]>(() =>
  byDate(toHandle.reservations.value.filter((r) => r.statut === 'en_discussion')),
)

// Confirmées à venir (aujourd'hui inclus), la plus proche d'abord.
const upcoming = computed<ProReservationSummary[]>(() => {
  const startOfToday = new Date()
  startOfToday.setHours(0, 0, 0, 0)
  return byDate(confirmed.reservations.value.filter((r) => r.date >= startOfToday))
})

// Prestations confirmées du mois en cours (passées ou à venir).
const thisMonth = computed<number>(() => {
  const now = new Date()
  return confirmed.reservations.value.filter(
    (r) => r.date.getFullYear() === now.getFullYear() && r.date.getMonth() === now.getMonth(),
  ).length
})

// ── Activité récente (notifications, état partagé avec la cloche) ─────────────────
const {
  notifications,
  loading: notificationsLoading,
  error: notificationsError,
  markAsRead,
} = useNotifications()

const activity = computed(() => notifications.value.slice(0, MAX_ITEMS))

// Même comportement qu'un clic dans la popin de la cloche : marquer lue, puis suivre le lien.
function onNotificationClick(id: string): void {
  markAsRead(id)
  const n = notifications.value.find((n) => n.id === id)
  if (n?.href) navigateTo(n.href)
}

const counts = computed(() => ({
  aContacter: aContacter.value.length,
  aConclure: aConclure.value.length,
  ceMois: thisMonth.value,
}))
</script>

<style scoped lang="scss">
@use '@/assets/styles/base' as *;

.pro-home {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  background-color: $surface-white;

  .blocks {
    display: flex;
    flex-direction: column;
    gap: $spacing-xl;
    padding: $spacing-xl $spacing-m;

    .error {
      margin: 0;
      text-align: center;
      font-size: 0.875rem;
      color: $text-secondary;
    }
  }
}
</style>
