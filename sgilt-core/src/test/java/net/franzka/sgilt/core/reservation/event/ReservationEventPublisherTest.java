package net.franzka.sgilt.core.reservation.event;

import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.reservation.domain.FeedCaller;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.event.mapper.ReservationEventMapper;
import net.franzka.sgilt.core.reservation.event.reservationaddedbyorganizer.ReservationAddedByOrganizerEvent;
import net.franzka.sgilt.core.reservation.event.reservationaddedbysgilt.ReservationAddedBySgiltEvent;
import net.franzka.sgilt.core.reservation.event.reservationcontactreminderdue.ReservationContactReminderDueEvent;
import net.franzka.sgilt.core.reservation.event.reservationinvitationfailed.ReservationInvitationFailedEvent;
import net.franzka.sgilt.core.reservation.event.reservationcreated.ReservationCreatedEvent;
import net.franzka.sgilt.core.reservation.event.reservationfeeditemadded.ReservationFeedItemAddedEvent;
import net.franzka.sgilt.core.reservation.event.reservationstatuschanged.ReservationStatusChangedEvent;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.domain.UtilisateurStatus;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationEventPublisherTest {

    @Mock
    private ReservationEventMapper reservationEventMapper;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private ReservationEventPublisher reservationEventPublisher;

    // réservation dont le client est dans le statut donné, au statut CONFIRMED, chez un prestataire au compte actif
    private Reservation reservationWithClient(UtilisateurStatus clientStatus) {
        return Reservation.builder()
                .id(UUID.randomUUID())
                .status(ReservationStatus.CONFIRMED)
                .utilisateur(Utilisateur.builder().id(UUID.randomUUID()).status(clientStatus).build())
                .prestataire(Prestataire.builder().utilisateur(
                        Utilisateur.builder().id(UUID.randomUUID()).status(UtilisateurStatus.ACTIVE).build()).build())
                .build();
    }

    // réservation d'un client actif chez un prestataire dont le compte n'est pas encore activé
    private Reservation reservationWithProNotActivated() {
        return Reservation.builder()
                .id(UUID.randomUUID())
                .status(ReservationStatus.CONFIRMED)
                .utilisateur(Utilisateur.builder().id(UUID.randomUUID()).status(UtilisateurStatus.ACTIVE).build())
                .prestataire(Prestataire.builder().utilisateur(
                        Utilisateur.builder().id(UUID.randomUUID()).status(UtilisateurStatus.INVITED).build()).build())
                .build();
    }

    // réservation d'un client actif chez un prestataire externe pas encore sur Sgilt (sans utilisateur)
    private Reservation reservationWithGuestNotJoined() {
        return Reservation.builder()
                .id(UUID.randomUUID())
                .status(ReservationStatus.CONFIRMED)
                .utilisateur(Utilisateur.builder().id(UUID.randomUUID()).status(UtilisateurStatus.ACTIVE).build())
                .prestataire(Prestataire.builder().build())
                .build();
    }

    // -------------------------------------------------------------------------
    // évènements à destination du prestataire
    // -------------------------------------------------------------------------

    @Nested
    class PublishCreated {

        @Test
        void givenReservation_whenPublishCreated_thenPublishesMappedEvent() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationCreatedEvent event = mock(ReservationCreatedEvent.class);
            when(reservationEventMapper.toReservationCreatedEvent(reservation)).thenReturn(event);

            reservationEventPublisher.publishCreated(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenGuestNotJoined_whenPublishCreated_thenPublishesNothing() {
            reservationEventPublisher.publishCreated(reservationWithGuestNotJoined());

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    @Nested
    class PublishAddedBySgilt {

        @Test
        void givenInvitedClient_whenPublishAddedBySgilt_thenPublishesMappedEventToPro() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.INVITED);
            ReservationAddedBySgiltEvent event = mock(ReservationAddedBySgiltEvent.class);
            when(reservationEventMapper.toReservationAddedBySgiltEvent(reservation)).thenReturn(event);

            reservationEventPublisher.publishAddedBySgilt(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }
    }

    @Nested
    class PublishAddedByOrganizer {

        @Test
        void givenPrestataireOnSgilt_whenPublishAddedByOrganizer_thenPublishesMappedEventToPro() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationAddedByOrganizerEvent event = mock(ReservationAddedByOrganizerEvent.class);
            when(reservationEventMapper.toReservationAddedByOrganizerEvent(reservation)).thenReturn(event);

            reservationEventPublisher.publishAddedByOrganizer(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenProNotActivated_whenPublishAddedByOrganizer_thenPublishesNothing() {
            reservationEventPublisher.publishAddedByOrganizer(reservationWithProNotActivated());

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }

        @Test
        void givenGuestNotJoined_whenPublishAddedByOrganizer_thenPublishesNothing() {
            reservationEventPublisher.publishAddedByOrganizer(reservationWithGuestNotJoined());

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    @Nested
    class PublishStatusChangedToPro {

        @Test
        void givenReservation_whenPublishStatusChangedToPro_thenPublishesMappedEventWithCurrentStatus() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationStatusChangedEvent event = mock(ReservationStatusChangedEvent.class);
            when(reservationEventMapper.toStatusChangedEventForPro(reservation, ReservationStatus.CONFIRMED)).thenReturn(event);

            reservationEventPublisher.publishStatusChangedToPro(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenGuestNotJoined_whenPublishStatusChangedToPro_thenPublishesNothing() {
            reservationEventPublisher.publishStatusChangedToPro(reservationWithGuestNotJoined());

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    // -------------------------------------------------------------------------
    // évènements à destination du client
    // -------------------------------------------------------------------------

    @Nested
    class PublishStatusChangedToClient {

        @Test
        void givenActiveClient_whenPublishStatusChangedToClient_thenPublishesMappedEventWithCurrentStatus() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationStatusChangedEvent event = mock(ReservationStatusChangedEvent.class);
            when(reservationEventMapper.toStatusChangedEventForClient(reservation, ReservationStatus.CONFIRMED)).thenReturn(event);

            reservationEventPublisher.publishStatusChangedToClient(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenInvitedClient_whenPublishStatusChangedToClient_thenPublishesNothing() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.INVITED);

            reservationEventPublisher.publishStatusChangedToClient(reservation);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    @Nested
    class PublishFeedItemAdded {

        @Test
        void givenNonPersonalItemFromPrestataireAndActiveClient_whenPublishFeedItemAdded_thenPublishesEventForClient() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationFeedItemAddedEvent event = mock(ReservationFeedItemAddedEvent.class);
            when(reservationEventMapper.toFeedItemAddedEventForClient(reservation, FeedItemType.DOCUMENT, 3)).thenReturn(event);

            reservationEventPublisher.publishFeedItemAdded(reservation, FeedCaller.PRESTATAIRE, FeedItemType.DOCUMENT, false, 3);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenNonPersonalItemFromPrestataireAndInvitedClient_whenPublishFeedItemAdded_thenPublishesNothing() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.INVITED);

            reservationEventPublisher.publishFeedItemAdded(reservation, FeedCaller.PRESTATAIRE, FeedItemType.DOCUMENT, false, 3);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }

        @Test
        void givenNonPersonalItemFromClientAndProNotActivated_whenPublishFeedItemAdded_thenPublishesNothing() {
            reservationEventPublisher.publishFeedItemAdded(
                    reservationWithProNotActivated(), FeedCaller.CLIENT, FeedItemType.NOTE, false, 1);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }

        @Test
        void givenNonPersonalItemFromClient_whenPublishFeedItemAdded_thenPublishesEventForPro() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationFeedItemAddedEvent event = mock(ReservationFeedItemAddedEvent.class);
            when(reservationEventMapper.toFeedItemAddedEventForPro(reservation, FeedItemType.NOTE, 1)).thenReturn(event);

            reservationEventPublisher.publishFeedItemAdded(reservation, FeedCaller.CLIENT, FeedItemType.NOTE, false, 1);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenPersonalItem_whenPublishFeedItemAdded_thenPublishesNothing() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);

            reservationEventPublisher.publishFeedItemAdded(reservation, FeedCaller.PRESTATAIRE, FeedItemType.NOTE, true, 1);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    @Nested
    class PublishContactReminderDue {

        @Test
        void givenActiveClient_whenPublishContactReminderDue_thenPublishesMappedEvent() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationContactReminderDueEvent event = mock(ReservationContactReminderDueEvent.class);
            when(reservationEventMapper.toContactReminderDueEvent(reservation)).thenReturn(event);

            reservationEventPublisher.publishContactReminderDue(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenInvitedClient_whenPublishContactReminderDue_thenPublishesNothing() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.INVITED);

            reservationEventPublisher.publishContactReminderDue(reservation);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }

    @Nested
    class PublishInvitationFailed {

        @Test
        void givenActiveClient_whenPublishInvitationFailed_thenPublishesMappedEvent() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.ACTIVE);
            ReservationInvitationFailedEvent event = mock(ReservationInvitationFailedEvent.class);
            when(reservationEventMapper.toInvitationFailedEvent(reservation)).thenReturn(event);

            reservationEventPublisher.publishInvitationFailed(reservation);

            verify(applicationEventPublisher).publishEvent(event);
        }

        @Test
        void givenInvitedClient_whenPublishInvitationFailed_thenPublishesNothing() {
            Reservation reservation = reservationWithClient(UtilisateurStatus.INVITED);

            reservationEventPublisher.publishInvitationFailed(reservation);

            verifyNoInteractions(reservationEventMapper, applicationEventPublisher);
        }
    }
}
