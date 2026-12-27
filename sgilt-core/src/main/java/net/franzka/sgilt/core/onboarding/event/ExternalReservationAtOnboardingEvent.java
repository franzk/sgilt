package net.franzka.sgilt.core.onboarding.event;

import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;

import java.util.UUID;

/**
 * Évènement Spring in-process publié à la confirmation du compte d'un visiteur qui avait ajouté son
 * propre prestataire (prestataire externe) à l'événement qu'il créait. Le prestataire est ajouté,
 * et invité, par {@link ExternalReservationAtOnboardingEventListener} une fois la création du compte
 * et de l'événement commitée : comme en connecté, son compte Keycloak naît hors transaction et
 * l'invitation part après commit, sans toucher à la confirmation du compte.
 *
 * @param eventId        l'événement créé à la confirmation
 * @param organizerEmail l'email de l'organisateur dont le compte vient d'être créé
 * @param reservation    le prestataire externe saisi : rubrique, nom, email, statut de départ
 */
public record ExternalReservationAtOnboardingEvent(
        UUID eventId,
        String organizerEmail,
        AddExternalReservationRequest reservation
) {}
