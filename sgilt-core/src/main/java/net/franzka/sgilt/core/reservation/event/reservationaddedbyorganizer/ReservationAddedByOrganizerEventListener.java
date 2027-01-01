package net.franzka.sgilt.core.reservation.event.reservationaddedbyorganizer;

import lombok.RequiredArgsConstructor;
import net.franzka.sgilt.core.notifier.DomainEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Republie sur RabbitMQ, via {@link DomainEventPublisher}, les évènements
 * {@link ReservationAddedByOrganizerEvent} publiés en interne par
 * {@code ReservationService.createExternal(...)} — uniquement une fois la transaction englobante
 * commitée ({@link TransactionPhase#AFTER_COMMIT}), pour ne jamais notifier le prestataire d'un
 * ajout qui aurait échoué. Ne pas passer en {@code fallbackExecution=true} : ça republierait même
 * en cas de rollback.
 */
@Component
@RequiredArgsConstructor
public class ReservationAddedByOrganizerEventListener {

    private final DomainEventPublisher domainEventPublisher;

    /**
     * Republie l'évènement sur RabbitMQ, après commit.
     *
     * @param event l'évènement « réservation ajoutée par l'organisateur »
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ReservationAddedByOrganizerEvent event) {
        domainEventPublisher.publish(ReservationAddedByOrganizerEvent.ROUTING_KEY, event);
    }
}
