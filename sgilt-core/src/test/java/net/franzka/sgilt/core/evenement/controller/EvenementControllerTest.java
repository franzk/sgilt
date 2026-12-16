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
import net.franzka.sgilt.core.evenement.service.JournalEvenementService;
import net.franzka.sgilt.core.keycloak.KeycloakAdminService;
import net.franzka.sgilt.core.keycloak.KeycloakException;
import net.franzka.sgilt.core.keycloak.KeycloakProvisioningTransaction;
import net.franzka.sgilt.core.keycloak.KeycloakUserAlreadyExistsException;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.security.CurrentUserService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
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
    private PrestataireService prestataireService;

    @Mock
    private KeycloakAdminService keycloakAdminService;

    @Mock
    private KeycloakProvisioningTransaction keycloakProvisioningTransaction;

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

        private static final String EMAIL = "dj.max@exemple.fr";

        private AddExternalReservationRequest request(String email) {
            return new AddExternalReservationRequest("musique-animation", "DJ Max", email, ExternalReservationStartStatus.CONFIRMEE);
        }

        private final PrestataireService.ExternalInvitationEmail invitationEmail =
                mock(PrestataireService.ExternalInvitationEmail.class);

        // la création en base s'exécute (transaction et compensation : voir KeycloakProvisioningTransactionTest)
        private UUID givenReservationCreatedFor(AddExternalReservationRequest body) {
            UUID reservationId = UUID.randomUUID();
            when(keycloakProvisioningTransaction.createEntities(any(), any()))
                    .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(1).get());
            when(currentUserService.get()).thenReturn(utilisateur);
            when(evenementService.addExternalReservation(eventId, utilisateur, body))
                    .thenReturn(new EvenementService.ExternalReservationResult(
                            Reservation.builder().id(reservationId).build(), invitationEmail));
            return reservationId;
        }

        @Test
        void givenReservationCreated_whenAddExternalReservation_thenSendsTheInvitationAfterTheTransaction() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            givenReservationCreatedFor(body);

            controller.addExternalReservation(eventId, body);

            InOrder inOrder = inOrder(keycloakProvisioningTransaction, prestataireService);
            inOrder.verify(keycloakProvisioningTransaction).createEntities(any(), any());
            inOrder.verify(prestataireService).sendExternalInvitation(invitationEmail);
        }

        @Test
        void givenDbCreationFails_whenAddExternalReservation_thenSendsNoInvitation() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            when(keycloakProvisioningTransaction.createEntities(any(), any())).thenThrow(new RuntimeException("commit"));

            assertThatThrownBy(() -> controller.addExternalReservation(eventId, body)).isInstanceOf(RuntimeException.class);
            verify(prestataireService, never()).sendExternalInvitation(any());
        }

        @Test
        void givenNoEmail_whenAddExternalReservation_thenCreatesTheReservationWithoutKeycloakAccount() {
            AddExternalReservationRequest body = request(" ");
            UUID reservationId = givenReservationCreatedFor(body);

            ResponseEntity<AddExternalReservationResponse> response = controller.addExternalReservation(eventId, body);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody()).isEqualTo(new AddExternalReservationResponse(reservationId));
            verify(prestataireService, never()).requiresExternalOnboarding(any());
            verify(keycloakAdminService, never()).createProUserWithoutPassword(any(), any(), any());
            verify(keycloakProvisioningTransaction).createEntities(isNull(), any());
        }

        @Test
        void givenEmailOfAPrestataire_whenAddExternalReservation_thenCreatesTheReservationWithoutKeycloakAccount() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            givenReservationCreatedFor(body);

            controller.addExternalReservation(eventId, body);

            verify(keycloakAdminService, never()).createProUserWithoutPassword(any(), any(), any());
            verify(keycloakProvisioningTransaction).createEntities(isNull(), any());
        }

        @Test
        void givenUnknownEmail_whenAddExternalReservation_thenCreatesAProAccountWithoutNameUnderCompensation() {
            AddExternalReservationRequest body = request("  DJ.Max@Exemple.fr ");
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null)).thenReturn("kc-user-id");
            givenReservationCreatedFor(body);

            controller.addExternalReservation(eventId, body);

            verify(keycloakProvisioningTransaction).createEntities(eq("kc-user-id"), any());
        }

        @Test
        void givenEmailOnlyInKeycloak_whenAddExternalReservation_thenThrowsTechnicalErrorWithoutCreatingAnything() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null))
                    .thenThrow(new KeycloakUserAlreadyExistsException(EMAIL, new RuntimeException("409")));

            assertThatThrownBy(() -> controller.addExternalReservation(eventId, body))
                    .isExactlyInstanceOf(KeycloakException.class)
                    // sans cause chaînée : Spring la résoudrait vers le handler 400 de KeycloakUserAlreadyExistsException
                    .hasNoCause();
            verify(keycloakProvisioningTransaction, never()).createEntities(any(), any());
        }
    }
}
