/**
 * Mapper — DTO des réservations (client, prestataire, admin) vers les objets du domaine.
 */
import type { ReservationMetaDto } from '../dto/ReservationMetaDto'
import type { ProReservationSummaryDto } from '../dto/ProReservationSummaryDto'
import type { ProReservationDetailDto } from '../dto/ProReservationDetailDto'
import type { ActiveReservationItemDto, ActiveReservationsDto } from '../dto/ActiveReservationsDto'
import type { ReservationMeta } from '../domain/ReservationMeta'
import type { ProReservationSummary } from '../domain/ProReservationSummary'
import type { ProReservationDetail } from '../domain/ProReservationDetail'
import type { ActiveReservations, ActiveReservationItem } from '../domain/ActiveReservation'
import type { ReservationStatus } from '../domain/ReservationStatus'
import type { EventMeta } from '~/data/evenement/domain/EventMeta'
import type { ClientContactInfo } from '../domain/ClientContactInfo'

export function mapReservationMeta(dto: ReservationMetaDto): ReservationMeta {
  return {
    id: dto.id,
    prestataireId: dto.prestataireId,
    prestataireName: dto.prestataireName,
    prestataireSlug: dto.prestataireSlug ?? undefined,
    prestatairePhoto: dto.prestatairePhoto ?? undefined,
    category: dto.category,
    status: dto.status as ReservationMeta['status'],
    unreadNotesCount: dto.unreadNotesCount,
    invitationFailed: dto.invitationFailed,
  }
}

export function mapProReservationSummary(dto: ProReservationSummaryDto): ProReservationSummary {
  return {
    id: dto.id,
    titre: dto.evenementTitre,
    eventType: dto.evenementType ?? undefined,
    clientFirstName: dto.clientFirstName,
    clientLastName: dto.clientLastName,
    date: new Date(dto.datePrestation),
    statut: dto.statut as ReservationStatus,
    image: dto.image ?? undefined,
    unreadNotesCount: dto.unreadNotesCount,
  }
}

function mapProReservationDetailEvent(dto: ProReservationDetailDto): EventMeta {
  return {
    id: dto.evenementId,
    title: dto.evenementTitre,
    date: dto.evenementDate ? new Date(dto.evenementDate) : undefined,
    eventType: dto.evenementType ?? undefined,
    ville: dto.evenementVille ?? undefined,
    lieu: dto.evenementLieu ?? undefined,
    nbInvites: dto.evenementNbInvites ?? undefined,
    ambiance: dto.evenementAmbiance ?? undefined,
    momentCle: dto.evenementMomentCle ?? undefined,
    description: dto.evenementDescription ?? undefined,
    coverImage: dto.evenementImagePath ?? null,
    sharedNote: dto.evenementNotePartagee ?? '',
    lastUpdateDate: dto.evenementLastUpdateDate ? new Date(dto.evenementLastUpdateDate) : null,
  }
}

function mapProReservationDetailClientInfo(dto: ProReservationDetailDto): ClientContactInfo {
  return {
    firstName: dto.clientFirstName,
    lastName: dto.clientLastName,
    phone: dto.clientPhone ?? '',
    email: dto.clientEmail,
  }
}

export function mapProReservationDetail(dto: ProReservationDetailDto): ProReservationDetail {
  return {
    id: dto.id,
    prestataireId: '',
    prestataireName: dto.prestataireName,
    prestatairePhoto: dto.prestatairePhoto ?? undefined,
    category: dto.category,
    status: dto.statut as ProReservationDetail['status'],
    unreadNotesCount: 0,
    // Seul l'organisateur voit qu'une invitation n'a pas pu partir : le prestataire, jamais
    invitationFailed: false,
    event: mapProReservationDetailEvent(dto),
    clientInfo: mapProReservationDetailClientInfo(dto),
  }
}

function mapActiveReservationItem(dto: ActiveReservationItemDto): ActiveReservationItem {
  return {
    reservationId: dto.reservationId,
    status: dto.status as ReservationStatus,
    evenementId: dto.evenementId,
    evenementTitle: dto.evenementTitle,
    prestataireSlug: dto.prestataireSlug,
    prestataireName: dto.prestataireName,
    prestataireAvatar: dto.prestataireAvatar,
  }
}

export function mapActiveReservations(dto: ActiveReservationsDto): ActiveReservations {
  return {
    items: dto.items.map(mapActiveReservationItem),
    hasConfirmed: dto.hasConfirmed,
  }
}
