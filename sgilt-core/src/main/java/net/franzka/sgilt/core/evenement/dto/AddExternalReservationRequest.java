package net.franzka.sgilt.core.evenement.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Corps de l'ajout, par l'organisateur, d'un prestataire trouvé hors Sgilt à son événement.
 *
 * @param rubriqueKey      la rubrique où ranger la réservation : une de l'événement, ou « autre »
 * @param prestataireName  le nom du prestataire, tel que saisi
 * @param prestataireEmail son email, ou {@code null} (prestataire libre, sans compte)
 * @param status           le statut de départ de la réservation
 */
public record AddExternalReservationRequest(
        @NotBlank @Size(max = 100) String rubriqueKey,
        @NotBlank @Size(max = 120) String prestataireName,
        @Email @Size(max = 255) String prestataireEmail,
        @NotNull ExternalReservationStartStatus status
) {

    /**
     * L'email du prestataire normalisé (sans espaces autour, en minuscules), ou {@code null} s'il
     * n'est pas renseigné.
     *
     * @return l'email normalisé, ou {@code null}
     */
    public String normalizedPrestataireEmail() {
        return prestataireEmail == null || prestataireEmail.isBlank()
                ? null : prestataireEmail.trim().toLowerCase(Locale.ROOT);
    }
}
