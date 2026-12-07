package net.franzka.sgilt.core.prestataire.exception;

/**
 * Levée lorsqu'un organisateur ajoute un prestataire externe avec un email qui ne peut pas le
 * désigner : celui d'un compte Sgilt qui n'est pas un prestataire (client, admin), ou d'un compte
 * Keycloak sans utilisateur en base (incohérence).
 */
public class GuestEmailUnavailableException extends RuntimeException {

    /**
     * Construit l'exception pour l'email refusé.
     *
     * @param email  l'email saisi par l'organisateur
     * @param reason la raison du refus
     */
    public GuestEmailUnavailableException(String email, String reason) {
        super("L'email '" + email + "' ne peut pas désigner un prestataire externe : " + reason);
    }
}
