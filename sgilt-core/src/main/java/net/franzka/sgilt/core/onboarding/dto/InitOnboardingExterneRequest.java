package net.franzka.sgilt.core.onboarding.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.ExternalReservationStartStatus;

import java.time.LocalDate;

/**
 * Création d'un événement par un visiteur qui y ajoute son propre prestataire, trouvé hors Sgilt
 * (prestataire externe) : ses coordonnées, l'événement et le prestataire. Rien n'est créé avant la
 * confirmation du compte ; le prestataire est alors ajouté comme en connecté
 * ({@link AddExternalReservationRequest}).
 */
public record InitOnboardingExterneRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 255) String title,
        @Size(max = 100) String eventType,
        @Size(max = 100) String ambiance,
        @Size(max = 100) String momentCle,
        @Size(max = 2000) String description,
        LocalDate date,
        @Size(max = 100) String ville,
        @Size(max = 20) String nbInvites,
        @Size(max = 200) String lieu,
        @Size(max = 30)
        @Pattern(regexp = "^(?:[\\s\\-.()/+]*\\d){7,15}[\\s\\-.()/+]*$", message = "Numéro de téléphone invalide")
        String telephone,
        @NotBlank @Size(max = 100) String rubriqueKey,
        @NotBlank @Size(max = 120) String prestataireName,
        @Email @Size(max = 255) String prestataireEmail,
        @NotNull ExternalReservationStartStatus status
) {

    /**
     * Le prestataire externe, tel qu'il sera ajouté à l'événement à la confirmation du compte.
     *
     * @return la rubrique, le nom et l'email du prestataire, le statut de départ
     */
    public AddExternalReservationRequest toExternalReservation() {
        return new AddExternalReservationRequest(rubriqueKey, prestataireName, prestataireEmail, status);
    }
}
