/**
 * Couche service — réservations côté client et côté prestataire : appels API et mapping vers le
 * domaine.
 */
import { FetchError } from 'ofetch'
import {
  getReservationMetaApi,
  cancelReservationApi,
  getActiveReservationsApi,
  markContactedApi,
  confirmReservationApi,
} from '../api/clientReservationApi'
import {
  getProReservationsApi,
  getProReservationsToHandleApi,
  getProConfirmedReservationsApi,
  getProReservationDetailApi,
  markProReservationContactedApi,
  confirmProReservationApi,
  refuseReservationApi,
  cancelReservationByProApi,
} from '../api/proReservationApi'
import {
  mapReservationMeta,
  mapProReservationSummary,
  mapProReservationDetail,
  mapActiveReservations,
} from '../mapper/reservationMapper'
import type { ProReservationSummary } from '../domain/ProReservationSummary'
import type { ProReservationDetail } from '../domain/ProReservationDetail'
import type { ReservationMeta } from '../domain/ReservationMeta'
import type { ActiveReservations } from '../domain/ActiveReservation'

export async function fetchReservationMeta(reservationId: string): Promise<ReservationMeta> {
  return mapReservationMeta(await getReservationMetaApi(reservationId))
}

export async function cancelReservation(
  reservationId: string,
  reason?: string,
  isPersonal?: boolean,
): Promise<void> {
  await cancelReservationApi(reservationId, reason, isPersonal)
}

export async function fetchProReservations(): Promise<ProReservationSummary[]> {
  return (await getProReservationsApi()).map(mapProReservationSummary)
}

/** Réservations à traiter : nouvelles demandes (à contacter) et en discussion (à conclure). */
export async function fetchProReservationsToHandle(): Promise<ProReservationSummary[]> {
  return (await getProReservationsToHandleApi()).map(mapProReservationSummary)
}

export async function fetchProConfirmedReservations(): Promise<ProReservationSummary[]> {
  return (await getProConfirmedReservationsApi()).map(mapProReservationSummary)
}

export async function fetchProReservationDetail(
  reservationId: string,
): Promise<ProReservationDetail> {
  return mapProReservationDetail(await getProReservationDetailApi(reservationId))
}

export async function markDemandeContacted(reservationId: string): Promise<void> {
  await markContactedApi(reservationId)
}

export async function confirmReservation(reservationId: string): Promise<void> {
  await confirmReservationApi(reservationId)
}

export async function markProReservationContacted(reservationId: string): Promise<void> {
  await markProReservationContactedApi(reservationId)
}

export async function confirmProReservation(reservationId: string): Promise<void> {
  await confirmProReservationApi(reservationId)
}

/**
 * Traduit l'échec d'une déclaration d'étape (contacté, confirmé) en motif d'erreur (suffixe de clé
 * i18n) : l'autre partie a déjà fait avancer le statut (409) ; tout le reste est technique.
 */
export function toStatusStepFailure(error: unknown): 'ALREADY_ADVANCED' | 'TECHNICAL' {
  return error instanceof FetchError && error.statusCode === 409 ? 'ALREADY_ADVANCED' : 'TECHNICAL'
}

export async function refuseReservation(reservationId: string, reason: string): Promise<void> {
  await refuseReservationApi(reservationId, reason)
}

export async function cancelReservationByPro(
  reservationId: string,
  reason?: string,
  isPersonal?: boolean,
): Promise<void> {
  await cancelReservationByProApi(reservationId, reason, isPersonal)
}

export async function fetchActiveReservations(): Promise<ActiveReservations> {
  return mapActiveReservations(await getActiveReservationsApi())
}
