/**
 * Couche service — orchestration des appels API evenement
 */
import {
  getEvenementsApi,
  getEventApi,
  getEventJournalApi,
  patchEventApi,
  putEventHorairesApi,
  uploadEventCoverApi,
  selectEventCoverApi,
  addReservationApi,
  addExternalReservationApi,
} from '../api/evenementApi'
import {
  mapEvenementSummary,
  mapEventMeta,
  mapEventRubrique,
  mapJournalEntry,
} from '../mapper/evenementMapper'
import type { EventSummary } from '../domain/EventSummary'
import type { EventMeta } from '../domain/EventMeta'
import type { EventRubrique } from '../domain/EventRubrique'
import type { EventMetaPatch } from '../domain/EventMetaPatch'
import type { JournalEntry } from '../domain/JournalEntry'
import type { ExternalPrestataireDraft } from '../domain/ExternalPrestataireDraft'
import type { ClientContactInfo } from '~/data/reservation/domain/ClientContactInfo'
import { FetchError } from 'ofetch'

export async function getEvenements(): Promise<EventSummary[]> {
  const dtos = await getEvenementsApi()
  return dtos.map(mapEvenementSummary)
}

export async function fetchEvent(id: string): Promise<{
  event: EventMeta
  clientInfo: ClientContactInfo
  rubriques: EventRubrique[]
}> {
  const dto = await getEventApi(id)
  return { ...mapEventMeta(dto.meta), rubriques: dto.rubriques.map(mapEventRubrique) }
}

export async function fetchEventJournal(
  id: string,
  page: number,
): Promise<{ entries: JournalEntry[]; last: boolean }> {
  const dto = await getEventJournalApi(id, page)
  return { entries: dto.content.map(mapJournalEntry), last: dto.last }
}

export async function patchEvent(eventId: string, patch: EventMetaPatch): Promise<EventMeta> {
  const dto = await patchEventApi(eventId, patch)
  return mapEventMeta(dto).event
}

// Remplace les deux horaires ('HH:mm') à la fois ; une heure vide est effacée.
export async function putEventHoraires(
  eventId: string,
  startTime: string,
  endTime: string,
): Promise<EventMeta> {
  const dto = await putEventHorairesApi(eventId, {
    startTime: startTime || null,
    endTime: endTime || null,
  })
  return mapEventMeta(dto).event
}

export async function uploadEventCover(eventId: string, file: File): Promise<string> {
  const dto = await uploadEventCoverApi(eventId, file)
  return dto.imagePath
}

export async function selectEventCover(eventId: string, imagePath: string): Promise<string> {
  const dto = await selectEventCoverApi(eventId, imagePath)
  return dto.imagePath
}

export async function addReservation(
  eventId: string,
  prestataireId: string,
  message: string | null,
): Promise<void> {
  await addReservationApi(eventId, prestataireId, message)
}

/**
 * Ajoute à l'événement un prestataire trouvé hors Sgilt ; retourne l'id de la réservation créée.
 */
export async function addExternalReservation(
  eventId: string,
  draft: ExternalPrestataireDraft,
): Promise<string> {
  const { reservationId } = await addExternalReservationApi(eventId, {
    rubriqueKey: draft.rubriqueKey,
    prestataireName: draft.name,
    prestataireEmail: draft.email,
    status: draft.status,
  })
  return reservationId
}

/**
 * Traduit l'échec de l'ajout d'un prestataire trouvé hors Sgilt : un email qui ne peut pas le
 * désigner (compte Sgilt qui n'est pas un prestataire) est refusé (409) ; tout le reste est technique.
 */
export function toExternalReservationFailure(error: unknown): 'EMAIL_UNAVAILABLE' | 'TECHNICAL' {
  return error instanceof FetchError && error.statusCode === 409 ? 'EMAIL_UNAVAILABLE' : 'TECHNICAL'
}
