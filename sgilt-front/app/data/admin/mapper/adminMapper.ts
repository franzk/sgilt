/**
 * Mapper — conversions entre DTOs et domain du module admin
 */
import type { PrestataireAdminListItemDto } from '../dto/PrestataireAdminListItemDto'
import type { PrestataireAdminFormat } from '../domain/PrestataireAdminFormat'
import type { PrestataireOnboardingPendingDto } from '../dto/PrestataireOnboardingPendingDto'
import type { PrestataireOnboardingPending } from '../domain/PrestataireOnboardingPending'
import type { ProvisionPrestataireRequestDto } from '../dto/ProvisionPrestataireRequestDto'
import type { PrestataireProvisioning } from '../domain/PrestataireProvisioning'
import type { ProvisionPrestataireResponseDto } from '../dto/ProvisionPrestataireResponseDto'
import type { ProvisionResult } from '../domain/ProvisionResult'
import type { AdminReservationListItemDto } from '../dto/AdminReservationListItemDto'
import type { AdminReservationListItem } from '../domain/AdminReservationListItem'
import type { OnboardingPendingDto } from '../dto/OnboardingPendingDto'
import type { OnboardingPending } from '../domain/OnboardingPending'
import type { CategorieAdminDto, SousCategorieAdminDto } from '../dto/CategorieAdminDto'
import type { CategorieAdmin, SousCategorieAdmin } from '../domain/CategorieAdmin'
import type { AdminEvenementListItemDto } from '../dto/AdminEvenementDto'
import type { AdminEvenementListItem } from '../domain/AdminEvenement'
import type { ClientInvitationDto, CreateClientInvitationRequestDto } from '../dto/ClientInvitationDto'
import type { ClientInvitation, ClientInvitationCreation } from '../domain/ClientInvitation'

export function mapPrestataireAdminFormat(dto: PrestataireAdminListItemDto): PrestataireAdminFormat {
  return {
    id: dto.id,
    name: dto.name,
    slug: dto.slug,
    status: dto.status,
    email: dto.email,
    categoryKey: dto.categoryKey,
    subcatKey: dto.subcatKey,
    reservationCounts: dto.reservationCounts,
  }
}

export function mapProvisionRequest(provisioning: PrestataireProvisioning): ProvisionPrestataireRequestDto {
  return {
    email: provisioning.email,
    firstName: provisioning.firstName,
    lastName: provisioning.lastName,
    slug: provisioning.slug,
    prestataireName: provisioning.prestataireName,
    category: provisioning.category,
    subcat: provisioning.subcat,
    cleEnMain: provisioning.cleEnMain,
  }
}

export function mapProvisionResult(dto: ProvisionPrestataireResponseDto): ProvisionResult {
  return {
    prestataireId: dto.prestataireId,
    utilisateurId: dto.utilisateurId,
    slug: dto.slug,
  }
}

export function mapPrestataireOnboardingPending(
  dto: PrestataireOnboardingPendingDto,
): PrestataireOnboardingPending {
  return {
    prestataireId: dto.prestataireId,
    prestataireName: dto.prestataireName,
    email: dto.email,
    linkSentAt: dto.linkSentAt,
    linkExpiresAt: dto.linkExpiresAt,
    guest: dto.guest,
  }
}

export function mapAdminReservationListItem(dto: AdminReservationListItemDto): AdminReservationListItem {
  return {
    id: dto.id,
    eventTitle: dto.eventTitle,
    organizerEmail: dto.organizerEmail,
    providerEmail: dto.providerEmail,
    providerSlug: dto.providerSlug,
    status: dto.status,
    createdAt: dto.createdAt,
  }
}

export function mapOnboardingPending(dto: OnboardingPendingDto): OnboardingPending {
  return {
    id: dto.id,
    email: dto.email,
    eventType: dto.eventType,
    eventDate: dto.eventDate,
    demandeCount: dto.demandeCount,
    state: dto.state,
    createdAt: dto.createdAt,
    expiresAt: dto.expiresAt,
  }
}

export function mapSousCategorieAdmin(dto: SousCategorieAdminDto): SousCategorieAdmin {
  return {
    key: dto.key,
    name: dto.name,
    categoryKey: dto.categoryKey,
    prestataireCount: dto.prestataireCount,
  }
}

export function mapCategorieAdmin(dto: CategorieAdminDto): CategorieAdmin {
  return {
    key: dto.key,
    name: dto.name,
    subcategories: dto.subcategories.map(mapSousCategorieAdmin),
  }
}

export function mapAdminEvenementListItem(dto: AdminEvenementListItemDto): AdminEvenementListItem {
  return {
    id: dto.id,
    title: dto.title,
    date: dto.date,
    ownerEmail: dto.ownerEmail,
    slug: dto.slug ?? undefined,
    features: {
      pagePubliqueEnabled: dto.pagePubliqueEnabled,
      billetterieEnabled: dto.billetterieEnabled,
    },
  }
}

export function mapClientInvitation(dto: ClientInvitationDto): ClientInvitation {
  return {
    id: dto.id,
    firstName: dto.firstName,
    lastName: dto.lastName,
    email: dto.email,
    eventType: dto.eventType,
    eventDate: dto.eventDate,
    prestataireName: dto.prestataireName,
    status: dto.status,
    linkSentAt: dto.linkSentAt,
    linkExpiresAt: dto.linkExpiresAt,
  }
}

export function mapClientInvitationRequest(creation: ClientInvitationCreation): CreateClientInvitationRequestDto {
  return {
    firstName: creation.firstName,
    lastName: creation.lastName,
    email: creation.email,
    telephone: creation.telephone.trim() || null,
    eventType: creation.eventType,
    eventDate: creation.eventDate,
    prestataireId: creation.prestataireId,
  }
}
