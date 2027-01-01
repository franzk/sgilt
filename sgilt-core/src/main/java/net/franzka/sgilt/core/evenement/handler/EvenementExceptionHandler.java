package net.franzka.sgilt.core.evenement.handler;

import net.franzka.sgilt.core.evenement.exception.EvenementNotAllowedException;
import net.franzka.sgilt.core.evenement.exception.EvenementNotFoundException;
import net.franzka.sgilt.core.evenement.exception.RubriqueNotInEventException;
import net.franzka.sgilt.core.storage.FileStorageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class EvenementExceptionHandler {

    /**
     * Événement introuvable → 404.
     *
     * @param ex l'exception levée
     * @return 404 No Content
     */
    @ExceptionHandler(EvenementNotFoundException.class)
    public ResponseEntity<Void> handleNotFound(EvenementNotFoundException ex) {
        return ResponseEntity.notFound().build();
    }

    /**
     * Événement trouvé mais n'appartenant pas à l'utilisateur connecté → 403.
     *
     * @param ex l'exception levée
     * @return 403 Forbidden
     */
    @ExceptionHandler(EvenementNotAllowedException.class)
    public ResponseEntity<Void> handleNotAllowed(EvenementNotAllowedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    /**
     * Rubrique qui n'est pas une rubrique de l'événement → 400.
     *
     * @param ex l'exception levée
     * @return 400 Bad Request
     */
    @ExceptionHandler(RubriqueNotInEventException.class)
    public ResponseEntity<Void> handleRubriqueNotInEvent(RubriqueNotInEventException ex) {
        return ResponseEntity.badRequest().build();
    }

    /**
     * Erreur de stockage d'image → 500.
     *
     * @param ex l'exception levée
     * @return 500 Internal Server Error
     */
    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<Void> handleFileStorage(FileStorageException ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
}
