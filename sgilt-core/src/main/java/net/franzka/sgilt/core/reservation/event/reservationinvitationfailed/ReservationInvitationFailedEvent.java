package net.franzka.sgilt.core.reservation.event.reservationinvitationfailed;

import java.util.UUID;

/**
 * Évènement Spring in-process publié quand un prestataire externe, saisi à la création de
 * l'événement depuis le parcours public, est ajouté sans son e-mail faute d'avoir pu l'inviter
 * (adresse d'un compte qui n'est pas un prestataire, erreur technique) — faits bruts, pas de texte
 * pré-rendu. Republié sur RabbitMQ par {@link ReservationInvitationFailedEventListener} une fois la
 * transaction commitée. Destiné à l'organisateur : l'avertir, la note du suivi explique pourquoi.
 *
 * @param reservationId      l'identifiant de la réservation
 * @param eventId            l'identifiant de l'évènement concerné — nécessaire à la construction du
 *                           lien de navigation côté client
 * @param recipientUserId    l'identifiant {@code Utilisateur} de l'organisateur (traçabilité)
 * @param recipientEmail     l'email de l'organisateur — clé de résolution du destinataire
 * @param recipientFirstName le prénom de l'organisateur, pour la salutation
 * @param prestataireName    le nom du prestataire qui n'a pas pu être invité
 * @param eventTitle         le titre de l'évènement concerné
 */
public record ReservationInvitationFailedEvent(
        UUID reservationId,
        UUID eventId,
        UUID recipientUserId,
        String recipientEmail,
        String recipientFirstName,
        String prestataireName,
        String eventTitle
) {

    /**
     * Routing key utilisée pour publier cet évènement sur l'exchange
     * {@value net.franzka.sgilt.core.notifier.DomainEventsConfig#DOMAIN_EVENTS_EXCHANGE}.
     */
    public static final String ROUTING_KEY = "reservation.invitation_failed";
}
