package net.franzka.sgilt.notifications.notification.listener;

import net.franzka.sgilt.notifications.config.RabbitConfig;
import net.franzka.sgilt.notifications.notification.event.ReservationAddedByOrganizerEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationAddedBySgiltEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationContactReminderDueEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationInvitationFailedEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationCreatedEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationFeedItemAddedEvent;
import net.franzka.sgilt.notifications.notification.event.ReservationStatusChangedEvent;
import net.franzka.sgilt.notifications.notification.service.NotificationService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.support.converter.SmartMessageConverter;
import org.springframework.core.ParameterizedTypeReference;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DomainEventListenerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private SmartMessageConverter messageConverter;

    @InjectMocks
    private DomainEventListener listener;

    @Nested
    class OnMessage {

        @Test
        void givenReservationCreatedRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationCreatedEvent event = new ReservationCreatedEvent(
                    UUID.randomUUID(), UUID.randomUUID(), "presta@example.com",
                    "Sophie", "Leroy", "Anniversaire de Paul", LocalDate.now());
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationCreatedEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_CREATED_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationAddedBySgiltRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationAddedBySgiltEvent event = new ReservationAddedBySgiltEvent(
                    UUID.randomUUID(), UUID.randomUUID(), "presta@example.com",
                    "Julie", "Martin", LocalDate.of(2027, 6, 12));
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationAddedBySgiltEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_ADDED_BY_SGILT_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationAddedByOrganizerRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationAddedByOrganizerEvent event = new ReservationAddedByOrganizerEvent(
                    UUID.randomUUID(), UUID.randomUUID(), "presta@example.com",
                    "Camille", "Martin", LocalDate.of(2027, 1, 3));
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationAddedByOrganizerEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_ADDED_BY_ORGANIZER_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationStatusChangedRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationStatusChangedEvent event = new ReservationStatusChangedEvent(
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "client@example.com",
                    "CONFIRMED", "Studio Fleur", "PRO", "Anniversaire de Paul", LocalDate.now());
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationStatusChangedEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_STATUS_CHANGED_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationFeedItemAddedRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationFeedItemAddedEvent event = new ReservationFeedItemAddedEvent(
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "client@example.com",
                    "NOTE", 1, "Studio Fleur", "PRO", "Anniversaire de Paul", LocalDate.now());
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationFeedItemAddedEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_FEED_ITEM_ADDED_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationContactReminderDueRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationContactReminderDueEvent event = new ReservationContactReminderDueEvent(
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "client@example.com",
                    "Sophie", "Studio Fleur", "Anniversaire de Paul", LocalDate.now());
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationContactReminderDueEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_CONTACT_REMINDER_DUE_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenReservationInvitationFailedRoutingKey_whenOnMessage_thenDelegatesToNotificationService() {
            ReservationInvitationFailedEvent event = new ReservationInvitationFailedEvent(
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "client@example.com",
                    "Sophie", "DJ Max", "Anniversaire de Paul");
            Message message = mock(Message.class);
            when(messageConverter.fromMessage(eq(message), eq(ParameterizedTypeReference.forType(ReservationInvitationFailedEvent.class)))).thenReturn(event);

            listener.onMessage(message, RabbitConfig.RESERVATION_INVITATION_FAILED_RK);

            verify(notificationService).createFromEvent(event);
        }

        @Test
        void givenUnknownRoutingKey_whenOnMessage_thenThrowsRejectAndDontRequeue() {
            Message message = mock(Message.class);

            assertThatThrownBy(() -> listener.onMessage(message, "unknown.routing.key"))
                    .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        }
    }
}
