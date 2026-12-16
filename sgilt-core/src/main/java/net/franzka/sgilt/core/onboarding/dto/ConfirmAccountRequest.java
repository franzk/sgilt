package net.franzka.sgilt.core.onboarding.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

/**
 * DTO pour la saisie d'un mot de passe pour la création d'un compte Sgilt.
 * {@code reservationId} : réservation où faire atterrir un prestataire (lien d'invitation d'un
 * prestataire externe, {@code &reservation=}) — simple indication, retenue seulement si la
 * réservation est bien la sienne.
 */
public record ConfirmAccountRequest(
        @NotBlank String setPasswordToken,
        @NotBlank String password,
        @AssertTrue boolean acceptedTerms,
        @Nullable UUID reservationId
) {}
