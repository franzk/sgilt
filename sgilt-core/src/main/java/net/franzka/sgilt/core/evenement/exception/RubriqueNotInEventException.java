package net.franzka.sgilt.core.evenement.exception;

/**
 * Levée lorsqu'une réservation doit être rangée dans une rubrique que l'événement n'a pas (et qui
 * n'est pas la rubrique « autre », toujours acceptée).
 */
public class RubriqueNotInEventException extends RuntimeException {

    /**
     * Construit l'exception pour la rubrique refusée.
     *
     * @param rubriqueKey la clé de la rubrique demandée
     */
    public RubriqueNotInEventException(String rubriqueKey) {
        super("La rubrique '" + rubriqueKey + "' n'est pas une rubrique de l'événement.");
    }
}
