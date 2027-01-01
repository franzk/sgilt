package net.franzka.sgilt.core.reservation.event.reservationinvitationfailed;

import lombok.RequiredArgsConstructor;
import net.franzka.sgilt.core.notifier.DomainEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Republie sur RabbitMQ, via {@link DomainEventPublisher}, les évènements
 * {@link ReservationInvitationFailedEvent} publiés en interne par {@code ReservationService} —
 * uniquement une fois la transaction englobante commitée ({@link TransactionPhase#AFTER_COMMIT}),
 * pour ne jamais avertir d'une réservation qui n'aurait pas été enregistrée. Ne pas passer en
 * {@code fallbackExecution=true} : ça republierait même en cas de rollback.
 */
@Component
@RequiredArgsConstructor
public class ReservationInvitationFailedEventListener {

    private final DomainEventPublisher domainEventPublisher;

    /**
     * Republie l'évènement sur RabbitMQ.
     *
     * @param event l'évènement publié en interne
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ReservationInvitationFailedEvent event) {
        domainEventPublisher.publish(ReservationInvitationFailedEvent.ROUTING_KEY, event);
    }
}
