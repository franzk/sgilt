package net.franzka.sgilt.core.onboarding.event;

import lombok.RequiredArgsConstructor;
import net.franzka.sgilt.core.evenement.service.ExternalReservationProvisioner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ajoute à l'événement d'un visiteur tout juste inscrit le prestataire externe qu'il avait saisi,
 * une fois la confirmation de son compte commitée ({@link TransactionPhase#AFTER_COMMIT}) : jamais
 * pour un compte dont la création aurait échoué. Exécuté dans la même requête, avant la réponse :
 * la réservation existe quand l'organisateur arrive sur son événement. Ne pas passer en
 * {@code fallbackExecution=true} : ça ajouterait le prestataire même en cas de rollback.
 */
@Component
@RequiredArgsConstructor
public class ExternalReservationAtOnboardingEventListener {

    private final ExternalReservationProvisioner externalReservationProvisioner;

    /**
     * Ajoute le prestataire externe à l'événement, après commit (voir
     * {@link ExternalReservationProvisioner#addAtOnboarding}).
     *
     * @param event l'événement créé, son organisateur et le prestataire saisi
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ExternalReservationAtOnboardingEvent event) {
        externalReservationProvisioner.addAtOnboarding(event.eventId(), event.organizerEmail(), event.reservation());
    }
}
