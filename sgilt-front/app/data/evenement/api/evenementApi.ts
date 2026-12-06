/**
 * Couche API — appels HTTP vers /user/events
 */
import { apiFetch } from '~/composables/useApi'
import type { EvenementSummaryDto } from '../dto/EvenementSummaryDto'
import type { EventDto } from '../dto/EventDto'
import type { CreateEventRequestDto } from '../dto/CreateEventRequestDto'
import type {
  AddExternalReservationRequestDto,
  AddExternalReservationResponseDto,
} from '../dto/AddExternalReservationRequestDto'
import type { EventMetaDto } from '../dto/EventMetaDto'
import type { EventMetaPatchRequestDto } from '../dto/EventMetaPatchRequestDto'
import type { EventHorairesRequestDto } from '../dto/EventHorairesRequestDto'
import type { JournalEvenementPageDto } from '../dto/JournalEvenementDto'

export interface CoverUrlResponseDto {
  imagePath: string
}

export async function getEvenementsApi(): Promise<EvenementSummaryDto[]> {
  return apiFetch<EvenementSummaryDto[]>('/user/events')
}

export async function getEventApi(eventId: string): Promise<EventDto> {
  return apiFetch<EventDto>(`/user/events/${eventId}`)
}

export async function patchEventApi(
  eventId: string,
  patch: EventMetaPatchRequestDto,
): Promise<EventMetaDto> {
  return apiFetch<EventMetaDto>(`/user/events/${eventId}`, { method: 'PATCH', body: patch })
}

export async function putEventHorairesApi(
  eventId: string,
  horaires: EventHorairesRequestDto,
): Promise<EventMetaDto> {
  return apiFetch<EventMetaDto>(`/user/events/${eventId}/horaires`, { method: 'PUT', body: horaires })
}

export async function getEventJournalApi(
  eventId: string,
  page: number,
): Promise<JournalEvenementPageDto> {
  return apiFetch<JournalEvenementPageDto>(`/user/events/${eventId}/journal`, { params: { page } })
}

export async function uploadEventCoverApi(
  eventId: string,
  file: File,
): Promise<CoverUrlResponseDto> {
  const body = new FormData()
  body.append('file', file)
  return apiFetch<CoverUrlResponseDto>(`/user/events/${eventId}/cover`, { method: 'PATCH', body })
}

export async function selectEventCoverApi(
  eventId: string,
  imagePath: string,
): Promise<CoverUrlResponseDto> {
  return apiFetch<CoverUrlResponseDto>(`/user/events/${eventId}/cover/select`, {
    method: 'PATCH',
    body: { imagePath },
  })
}

// Création d'un événement (flow « Nouvel événement » connecté), avec sa première demande éventuelle.
export async function createEventApi(body: CreateEventRequestDto): Promise<{ eventId: string }> {
  return apiFetch<{ eventId: string }>('/user/events', { method: 'POST', body })
}

// Ajout d'un prestataire trouvé hors Sgilt : la réservation naît au statut choisi.
export async function addExternalReservationApi(
  eventId: string,
  body: AddExternalReservationRequestDto,
): Promise<AddExternalReservationResponseDto> {
  return apiFetch<AddExternalReservationResponseDto>(
    `/user/events/${eventId}/reservations/externe`,
    { method: 'POST', body },
  )
}

export async function addReservationApi(
  eventId: string,
  prestataireId: string,
  message: string | null,
): Promise<void> {
  await apiFetch(`/user/events/${eventId}/reservations`, {
    method: 'POST',
    body: { prestataireId, message },
  })
}
