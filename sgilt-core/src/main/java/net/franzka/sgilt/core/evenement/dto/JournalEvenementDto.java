package net.franzka.sgilt.core.evenement.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JournalEvenementDto(
        UUID id,
        Instant createdAt,
        List<ModificationChamp> modifications
) {}
