package net.franzka.sgilt.core.evenement.controller;

import net.franzka.sgilt.core.evenement.dto.EventHorairesDto;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationResponse;
import net.franzka.sgilt.core.evenement.dto.AddReservationRequest;
import net.franzka.sgilt.core.evenement.dto.ExternalReservationStartStatus;
import net.franzka.sgilt.core.evenement.dto.CoverSelectDto;
import net.franzka.sgilt.core.evenement.dto.CoverUrlDto;
import net.franzka.sgilt.core.evenement.dto.CreateEventRequest;
import net.franzka.sgilt.core.evenement.dto.CreateEventResponse;
import net.franzka.sgilt.core.evenement.dto.EvenementSummaryDto;
import net.franzka.sgilt.core.evenement.dto.EventDto;
import net.franzka.sgilt.core.evenement.dto.EventMetaDto;
import net.franzka.sgilt.core.evenement.dto.EventMetaPatchDto;
import net.franzka.sgilt.core.evenement.dto.JournalEvenementDto;
import net.franzka.sgilt.core.evenement.service.EvenementService;
import net.franzka.sgilt.core.evenement.service.ExternalReservationProvisioner;
import net.franzka.sgilt.core.evenement.service.JournalEvenementService;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.security.CurrentUserService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.time.LocalTime;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvenementControllerTest {

    @Mock
    private EvenementService evenementService;

    @Mock
    private JournalEvenementService journalEvenementService;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private ExternalReservationProvisioner externalReservationProvisioner;

    @InjectMocks
    private EvenementController controller;

    private final UUID userId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final Utilisateur utilisateur = Utilisateur.builder().id(userId).build();

    // -------------------------------------------------------------------------
    // createEvent
    // -------------------------------------------------------------------------

    @Nested
    class CreateEvent {

        @Test
        void givenCompleteEvent_whenCreateEvent_thenReturns201() {
            when(currentUserService.get()).thenReturn(utilisateur);
            CreateEventRequest body = mock(CreateEventRequest.class);
            CreateEventResponse response = new CreateEventResponse(eventId);
            when(evenementService.createEvent(utilisateur, body)).thenReturn(response);

            ResponseEntity<CreateEventResponse> result = controller.createEvent(body);

            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(result.getBody()).isEqualTo(response);
        }
    }

    // -------------------------------------------------------------------------
    // getMyEvents
    // -------------------------------------------------------------------------

    @Nested
    class GetMyEvents {

        @Test
        void givenCurrentUser_whenGetMyEvents_thenReturnsUserEvents() {
            when(currentUserService.getId()).thenReturn(userId);
            List<EvenementSummaryDto> events = List.of(mock(EvenementSummaryDto.class));
            when(evenementService.getUserEvents(userId)).thenReturn(events);

            assertThat(controller.getMyEvents().getBody()).isEqualTo(events);
        }
    }

    // -------------------------------------------------------------------------
    // getEvent
    // -------------------------------------------------------------------------

    @Nested
    class GetEvent {

        @Test
        void givenEventId_whenGetEvent_thenReturnsDetail() {
            when(currentUserService.getId()).thenReturn(userId);
            EventDto dto = mock(EventDto.class);
            when(evenementService.getEvent(eventId, userId)).thenReturn(dto);

            assertThat(controller.getEvent(eventId).getBody()).isEqualTo(dto);
        }
    }

    // -------------------------------------------------------------------------
    // patchEvent
    // -------------------------------------------------------------------------

    @Nested
    class PatchEvent {

        @Test
        void givenPatch_whenPatchEvent_thenDelegatesAndReturnsDetail() {
            when(currentUserService.getId()).thenReturn(userId);
            EventMetaPatchDto patch = new EventMetaPatchDto(null, "Lyon", null, null, null, null, null, null, null);
            EventMetaDto dto = mock(EventMetaDto.class);
            when(evenementService.patchEvent(eventId, userId, patch)).thenReturn(dto);

            assertThat(controller.patchEvent(eventId, patch).getBody()).isEqualTo(dto);
        }
    }

    // -------------------------------------------------------------------------
    // getJournal
    // -------------------------------------------------------------------------

    @Nested
    class GetJournal {

        @Test
        void givenAuthorizedAccess_whenGetJournal_thenVerifiesAccessBeforeReturningPage() {
            when(currentUserService.getId()).thenReturn(userId);
            @SuppressWarnings("unchecked")
            Page<JournalEvenementDto> page = mock(Page.class);
            when(journalEvenementService.getPage(eventId, 0)).thenReturn(page);

            ResponseEntity<Page<JournalEvenementDto>> result = controller.getJournal(eventId, 0);

            assertThat(result.getBody()).isEqualTo(page);
            verify(evenementService).verifierAccesLectureJournal(eventId, userId);
        }
    }

    // -------------------------------------------------------------------------
    // uploadCover
    // -------------------------------------------------------------------------

    @Nested
    class UploadCover {

        @Test
        void givenFile_whenUploadCover_thenReturnsCoverUrl() {
            when(currentUserService.getId()).thenReturn(userId);
            var file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});
            CoverUrlDto dto = new CoverUrlDto("uploads/photo.jpg");
            when(evenementService.updateCover(eventId, userId, file)).thenReturn(dto);

            assertThat(controller.uploadCover(eventId, file).getBody()).isEqualTo(dto);
        }
    }

    // -------------------------------------------------------------------------
    // selectCover
    // -------------------------------------------------------------------------

    @Nested
    class SelectCover {

        @Test
        void givenImagePath_whenSelectCover_thenDelegatesToService() {
            when(currentUserService.getId()).thenReturn(userId);
            CoverSelectDto body = new CoverSelectDto("bank/plage.jpg");
            CoverUrlDto dto = new CoverUrlDto("bank/plage.jpg");
            when(evenementService.selectCover(eventId, userId, "bank/plage.jpg")).thenReturn(dto);

            assertThat(controller.selectCover(eventId, body).getBody()).isEqualTo(dto);
        }
    }

    // -------------------------------------------------------------------------
    // addReservation
    // -------------------------------------------------------------------------

    @Nested
    class AddReservation {

        @Test
        void givenRequest_whenAddReservation_thenDelegatesAndReturns201() {
            when(currentUserService.get()).thenReturn(utilisateur);
            UUID prestataireId = UUID.randomUUID();
            AddReservationRequest body = new AddReservationRequest(prestataireId, "Bonjour");

            ResponseEntity<Void> result = controller.addReservation(eventId, body);

            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            verify(evenementService).addReservation(eventId, utilisateur, prestataireId, "Bonjour");
        }
    }

    // -------------------------------------------------------------------------
    // putHoraires
    // -------------------------------------------------------------------------

    @Nested
    class PutHoraires {

        @Test
        void givenHoraires_whenPutHoraires_thenReplacesThemForCurrentUser() {
            EventHorairesDto horaires = new EventHorairesDto(LocalTime.of(19, 0), null);
            EventMetaDto meta = mock(EventMetaDto.class);
            when(currentUserService.getId()).thenReturn(userId);
            when(evenementService.replaceOwnedHoraires(eventId, userId, horaires)).thenReturn(meta);

            assertThat(controller.putHoraires(eventId, horaires).getBody()).isSameAs(meta);
        }
    }

    // -------------------------------------------------------------------------
    // addExternalReservation
    // -------------------------------------------------------------------------

    @Nested
    class AddExternalReservation {

        @Test
        void givenRequest_whenAddExternalReservation_thenDelegatesToTheProvisionerAndReturnsTheReservationId() {
            AddExternalReservationRequest body = new AddExternalReservationRequest(
                    "musique-animation", "DJ Max", "dj@exemple.fr", ExternalReservationStartStatus.CONFIRMEE);
            UUID reservationId = UUID.randomUUID();
            when(externalReservationProvisioner.add(eq(eventId), any(), eq(body)))
                    .thenReturn(Reservation.builder().id(reservationId).build());

            ResponseEntity<AddExternalReservationResponse> response = controller.addExternalReservation(eventId, body);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody()).isEqualTo(new AddExternalReservationResponse(reservationId));
        }

        @Test
        void givenRequest_whenAddExternalReservation_thenResolvesTheOrganizerAsTheCurrentUser() {
            AddExternalReservationRequest body = new AddExternalReservationRequest(
                    "musique-animation", "DJ Max", null, ExternalReservationStartStatus.NOUVELLE);
            when(currentUserService.get()).thenReturn(utilisateur);
            when(externalReservationProvisioner.add(eq(eventId), any(), eq(body))).thenAnswer(invocation -> {
                assertThat(invocation.<Supplier<Utilisateur>>getArgument(1).get()).isSameAs(utilisateur);
                return Reservation.builder().id(UUID.randomUUID()).build();
            });

            controller.addExternalReservation(eventId, body);

            verify(currentUserService).get();
        }
    }
}
