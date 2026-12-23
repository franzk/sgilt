package net.franzka.sgilt.core.prestataire.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corps de la requête PUT /prestataires/ma-fiche/name : nouveau nom d'un prestataire externe, sous
 * lequel les organisateurs le voient (même limite qu'à sa saisie par l'organisateur).
 *
 * @param name le nouveau nom
 */
public record RenameMaFicheRequest(@NotBlank @Size(max = 120) String name) {}
