package net.franzka.sgilt.core.reservation.service;

import java.time.Instant;
import java.time.Duration;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.reservation.domain.ReservationReminder;
import net.franzka.sgilt.core.reservation.domain.ReservationReminderType;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.event.ReservationEventPublisher;
import net.franzka.sgilt.core.reservation.repository.ReservationReminderRepository;
import net.franzka.sgilt.core.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static java.time.temporal.ChronoUnit.SECONDS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationReminderServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationReminderRepository reservationReminderRepository;

    @Mock
    private ReservationEventPublisher reservationEventPublisher;

    @InjectMocks
    private ReservationReminderService service;

    @Nested
    class SendContactPendingReminders {

        @Test
        void givenNewReservationNotYetReminded_whenSendContactPendingReminders_thenTracesReminderAndPublishesEvent() {
            Reservation reservation = Reservation.builder().id(UUID.randomUUID()).status(ReservationStatus.NEW).build();
            when(reservationRepository.findByStatusAndCreatedAtBefore(eq(ReservationStatus.NEW), any()))
                    .thenReturn(List.of(reservation));
            when(reservationReminderRepository.existsByReservationIdAndType(reservation.getId(), ReservationReminderType.CONTACT_PENDING))
                    .thenReturn(false);

            service.sendContactPendingReminders();

            ArgumentCaptor<ReservationReminder> captor = ArgumentCaptor.forClass(ReservationReminder.class);
            verify(reservationReminderRepository).save(captor.capture());
            assertThat(captor.getValue().getReservation()).isEqualTo(reservation);
            assertThat(captor.getValue().getType()).isEqualTo(ReservationReminderType.CONTACT_PENDING);
            assertThat(captor.getValue().getSentAt()).isNotNull();
            verify(reservationEventPublisher).publishContactReminderDue(reservation);
        }

        @Test
        void givenNewReservationAlreadyReminded_whenSendContactPendingReminders_thenSendsNothing() {
            Reservation reservation = Reservation.builder().id(UUID.randomUUID()).status(ReservationStatus.NEW).build();
            when(reservationRepository.findByStatusAndCreatedAtBefore(eq(ReservationStatus.NEW), any()))
                    .thenReturn(List.of(reservation));
            when(reservationReminderRepository.existsByReservationIdAndType(reservation.getId(), ReservationReminderType.CONTACT_PENDING))
                    .thenReturn(true);

            service.sendContactPendingReminders();

            verify(reservationReminderRepository, never()).save(any());
            verify(reservationEventPublisher, never()).publishContactReminderDue(any());
        }

        @Test
        void givenNow_whenSendContactPendingReminders_thenLooksUpReservationsCreatedMoreThanDelayAgo() {
            when(reservationRepository.findByStatusAndCreatedAtBefore(eq(ReservationStatus.NEW), any()))
                    .thenReturn(List.of());

            service.sendContactPendingReminders();

            ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
            verify(reservationRepository).findByStatusAndCreatedAtBefore(eq(ReservationStatus.NEW), captor.capture());
            assertThat(captor.getValue()).isCloseTo(
                    Instant.now().minus(Duration.ofDays(ReservationReminderService.CONTACT_PENDING_REMINDER_DELAY_DAYS)),
                    within(5, SECONDS));
        }
    }
}
