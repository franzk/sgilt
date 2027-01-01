package net.franzka.sgilt.notifications.notification.event;

import java.util.UUID;

/**
 * Faits bruts publiés par sgilt-core quand un prestataire externe, saisi à la création de
 * l'événement, a été ajouté sans son e-mail faute d'avoir pu l'inviter (adresse d'un compte qui
 * n'est pas un prestataire, erreur technique) — destinés à l'organisateur, que la note du suivi de
 * la réservation renseigne sur la raison.
 *
 * @param reservationId      l'identifiant de la réservation
 * @param eventId            l'identifiant de l'évènement concerné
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
) {}
