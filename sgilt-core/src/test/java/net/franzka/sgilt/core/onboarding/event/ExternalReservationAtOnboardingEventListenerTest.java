package net.franzka.sgilt.core.onboarding.event;

import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.ExternalReservationStartStatus;
import net.franzka.sgilt.core.evenement.service.ExternalReservationProvisioner;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ExternalReservationAtOnboardingEventListenerTest {

    @Mock
    private ExternalReservationProvisioner externalReservationProvisioner;

    @InjectMocks
    private ExternalReservationAtOnboardingEventListener listener;

    @Nested
    class Handle {

        @Test
        void givenEvent_whenHandle_thenAddsThePrestataireToTheNewEvent() {
            UUID eventId = UUID.randomUUID();
            AddExternalReservationRequest reservation = new AddExternalReservationRequest(
                    "musique-animation", "DJ Max", "dj@exemple.fr", ExternalReservationStartStatus.CONFIRMEE);

            listener.handle(new ExternalReservationAtOnboardingEvent(eventId, "lina@exemple.fr", reservation));

            verify(externalReservationProvisioner).addAtOnboarding(eventId, "lina@exemple.fr", reservation);
        }
    }
}
