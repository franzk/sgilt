/**
 * Mapper — conversions DTO → domaine pour le module evenement
 */
import type { EvenementSummaryDto } from '../dto/EvenementSummaryDto'
import type { EventMetaDto } from '../dto/EventMetaDto'
import type { EventRubriqueDto } from '../dto/EventRubriqueDto'
import type { EventReservationSummaryDto } from '../dto/EventReservationSummaryDto'
import type { JournalEvenementDto } from '../dto/JournalEvenementDto'
import type { EventSummary } from '../domain/EventSummary'
import type { EventMeta } from '../domain/EventMeta'
import type { EventRubrique } from '../domain/EventRubrique'
import type { JournalEntry } from '../domain/JournalEntry'
import type { ClientContactInfo } from '~/data/reservation/domain/ClientContactInfo'
import type { ReservationSummary } from '~/data/reservation/domain/ReservationSummary'
import type { ReservationStatus } from '~/data/reservation/domain/ReservationStatus'

export function mapEvenementSummary(dto: EvenementSummaryDto): EventSummary {
  return {
    id: dto.id,
    title: dto.title,
    date: dto.date ? new Date(dto.date) : undefined,
    ville: dto.ville,
    coverImage: dto.imagePath ?? null,
    eventType: dto.eventType,
    confirmedCount: dto.confirmedCount,
    inDiscussionCount: dto.inDiscussionCount,
  }
}

export function mapEventMeta(dto: EventMetaDto): {
  event: EventMeta
  clientInfo: ClientContactInfo
} {
  return {
    event: {
      id: dto.id,
      title: dto.title,
      date: dto.date ? new Date(dto.date) : undefined,
      eventType: dto.eventType,
      ambiance: dto.ambiance,
      momentCle: dto.momentCle,
      description: dto.description,
      ville: dto.ville,
      lieu: dto.lieu,
      nbInvites: dto.nbInvites,
      coverImage: dto.imagePath ?? null,
      sharedNote: dto.sharedNote,
      lastUpdateDate: dto.lastUpdateDate ? new Date(dto.lastUpdateDate) : null,
      publicPageStatus: dto.publicPageStatus ?? undefined,
      billetterieEnabled: dto.billetterieEnabled,
      startTime: dto.startTime ?? undefined,
      endTime: dto.endTime ?? undefined,
    },
    clientInfo: {
      firstName: dto.clientInfo.firstName,
      lastName: dto.clientInfo.lastName ?? '',
      phone: dto.clientInfo.phone ?? '',
      email: dto.clientInfo.email,
    },
  }
}

export function mapJournalEntry(dto: JournalEvenementDto): JournalEntry {
  return {
    id: dto.id,
    date: new Date(dto.createdAt),
    modifications: dto.modifications.map((m) => ({
      champ: m.champ,
      avant: m.avant,
      apres: m.apres,
    })),
    isCreation: false,
  }
}

export function mapEventReservation(dto: EventReservationSummaryDto): ReservationSummary {
  return {
    id: dto.id,
    prestataireId: dto.prestataireId,
    prestataireName: dto.prestataireName,
    prestataireSlug: dto.prestataireSlug ?? undefined,
    prestatairePhoto: dto.prestatairePhoto ?? undefined,
    category: dto.category,
    status: dto.status as ReservationStatus,
    unreadNotesCount: dto.unreadNotesCount,
    invitationFailed: dto.invitationFailed,
  }
}

export function mapEventRubrique(dto: EventRubriqueDto): EventRubrique {
  return {
    key: dto.key,
    reservations: dto.reservations.map(mapEventReservation),
  }
}
