package net.franzka.sgilt.core.evenement.controller;

import net.franzka.sgilt.core.evenement.dto.EventHorairesDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.evenement.api.EvenementApi;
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
import org.springframework.web.multipart.MultipartFile;
import net.franzka.sgilt.core.evenement.service.EvenementService;
import net.franzka.sgilt.core.evenement.service.ExternalReservationProvisioner;
import net.franzka.sgilt.core.evenement.service.JournalEvenementService;
import net.franzka.sgilt.core.keycloak.KeycloakException;
import net.franzka.sgilt.core.prestataire.exception.GuestEmailUnavailableException;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.security.CurrentUserService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAuthority('ROLE_USER')")
public class EvenementController implements EvenementApi {

    private final EvenementService      evenementService;
    private final JournalEvenementService journalEvenementService;
    private final CurrentUserService    currentUserService;
    private final ExternalReservationProvisioner externalReservationProvisioner;

    @Override
    @Transactional
    public ResponseEntity<CreateEventResponse> createEvent(CreateEventRequest body) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("POST /events");
        return ResponseEntity.status(HttpStatus.CREATED).body(evenementService.createEvent(utilisateur, body));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<List<EvenementSummaryDto>> getMyEvents() {
        UUID userId = currentUserService.getId();
        log.info("GET /events");
        return ResponseEntity.ok(evenementService.getUserEvents(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<EventDto> getEvent(UUID eventId) {
        UUID userId = currentUserService.getId();
        log.info("GET /events/{}", eventId);
        return ResponseEntity.ok(evenementService.getEvent(eventId, userId));
    }

    @Override
    @Transactional
    public ResponseEntity<EventMetaDto> patchEvent(UUID eventId, EventMetaPatchDto patch) {
        UUID userId = currentUserService.getId();
        log.info("PATCH /events/{}", eventId);
        return ResponseEntity.ok(evenementService.patchEvent(eventId, userId, patch));
    }

    @Override
    @Transactional
    public ResponseEntity<EventMetaDto> putHoraires(UUID eventId, EventHorairesDto horaires) {
        UUID userId = currentUserService.getId();
        log.info("PUT /events/{}/horaires", eventId);
        return ResponseEntity.ok(evenementService.replaceOwnedHoraires(eventId, userId, horaires));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_PRO')")
    public ResponseEntity<Page<JournalEvenementDto>> getJournal(UUID eventId, int page) {
        UUID userId = currentUserService.getId();
        log.info("GET /events/{}/journal", eventId);
        evenementService.verifierAccesLectureJournal(eventId, userId);
        return ResponseEntity.ok(journalEvenementService.getPage(eventId, page));
    }

    @Override
    @Transactional
    public ResponseEntity<CoverUrlDto> uploadCover(UUID eventId, MultipartFile file) {
        UUID userId = currentUserService.getId();
        log.info("PATCH /events/{}/cover", eventId);
        return ResponseEntity.ok(evenementService.updateCover(eventId, userId, file));
    }

    @Override
    @Transactional
    public ResponseEntity<CoverUrlDto> selectCover(UUID eventId, CoverSelectDto body) {
        UUID userId = currentUserService.getId();
        log.info("PATCH /events/{}/cover/select", eventId);
        return ResponseEntity.ok(evenementService.selectCover(eventId, userId, body.imagePath()));
    }

    @Override
    @Transactional
    public ResponseEntity<Void> addReservation(UUID eventId, AddReservationRequest body) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("POST /events/{}/reservations", eventId);
        evenementService.addReservation(eventId, utilisateur, body.prestataireId(), body.message());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * Ajoute à l'événement un prestataire trouvé hors Sgilt : compte Keycloak pour un email inconnu,
     * prestataire et réservation dans une transaction courte, invitation après commit (voir
     * {@link ExternalReservationProvisioner}). Pas de {@code @Transactional} ici : la frontière
     * transactionnelle démarre après l'appel Keycloak.
     *
     * @param eventId l'identifiant de l'événement
     * @param body    la rubrique, le nom et l'email du prestataire, le statut de départ
     * @return 201 Created avec l'identifiant de la réservation créée
     * @throws GuestEmailUnavailableException si l'email est celui d'un compte Sgilt qui n'est pas un
     *         prestataire (409)
     * @throws KeycloakException si l'email est celui d'un compte Keycloak sans utilisateur en base :
     *         incohérence technique, pas une erreur de saisie (500)
     */
    @Override
    public ResponseEntity<AddExternalReservationResponse> addExternalReservation(UUID eventId, AddExternalReservationRequest body) {
        log.info("POST /events/{}/reservations/externe", eventId);
        Reservation reservation = externalReservationProvisioner.add(eventId, currentUserService::get, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AddExternalReservationResponse(reservation.getId()));
    }
}
