package net.franzka.sgilt.core.reservation.event.reservationinvitationfailed;

import net.franzka.sgilt.core.notifier.DomainEventPublisher;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReservationInvitationFailedEventListenerTest {

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private ReservationInvitationFailedEventListener listener;

    @Nested
    class Handle {

        @Test
        void givenEvent_whenHandle_thenDelegatesToDomainEventPublisher() {
            ReservationInvitationFailedEvent event = new ReservationInvitationFailedEvent(
                    UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "client@example.com",
                    "Sophie", "DJ Max", "Anniversaire de Paul");

            listener.handle(event);

            verify(domainEventPublisher).publish(ReservationInvitationFailedEvent.ROUTING_KEY, event);
        }
    }
}
