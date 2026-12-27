package net.franzka.sgilt.core.reservation.event.mapper;

import net.franzka.sgilt.core.evenement.domain.Evenement;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.event.ActorRole;
import net.franzka.sgilt.core.reservation.event.FeedItemType;
import net.franzka.sgilt.core.reservation.event.reservationaddedbyorganizer.ReservationAddedByOrganizerEvent;
import net.franzka.sgilt.core.reservation.event.reservationaddedbysgilt.ReservationAddedBySgiltEvent;
import net.franzka.sgilt.core.reservation.event.reservationcontactreminderdue.ReservationContactReminderDueEvent;
import net.franzka.sgilt.core.reservation.event.reservationinvitationfailed.ReservationInvitationFailedEvent;
import net.franzka.sgilt.core.reservation.event.reservationcreated.ReservationCreatedEvent;
import net.franzka.sgilt.core.reservation.event.reservationfeeditemadded.ReservationFeedItemAddedEvent;
import net.franzka.sgilt.core.reservation.event.reservationstatuschanged.ReservationStatusChangedEvent;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationEventMapperTest {

    private final ReservationEventMapper mapper = new ReservationEventMapperImpl();

    @Nested
    class ToReservationCreatedEvent {

        @Test
        void givenReservation_whenToReservationCreatedEvent_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID prestataireUserId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur prestataireUtilisateur = Utilisateur.builder()
                    .id(prestataireUserId)
                    .email("presta@example.com")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .utilisateur(prestataireUtilisateur)
                    .build();
            Utilisateur client = Utilisateur.builder()
                    .firstName("Sophie")
                    .lastName("Leroy")
                    .build();
            Evenement evenement = Evenement.builder()
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.NEW)
                    .build();

            ReservationCreatedEvent event = mapper.toReservationCreatedEvent(reservation);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.recipientUserId()).isEqualTo(prestataireUserId);
            assertThat(event.recipientEmail()).isEqualTo("presta@example.com");
            assertThat(event.clientFirstName()).isEqualTo("Sophie");
            assertThat(event.clientLastName()).isEqualTo("Leroy");
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToReservationAddedBySgiltEvent {

        @Test
        void givenConfirmedReservation_whenToReservationAddedBySgiltEvent_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID prestataireUserId = UUID.randomUUID();
            LocalDate date = LocalDate.of(2027, 6, 12);
            Prestataire prestataire = Prestataire.builder()
                    .utilisateur(Utilisateur.builder().id(prestataireUserId).email("presta@example.com").build())
                    .build();
            Utilisateur client = Utilisateur.builder().firstName("Julie").lastName("Martin").build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .date(date)
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            ReservationAddedBySgiltEvent event = mapper.toReservationAddedBySgiltEvent(reservation);

            assertThat(event).isEqualTo(new ReservationAddedBySgiltEvent(
                    reservationId, prestataireUserId, "presta@example.com", "Julie", "Martin", date));
        }
    }

    @Nested
    class ToReservationAddedByOrganizerEvent {

        // réservation ajoutée par l'organisateur Camille Martin, pour un événement à la date donnée
        private Reservation reservationOn(UUID reservationId, UUID prestataireUserId, LocalDate date) {
            Prestataire prestataire = Prestataire.builder()
                    .utilisateur(Utilisateur.builder().id(prestataireUserId).email("presta@example.com").build())
                    .build();
            Utilisateur organizer = Utilisateur.builder().firstName("Camille").lastName("Martin").build();
            return Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(organizer)
                    .date(date)
                    .status(ReservationStatus.CONFIRMED)
                    .build();
        }

        @Test
        void givenReservation_whenToReservationAddedByOrganizerEvent_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID prestataireUserId = UUID.randomUUID();
            LocalDate date = LocalDate.of(2027, 1, 3);

            ReservationAddedByOrganizerEvent event =
                    mapper.toReservationAddedByOrganizerEvent(reservationOn(reservationId, prestataireUserId, date));

            assertThat(event).isEqualTo(new ReservationAddedByOrganizerEvent(
                    reservationId, prestataireUserId, "presta@example.com", "Camille", "Martin", date));
        }

        @Test
        void givenEventWithoutDate_whenToReservationAddedByOrganizerEvent_thenEventDateIsNull() {
            ReservationAddedByOrganizerEvent event = mapper.toReservationAddedByOrganizerEvent(
                    reservationOn(UUID.randomUUID(), UUID.randomUUID(), null));

            assertThat(event.eventDate()).isNull();
        }
    }

    @Nested
    class ToStatusChangedEventForClient {

        @Test
        void givenReservationAndStatus_whenToStatusChangedEventForClient_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID clientId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur client = Utilisateur.builder()
                    .id(clientId)
                    .email("client@example.com")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .name("Studio Fleur")
                    .build();
            Evenement evenement = Evenement.builder()
                    .id(eventId)
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            ReservationStatusChangedEvent event = mapper.toStatusChangedEventForClient(reservation, ReservationStatus.CONFIRMED);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.eventId()).isEqualTo(eventId);
            assertThat(event.recipientUserId()).isEqualTo(clientId);
            assertThat(event.recipientEmail()).isEqualTo("client@example.com");
            assertThat(event.status()).isEqualTo(ReservationStatus.CONFIRMED);
            assertThat(event.actorName()).isEqualTo("Studio Fleur");
            assertThat(event.actorRole()).isEqualTo(ActorRole.PRO);
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToStatusChangedEventForPro {

        @Test
        void givenReservationAndStatus_whenToStatusChangedEventForPro_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID prestataireUserId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur prestataireUtilisateur = Utilisateur.builder()
                    .id(prestataireUserId)
                    .email("presta@example.com")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .utilisateur(prestataireUtilisateur)
                    .build();
            Utilisateur client = Utilisateur.builder()
                    .firstName("Sophie")
                    .lastName("Leroy")
                    .build();
            Evenement evenement = Evenement.builder()
                    .id(eventId)
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.CANCELED_BY_CLIENT_PRE_CONTACT)
                    .build();

            ReservationStatusChangedEvent event =
                    mapper.toStatusChangedEventForPro(reservation, ReservationStatus.CANCELED_BY_CLIENT_PRE_CONTACT);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.eventId()).isEqualTo(eventId);
            assertThat(event.recipientUserId()).isEqualTo(prestataireUserId);
            assertThat(event.recipientEmail()).isEqualTo("presta@example.com");
            assertThat(event.status()).isEqualTo(ReservationStatus.CANCELED_BY_CLIENT_PRE_CONTACT);
            assertThat(event.actorName()).isEqualTo("Sophie Leroy");
            assertThat(event.actorRole()).isEqualTo(ActorRole.USER);
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToFeedItemAddedEventForClient {

        @Test
        void givenReservationAndItemType_whenToFeedItemAddedEventForClient_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID clientId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur client = Utilisateur.builder()
                    .id(clientId)
                    .email("client@example.com")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .name("Studio Fleur")
                    .build();
            Evenement evenement = Evenement.builder()
                    .id(eventId)
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            ReservationFeedItemAddedEvent event =
                    mapper.toFeedItemAddedEventForClient(reservation, FeedItemType.NOTE, 1);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.eventId()).isEqualTo(eventId);
            assertThat(event.recipientUserId()).isEqualTo(clientId);
            assertThat(event.recipientEmail()).isEqualTo("client@example.com");
            assertThat(event.itemType()).isEqualTo(FeedItemType.NOTE);
            assertThat(event.itemCount()).isEqualTo(1);
            assertThat(event.actorName()).isEqualTo("Studio Fleur");
            assertThat(event.actorRole()).isEqualTo(ActorRole.PRO);
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToFeedItemAddedEventForPro {

        @Test
        void givenReservationAndItemType_whenToFeedItemAddedEventForPro_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID prestataireUserId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur prestataireUtilisateur = Utilisateur.builder()
                    .id(prestataireUserId)
                    .email("presta@example.com")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .utilisateur(prestataireUtilisateur)
                    .build();
            Utilisateur client = Utilisateur.builder()
                    .firstName("Sophie")
                    .lastName("Leroy")
                    .build();
            Evenement evenement = Evenement.builder()
                    .id(eventId)
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            ReservationFeedItemAddedEvent event =
                    mapper.toFeedItemAddedEventForPro(reservation, FeedItemType.DOCUMENT, 3);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.eventId()).isEqualTo(eventId);
            assertThat(event.recipientUserId()).isEqualTo(prestataireUserId);
            assertThat(event.recipientEmail()).isEqualTo("presta@example.com");
            assertThat(event.itemType()).isEqualTo(FeedItemType.DOCUMENT);
            assertThat(event.itemCount()).isEqualTo(3);
            assertThat(event.actorName()).isEqualTo("Sophie Leroy");
            assertThat(event.actorRole()).isEqualTo(ActorRole.USER);
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToContactReminderDueEvent {

        @Test
        void givenReservation_whenToContactReminderDueEvent_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID clientId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            LocalDate date = LocalDate.now();

            Utilisateur client = Utilisateur.builder()
                    .id(clientId)
                    .email("client@example.com")
                    .firstName("Sophie")
                    .build();
            Prestataire prestataire = Prestataire.builder()
                    .name("DJ Max")
                    .build();
            Evenement evenement = Evenement.builder()
                    .id(eventId)
                    .title("Anniversaire de Paul")
                    .build();
            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(prestataire)
                    .utilisateur(client)
                    .evenement(evenement)
                    .date(date)
                    .status(ReservationStatus.NEW)
                    .build();

            ReservationContactReminderDueEvent event = mapper.toContactReminderDueEvent(reservation);

            assertThat(event.reservationId()).isEqualTo(reservationId);
            assertThat(event.eventId()).isEqualTo(eventId);
            assertThat(event.recipientUserId()).isEqualTo(clientId);
            assertThat(event.recipientEmail()).isEqualTo("client@example.com");
            assertThat(event.recipientFirstName()).isEqualTo("Sophie");
            assertThat(event.prestataireName()).isEqualTo("DJ Max");
            assertThat(event.eventTitle()).isEqualTo("Anniversaire de Paul");
            assertThat(event.eventDate()).isEqualTo(date);
        }
    }

    @Nested
    class ToInvitationFailedEvent {

        @Test
        void givenReservation_whenToInvitationFailedEvent_thenMapsAllFields() {
            UUID reservationId = UUID.randomUUID();
            UUID clientId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();

            Reservation reservation = Reservation.builder()
                    .id(reservationId)
                    .prestataire(Prestataire.builder().name("DJ Max").build())
                    .utilisateur(Utilisateur.builder().id(clientId).email("client@example.com").firstName("Sophie").build())
                    .evenement(Evenement.builder().id(eventId).title("Anniversaire de Paul").build())
                    .date(LocalDate.now())
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            ReservationInvitationFailedEvent event = mapper.toInvitationFailedEvent(reservation);

            assertThat(event).isEqualTo(new ReservationInvitationFailedEvent(reservationId, eventId, clientId,
                    "client@example.com", "Sophie", "DJ Max", "Anniversaire de Paul"));
        }
    }
}
