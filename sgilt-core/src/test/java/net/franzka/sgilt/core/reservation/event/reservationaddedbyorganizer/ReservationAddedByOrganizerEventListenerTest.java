package net.franzka.sgilt.core.reservation.event.reservationaddedbyorganizer;

import net.franzka.sgilt.core.notifier.DomainEventPublisher;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReservationAddedByOrganizerEventListenerTest {

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private ReservationAddedByOrganizerEventListener listener;

    @Nested
    class Handle {

        @Test
        void givenEvent_whenHandle_thenDelegatesToDomainEventPublisher() {
            ReservationAddedByOrganizerEvent event = new ReservationAddedByOrganizerEvent(
                    UUID.randomUUID(), UUID.randomUUID(), "presta@example.com",
                    "Camille", "Martin", LocalDate.of(2027, 1, 3));

            listener.handle(event);

            verify(domainEventPublisher).publish(ReservationAddedByOrganizerEvent.ROUTING_KEY, event);
        }
    }
}
