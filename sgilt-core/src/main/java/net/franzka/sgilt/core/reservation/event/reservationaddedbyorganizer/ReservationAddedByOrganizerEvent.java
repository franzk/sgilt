package net.franzka.sgilt.core.reservation.event.reservationaddedbyorganizer;

import jakarta.annotation.Nullable;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Évènement Spring in-process publié quand un organisateur ajoute à son événement un prestataire
 * déjà activé sur Sgilt (depuis « Ajouter mon prestataire ») — faits bruts, pas de texte
 * pré-rendu. Seul le prestataire est notifié ; un prestataire pas encore activé reçoit à la place
 * son invitation, envoyée par le core. Republié sur RabbitMQ par
 * {@link ReservationAddedByOrganizerEventListener} une fois la transaction commitée. Structure
 * identique (mêmes noms de champs) à l'enregistrement consommé côté {@code sgilt-notifications}.
 *
 * @param reservationId      l'identifiant de la réservation créée
 * @param recipientUserId    l'identifiant {@code Utilisateur} du prestataire à notifier (traçabilité)
 * @param recipientEmail     l'email du prestataire à notifier — clé de résolution du destinataire
 * @param organizerFirstName le prénom de l'organisateur
 * @param organizerLastName  le nom de l'organisateur
 * @param eventDate          la date de l'événement, ou {@code null} si elle n'est pas fixée
 */
public record ReservationAddedByOrganizerEvent(
        UUID reservationId,
        UUID recipientUserId,
        String recipientEmail,
        String organizerFirstName,
        String organizerLastName,
        @Nullable LocalDate eventDate
) {

    /**
     * Routing key utilisée pour publier cet évènement sur l'exchange
     * {@value net.franzka.sgilt.core.notifier.DomainEventsConfig#DOMAIN_EVENTS_EXCHANGE}.
     */
    public static final String ROUTING_KEY = "reservation.added_by_organizer";
}
