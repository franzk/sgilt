/**
 * Composable — fiche d'une réservation côté prestataire : chargement du détail et actions de statut
 * (déclarer le client contacté, confirmer, refuser, annuler après confirmation).
 */
import {
  fetchProReservationDetail,
  markProReservationContacted,
  confirmProReservation,
  refuseReservation,
  cancelReservationByPro,
} from './service/reservationService'
import type { ProReservationDetail } from './domain/ProReservationDetail'

export function useProReservationDetail(reservationId: string) {
  const { isAuthenticated } = useKeycloak()
  const reservation = ref<ProReservationDetail | null>(null)
  const loading = ref(true)
  const error = ref<unknown>(null)

  async function load() {
    loading.value = true
    try {
      reservation.value = await fetchProReservationDetail(reservationId)
    } catch (e) {
      error.value = e
    } finally {
      loading.value = false
    }
  }

  watch(
    isAuthenticated,
    (authenticated) => {
      if (authenticated) load()
    },
    { immediate: true },
  )

  const declaringContacted = ref(false)

  async function declareContacted() {
    declaringContacted.value = true
    try {
      await markProReservationContacted(reservationId)
      if (reservation.value) reservation.value.status = 'en_discussion'
    } finally {
      declaringContacted.value = false
    }
  }

  const confirming = ref(false)

  async function confirm() {
    confirming.value = true
    try {
      await confirmProReservation(reservationId)
      if (reservation.value) reservation.value.status = 'confirmee'
    } finally {
      confirming.value = false
    }
  }

  async function refuse(reason: string) {
    await refuseReservation(reservationId, reason)
    if (reservation.value) reservation.value.status = 'refusee'
  }

  async function cancelByPro(reason?: string, isPersonal?: boolean) {
    await cancelReservationByPro(reservationId, reason, isPersonal)
    if (reservation.value) reservation.value.status = 'annulee'
  }

  return {
    reservation,
    loading,
    error,
    load,
    declaringContacted,
    declareContacted,
    confirming,
    confirm,
    refuse,
    cancelByPro,
  }
}
