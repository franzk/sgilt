package net.franzka.sgilt.core.onboarding.exception;

/**
 * Lien d'une session d'onboarding client annulée : le client a renvoyé une nouvelle demande avec
 * la même adresse email, qui remplace celle-ci. Aucun compte n'a été créé — le bon lien est celui
 * du dernier email reçu.
 */
public class TokenCancelledException extends RuntimeException {
    public TokenCancelledException() {
        super("Token has been cancelled by a more recent onboarding request");
    }
}
