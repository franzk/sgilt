package net.franzka.sgilt.notifications.notification.event;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Faits bruts publiés par sgilt-core quand un organisateur ajoute à son événement un prestataire
 * déjà activé sur Sgilt — pas de texte pré-rendu, c'est à
 * {@link net.franzka.sgilt.notifications.notification.service.NotificationService} de construire le
 * titre/corps/lien affichés au prestataire.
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
        LocalDate eventDate
) {}
