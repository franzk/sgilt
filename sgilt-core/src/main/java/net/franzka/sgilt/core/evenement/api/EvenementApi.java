package net.franzka.sgilt.core.evenement.api;

import net.franzka.sgilt.core.evenement.dto.EventHorairesDto;
import org.springframework.web.bind.annotation.PutMapping;
import jakarta.validation.Valid;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationResponse;
import net.franzka.sgilt.core.evenement.dto.AddReservationRequest;
import net.franzka.sgilt.core.evenement.dto.CoverSelectDto;
import net.franzka.sgilt.core.evenement.dto.CoverUrlDto;
import net.franzka.sgilt.core.evenement.dto.CreateEventRequest;
import net.franzka.sgilt.core.evenement.dto.CreateEventResponse;
import net.franzka.sgilt.core.evenement.dto.EvenementSummaryDto;
import net.franzka.sgilt.core.evenement.dto.EventDto;
import net.franzka.sgilt.core.evenement.dto.EventMetaDto;
import net.franzka.sgilt.core.evenement.dto.EventMetaPatchDto;
import net.franzka.sgilt.core.evenement.dto.JournalEvenementDto;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RequestMapping("api/v1/user/events")
public interface EvenementApi {

    @PostMapping
    ResponseEntity<CreateEventResponse> createEvent(@RequestBody @Valid CreateEventRequest body);

    @GetMapping
    ResponseEntity<List<EvenementSummaryDto>> getMyEvents();

    @GetMapping("/{eventId}")
    ResponseEntity<EventDto> getEvent(@PathVariable UUID eventId);

    @PatchMapping("/{eventId}")
    ResponseEntity<EventMetaDto> patchEvent(@PathVariable UUID eventId, @RequestBody EventMetaPatchDto patch);

    @PutMapping("/{eventId}/horaires")
    ResponseEntity<EventMetaDto> putHoraires(@PathVariable UUID eventId, @RequestBody EventHorairesDto horaires);

    @GetMapping("/{eventId}/journal")
    ResponseEntity<Page<JournalEvenementDto>> getJournal(
            @PathVariable UUID eventId,
            @RequestParam(defaultValue = "0") int page
    );

    @PatchMapping(value = "/{eventId}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<CoverUrlDto> uploadCover(
            @PathVariable UUID eventId,
            @RequestPart("file") MultipartFile file
    );

    @PatchMapping("/{eventId}/cover/select")
    ResponseEntity<CoverUrlDto> selectCover(
            @PathVariable UUID eventId,
            @RequestBody CoverSelectDto body
    );

    @PostMapping("/{eventId}/reservations")
    ResponseEntity<Void> addReservation(
            @PathVariable UUID eventId,
            @RequestBody AddReservationRequest body
    );

    @PostMapping("/{eventId}/reservations/externe")
    ResponseEntity<AddExternalReservationResponse> addExternalReservation(
            @PathVariable UUID eventId,
            @RequestBody @Valid AddExternalReservationRequest body
    );
}
