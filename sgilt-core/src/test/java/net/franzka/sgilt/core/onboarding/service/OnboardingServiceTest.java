package net.franzka.sgilt.core.onboarding.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.DemandeInitieeDto;
import net.franzka.sgilt.core.evenement.dto.ExternalReservationStartStatus;
import net.franzka.sgilt.core.evenement.exception.RubriqueNotInEventException;
import net.franzka.sgilt.core.evenement.dto.CreateEventRequest;
import net.franzka.sgilt.core.evenement.dto.EvenementDto;
import net.franzka.sgilt.core.evenement.service.EvenementService;
import net.franzka.sgilt.core.evenement.dto.RubriqueDto;
import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.jwt.service.TokenJwtService;
import net.franzka.sgilt.core.keycloak.KeycloakAdminService;
import net.franzka.sgilt.core.onboarding.domain.Onboarding;
import net.franzka.sgilt.core.onboarding.dto.ConfirmAccountRequest;
import net.franzka.sgilt.core.onboarding.dto.ConfirmAccountResponse;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingDemandeRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingExterneRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingRequest;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingResponse;
import net.franzka.sgilt.core.onboarding.event.ExternalReservationAtOnboardingEvent;
import net.franzka.sgilt.core.onboarding.exception.InvalidTokenException;
import net.franzka.sgilt.core.onboarding.exception.TokenExpiredException;
import net.franzka.sgilt.core.onboarding.mailer.OnboardingMailerService;
import net.franzka.sgilt.core.evenement.dto.EvenementSummaryDto;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.reservation.dto.ReservationSummaryDto;
import net.franzka.sgilt.core.reservation.service.ReservationService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingServiceTest {

    private static final String    FIRSTNAME      = "Jean";
    private static final String    LASTNAME       = "Dupont";
    private static final String    EMAIL          = "jean.dupont@example.com";
    private static final UUID      PRESTATAIRE_ID = UUID.randomUUID();
    private static final String    TITLE          = "Les 40 ans de Paul";
    private static final String    EVENT_TYPE     = "anniversaire";
    private static final LocalDate DATE           = LocalDate.of(2025, 6, 15);
    private static final String    TELEPHONE      = "0612345678";
    private static final String    SP_TOKEN       = "sp.header.payload.signature";
    private static final String    KC_USER_ID     = "kc-user-id";
    private static final String    MESSAGE        = "Disponible le 15 juin ?";
    private static final List<RubriqueDto> RUBRIQUES = List.of(new RubriqueDto(
            "musique-animation", List.of(new DemandeInitieeDto(PRESTATAIRE_ID, MESSAGE))));

    @Mock private PrestataireService prestataireService;
    @Mock private OnboardingSessionService onboardingSessionService;
    @Mock private TokenJwtService setPasswordTokenJwtService;
    @Mock private OnboardingMailerService onboardingMailerService;
    @Mock private UtilisateurService utilisateurService;
    @Mock private KeycloakAdminService keycloakAdminService;
    @Mock private ActionTokenService actionTokenService;
    @Mock private EvenementService evenementService;
    @Mock private ReservationService reservationService;
    @Mock private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private OnboardingService onboardingService;

    // -------------------------------------------------------------------------
    // initOnboardingDemande
    // -------------------------------------------------------------------------

    @Nested
    class InitOnboardingDemande {

        @Test
        void givenExistingUser_whenInitOnboardingDemande_thenSendsSecurityAlertWithoutSession() {
            when(utilisateurService.existsByEmail(EMAIL)).thenReturn(true);

            InitOnboardingResponse response = onboardingService.initOnboardingDemande(buildDemande());

            assertThat(response.email()).isEqualTo(EMAIL);
            verify(onboardingMailerService).sendSecurityAlertEmail(EMAIL);
            verify(onboardingSessionService, never()).initiate(any(), any());
        }

        @Test
        void givenNewUser_whenInitOnboardingDemande_thenCancelsExistingSessionsForEmail() {
            stubHappyPath();

            onboardingService.initOnboardingDemande(buildDemande());

            verify(onboardingSessionService).cancelExistingForEmail(EMAIL);
        }

        @Test
        void givenNewUser_whenInitOnboardingDemande_thenStoresTheEventBuiltFromTheTemplate() {
            stubHappyPath();

            onboardingService.initOnboardingDemande(buildDemande());

            ArgumentCaptor<InitOnboardingRequest> captor = ArgumentCaptor.forClass(InitOnboardingRequest.class);
            verify(onboardingSessionService).initiate(eq(EMAIL), captor.capture());
            InitOnboardingRequest stored = captor.getValue();
            assertThat(stored.firstName()).isEqualTo(FIRSTNAME);
            assertThat(stored.telephone()).isEqualTo(TELEPHONE);
            assertThat(stored.evenement().eventType()).isEqualTo(EVENT_TYPE);
            assertThat(stored.evenement().date()).isEqualTo(DATE);
            assertThat(stored.evenement().rubriques()).isEqualTo(RUBRIQUES);
        }

        @Test
        void givenNewUser_whenInitOnboardingDemande_thenBuildsTheEventLikeAConnectedCreationWithTheDemande() {
            stubHappyPath();

            onboardingService.initOnboardingDemande(buildDemande());

            verify(evenementService).buildEvenement(eventToCreate());
        }

        @Test
        void givenNewUser_whenInitOnboardingDemande_thenSendsVerificationEmailWithHmacToken() {
            stubHappyPath();

            onboardingService.initOnboardingDemande(buildDemande());

            verify(onboardingMailerService).sendVerificationEmail(EMAIL, "hmac.token");
        }

        private void stubHappyPath() {
            when(utilisateurService.existsByEmail(EMAIL)).thenReturn(false);
            when(evenementService.buildEvenement(eventToCreate()))
                    .thenReturn(new EvenementDto(null, EVENT_TYPE, null, null, null, DATE, null, null, null, RUBRIQUES));
            when(onboardingSessionService.initiate(eq(EMAIL), any()))
                    .thenReturn(new OnboardingSessionService.InitiationResult(Onboarding.builder().email(EMAIL).build(), "hmac.token"));
        }

        // L'événement à créer que porte la demande (mêmes données, la demande en première demande).
        private CreateEventRequest eventToCreate() {
            return new CreateEventRequest(TITLE, EVENT_TYPE, null, null, null, DATE, null, null, null,
                    new DemandeInitieeDto(PRESTATAIRE_ID, MESSAGE));
        }

        private InitOnboardingDemandeRequest buildDemande() {
            return new InitOnboardingDemandeRequest(
                    FIRSTNAME, LASTNAME, EMAIL, PRESTATAIRE_ID, TITLE,
                    EVENT_TYPE, null, null, null, DATE,
                    null, null, null, TELEPHONE, MESSAGE);
        }
    }

    private static InitOnboardingRequest fullRequest() {
        return fullRequest(null);
    }

    private static InitOnboardingRequest fullRequest(AddExternalReservationRequest externe) {
        return new InitOnboardingRequest(FIRSTNAME, LASTNAME, EMAIL, TELEPHONE,
                new EvenementDto(null, EVENT_TYPE, null, null, null, DATE, null, null, null, RUBRIQUES), externe);
    }

    private static final AddExternalReservationRequest EXTERNE = new AddExternalReservationRequest(
            "musique-animation", "DJ Max", "dj.max@exemple.fr", ExternalReservationStartStatus.CONFIRMEE);

    // -------------------------------------------------------------------------
    // initOnboardingExterne
    // -------------------------------------------------------------------------

    @Nested
    class InitOnboardingExterne {

        private final EvenementDto built =
                new EvenementDto(null, EVENT_TYPE, null, null, null, DATE, null, null, null, RUBRIQUES);

        @Test
        void givenExistingUser_whenInitOnboardingExterne_thenSendsSecurityAlertWithoutSession() {
            when(utilisateurService.existsByEmail(EMAIL)).thenReturn(true);

            InitOnboardingResponse response = onboardingService.initOnboardingExterne(buildExterne());

            assertThat(response.email()).isEqualTo(EMAIL);
            verify(onboardingMailerService).sendSecurityAlertEmail(EMAIL);
            verify(onboardingSessionService, never()).initiate(any(), any());
        }

        @Test
        void givenNewUser_whenInitOnboardingExterne_thenStoresTheEventBuiltWithoutDemandeAndThePrestataire() {
            stubHappyPath();

            onboardingService.initOnboardingExterne(buildExterne());

            verify(evenementService).buildEvenement(
                    new CreateEventRequest(TITLE, EVENT_TYPE, null, null, null, DATE, null, null, null, null));
            ArgumentCaptor<InitOnboardingRequest> captor = ArgumentCaptor.forClass(InitOnboardingRequest.class);
            verify(onboardingSessionService).initiate(eq(EMAIL), captor.capture());
            assertThat(captor.getValue().evenement()).isEqualTo(built);
            assertThat(captor.getValue().externe()).isEqualTo(EXTERNE);
            assertThat(captor.getValue().telephone()).isEqualTo(TELEPHONE);
        }

        @Test
        void givenNewUser_whenInitOnboardingExterne_thenSendsVerificationEmailWithoutContactingThePrestataire() {
            stubHappyPath();

            onboardingService.initOnboardingExterne(buildExterne());

            verify(onboardingMailerService).sendVerificationEmail(EMAIL, "hmac.token");
            verifyNoInteractions(prestataireService);
        }

        @Test
        void givenRubriqueNotInTheEvent_whenInitOnboardingExterne_thenThrowsWithoutSession() {
            when(utilisateurService.existsByEmail(EMAIL)).thenReturn(false);
            when(evenementService.buildEvenement(any())).thenReturn(built);
            doThrow(new RubriqueNotInEventException("musique-animation"))
                    .when(evenementService).ensureRubriqueOfNewEvent(built, "musique-animation");

            assertThatExceptionOfType(RubriqueNotInEventException.class)
                    .isThrownBy(() -> onboardingService.initOnboardingExterne(buildExterne()));
            verify(onboardingSessionService, never()).initiate(any(), any());
        }

        private void stubHappyPath() {
            when(utilisateurService.existsByEmail(EMAIL)).thenReturn(false);
            when(evenementService.buildEvenement(any())).thenReturn(built);
            when(onboardingSessionService.initiate(eq(EMAIL), any()))
                    .thenReturn(new OnboardingSessionService.InitiationResult(Onboarding.builder().email(EMAIL).build(), "hmac.token"));
        }

        private InitOnboardingExterneRequest buildExterne() {
            return new InitOnboardingExterneRequest(
                    FIRSTNAME, LASTNAME, EMAIL, TITLE, EVENT_TYPE, null, null, null, DATE, null, null, null,
                    TELEPHONE, EXTERNE.rubriqueKey(), EXTERNE.prestataireName(), EXTERNE.prestataireEmail(),
                    EXTERNE.status());
        }
    }

    // -------------------------------------------------------------------------
    // confirmAccount
    // -------------------------------------------------------------------------

    @Nested
    class ConfirmAccount {

        private static final UUID CREATED_EVENT_ID = UUID.randomUUID();

        @Test
        void givenExpiredToken_whenConfirmAccount_thenThrowsTokenExpiredException() {
            when(setPasswordTokenJwtService.isExpired(SP_TOKEN)).thenReturn(true);

            assertThatExceptionOfType(TokenExpiredException.class)
                    .isThrownBy(() -> onboardingService.confirmOnboarding(buildRequest()));
        }

        @Test
        void givenExpiredToken_whenConfirmAccount_thenDoesNotExtractClaims() {
            when(setPasswordTokenJwtService.isExpired(SP_TOKEN)).thenReturn(true);

            assertThatExceptionOfType(TokenExpiredException.class)
                    .isThrownBy(() -> onboardingService.confirmOnboarding(buildRequest()));

            verify(setPasswordTokenJwtService, never()).extractClaims(any());
        }

        @Test
        void givenJwtException_whenConfirmAccount_thenThrowsInvalidTokenException() {
            when(setPasswordTokenJwtService.isExpired(SP_TOKEN)).thenReturn(false);
            when(setPasswordTokenJwtService.extractClaims(SP_TOKEN)).thenThrow(new JwtException("bad token"));

            assertThatExceptionOfType(InvalidTokenException.class)
                    .isThrownBy(() -> onboardingService.confirmOnboarding(buildRequest()));
        }

        @Test
        void givenValidToken_whenConfirmAccount_thenCreatesKeycloakUser() {
            stubValidToken(UUID.randomUUID());

            onboardingService.confirmOnboarding(buildRequest());

            verify(keycloakAdminService).createClientUser(EMAIL, FIRSTNAME, LASTNAME, "p@ssw0rd!");
        }

        @Test
        void givenValidToken_whenConfirmAccount_thenCreatesEntities() {
            UUID onboardingId = UUID.randomUUID();
            InitOnboardingRequest formData = stubValidToken(onboardingId);

            onboardingService.confirmOnboarding(buildRequest());

            verify(onboardingSessionService).createEntities(formData, EMAIL);
        }

        @Test
        void givenNoExternalPrestataire_whenConfirmAccount_thenPublishesNoEvent() {
            stubValidToken(UUID.randomUUID());

            onboardingService.confirmOnboarding(buildRequest());

            verifyNoInteractions(applicationEventPublisher);
        }

        @Test
        void givenExternalPrestataire_whenConfirmAccount_thenPublishesItsAdditionAfterCreatingTheEvent() {
            InitOnboardingRequest formData = stubValidToken(UUID.randomUUID(), EXTERNE);

            onboardingService.confirmOnboarding(buildRequest());

            InOrder inOrder = inOrder(onboardingSessionService, applicationEventPublisher);
            inOrder.verify(onboardingSessionService).createEntities(formData, EMAIL);
            inOrder.verify(applicationEventPublisher)
                    .publishEvent(new ExternalReservationAtOnboardingEvent(CREATED_EVENT_ID, EMAIL, EXTERNE));
        }

        @Test
        void givenValidToken_whenConfirmAccount_thenSendsWelcomeEmail() {
            stubValidToken(UUID.randomUUID());

            onboardingService.confirmOnboarding(buildRequest());

            verify(onboardingMailerService).sendWelcomeEmail(EMAIL);
        }

        private InitOnboardingRequest stubValidToken(UUID onboardingId) {
            return stubValidToken(onboardingId, null);
        }

        private InitOnboardingRequest stubValidToken(UUID onboardingId, AddExternalReservationRequest externe) {
            Claims claims = mock(Claims.class);
            when(claims.get("actionTokenId", String.class)).thenReturn(null);
            when(claims.get("onboardingId", String.class)).thenReturn(onboardingId.toString());
            when(claims.getSubject()).thenReturn(EMAIL);
            when(setPasswordTokenJwtService.isExpired(SP_TOKEN)).thenReturn(false);
            when(setPasswordTokenJwtService.extractClaims(SP_TOKEN)).thenReturn(claims);

            InitOnboardingRequest formData = fullRequest(externe);
            Onboarding onboarding = Onboarding.builder().id(onboardingId).email(EMAIL).build();
            when(onboardingSessionService.findById(onboardingId)).thenReturn(onboarding);
            when(onboardingSessionService.consume(onboarding)).thenReturn(formData);
            when(onboardingSessionService.createEntities(any(), any())).thenReturn(CREATED_EVENT_ID);

            return formData;
        }

        private ConfirmAccountRequest buildRequest() {
            return new ConfirmAccountRequest(SP_TOKEN, "p@ssw0rd!", true, null);
        }
    }

    // -------------------------------------------------------------------------
    // confirmAccount — repli sur le flux prestataire (claim actionTokenId)
    // -------------------------------------------------------------------------

    @Nested
    class ConfirmPrestataireOnboarding {

        @Test
        void givenActionTokenClaim_whenConfirmAccount_thenDoesNotCreateNewKeycloakUser() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);

            onboardingService.confirmOnboarding(buildRequest());

            verify(keycloakAdminService, never()).createClientUser(any(), any(), any(), any());
        }

        @Test
        void givenActionTokenClaim_whenConfirmAccount_thenDoesNotCreateOnboardingEntities() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);

            onboardingService.confirmOnboarding(buildRequest());

            verify(onboardingSessionService, never()).findById(any());
            verify(onboardingSessionService, never()).createEntities(any(), any());
        }

        @Test
        void givenActionTokenClaim_whenConfirmAccount_thenResetsPasswordOnExistingKeycloakUser() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);

            onboardingService.confirmOnboarding(buildRequest());

            verify(keycloakAdminService).getUserIdByEmail(EMAIL);
            verify(keycloakAdminService).resetPassword(KC_USER_ID, "p@ssw0rd!");
        }

        @Test
        void givenActionTokenClaim_whenConfirmAccount_thenConsumesActionTokenOnlyAfterPasswordReset() {
            ActionToken actionToken = stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);

            onboardingService.confirmOnboarding(buildRequest());

            InOrder inOrder = inOrder(keycloakAdminService, actionTokenService);
            inOrder.verify(keycloakAdminService).resetPassword(KC_USER_ID, "p@ssw0rd!");
            inOrder.verify(actionTokenService).consume(actionToken);
        }

        @Test
        void givenActionTokenClaim_whenConfirmAccount_thenReturnsMagicLoginUrlToProSpace() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);
            when(keycloakAdminService.getMagicLoginUrl(EMAIL, "/pro/page-edition")).thenReturn("https://sgilt/magic");

            ConfirmAccountResponse response = onboardingService.confirmOnboarding(buildRequest());

            assertThat(response.loginUrl()).isEqualTo("https://sgilt/magic");
        }

        @Test
        void givenPrestataireOnboardingToken_whenConfirmAccount_thenActivatesTheProAccountWithoutClientInvitationSteps() {
            ActionToken actionToken = stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);

            onboardingService.confirmOnboarding(buildRequest());

            // INVITED → ACTIVE (sans effet s'il l'était déjà), avant que le lien ne soit consommé
            InOrder inOrder = inOrder(utilisateurService, actionTokenService);
            inOrder.verify(utilisateurService).activateIfInvited(EMAIL);
            inOrder.verify(actionTokenService).consume(actionToken);
            verify(utilisateurService, never()).activateInvitedUtilisateur(any());
            verify(utilisateurService, never()).acceptCgu(any());
        }

        @Test
        void givenReservationOfThePrestataire_whenConfirmAccount_thenLandsOnThatReservation() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);
            UUID reservationId = UUID.randomUUID();
            when(reservationService.isReservationOfPrestataire(reservationId, PRESTATAIRE_ID)).thenReturn(true);

            onboardingService.confirmOnboarding(buildRequest(reservationId));

            verify(keycloakAdminService).getMagicLoginUrl(EMAIL, "/pro/reservations/" + reservationId);
        }

        @Test
        void givenReservationOfAnotherPrestataire_whenConfirmAccount_thenIgnoresItAndLandsOnTheDefaultPage() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);
            UUID reservationId = UUID.randomUUID();
            when(reservationService.isReservationOfPrestataire(reservationId, PRESTATAIRE_ID)).thenReturn(false);

            onboardingService.confirmOnboarding(buildRequest(reservationId));

            verify(keycloakAdminService).getMagicLoginUrl(EMAIL, "/pro/page-edition");
        }

        @Test
        void givenExternalPrestataireWithoutReservation_whenConfirmAccount_thenLandsOnTheProHome() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);
            when(prestataireService.getByUtilisateurEmail(EMAIL)).thenReturn(
                    Prestataire.builder().id(PRESTATAIRE_ID).status(PrestataireStatus.GUEST).build());

            onboardingService.confirmOnboarding(buildRequest());

            verify(keycloakAdminService).getMagicLoginUrl(EMAIL, "/pro");
            verify(reservationService, never()).isReservationOfPrestataire(any(), any());
        }

        @Test
        void givenExternalPrestataireWithTheReservationOfAnother_whenConfirmAccount_thenLandsOnTheProHome() {
            stubValidActionToken(ActionType.PRESTATAIRE_ONBOARDING);
            when(prestataireService.getByUtilisateurEmail(EMAIL)).thenReturn(
                    Prestataire.builder().id(PRESTATAIRE_ID).status(PrestataireStatus.GUEST).build());
            UUID reservationId = UUID.randomUUID();
            when(reservationService.isReservationOfPrestataire(reservationId, PRESTATAIRE_ID)).thenReturn(false);

            onboardingService.confirmOnboarding(buildRequest(reservationId));

            verify(keycloakAdminService).getMagicLoginUrl(EMAIL, "/pro");
        }
    }

    // -------------------------------------------------------------------------
    // confirmAccount — invitation d'un client depuis le BO (claim actionTokenId, type CLIENT_INVITATION)
    // -------------------------------------------------------------------------

    @Nested
    class ConfirmClientInvitation {

        private final UUID eventId = UUID.randomUUID();
        private final UUID reservationId = UUID.randomUUID();
        private final Utilisateur invited = Utilisateur.builder().id(UUID.randomUUID()).email(EMAIL).build();

        @Test
        void givenClientInvitationToken_whenConfirmAccount_thenResetsPasswordActivatesAndAcceptsCgu() {
            stubValidActionToken(ActionType.CLIENT_INVITATION);
            stubInvitedClient();

            onboardingService.confirmOnboarding(buildRequest());

            verify(keycloakAdminService).resetPassword(KC_USER_ID, "p@ssw0rd!");
            verify(utilisateurService).activateInvitedUtilisateur(EMAIL);
            verify(utilisateurService).acceptCgu(invited);
            verify(keycloakAdminService, never()).createClientUser(any(), any(), any(), any());
        }

        @Test
        void givenClientInvitationToken_whenConfirmAccount_thenConsumesActionTokenOnlyAfterActivation() {
            ActionToken actionToken = stubValidActionToken(ActionType.CLIENT_INVITATION);
            stubInvitedClient();

            onboardingService.confirmOnboarding(buildRequest());

            InOrder inOrder = inOrder(utilisateurService, actionTokenService);
            inOrder.verify(utilisateurService).activateInvitedUtilisateur(EMAIL);
            inOrder.verify(actionTokenService).consume(actionToken);
        }

        @Test
        void givenClientInvitationToken_whenConfirmAccount_thenReturnsMagicLoginUrlToTheReservationWithBackToEventBoard() {
            stubValidActionToken(ActionType.CLIENT_INVITATION);
            stubInvitedClient();
            String reservationPath = "/app/events/" + eventId + "/reservations/" + reservationId + "?from=invitation";
            when(keycloakAdminService.getMagicLoginUrl(EMAIL, reservationPath)).thenReturn("https://sgilt/magic");

            ConfirmAccountResponse response = onboardingService.confirmOnboarding(buildRequest());

            assertThat(response.loginUrl()).isEqualTo("https://sgilt/magic");
        }

        // client invité activable, avec son unique événement portant son unique réservation
        private void stubInvitedClient() {
            when(utilisateurService.activateInvitedUtilisateur(EMAIL)).thenReturn(invited);
            when(evenementService.getUserEvents(invited.getId())).thenReturn(List.of(
                    new EvenementSummaryDto(eventId, "Mon événement", DATE, null, null, "mariage", 1, 0)));
            when(reservationService.getReservationSummaries(eventId)).thenReturn(List.of(
                    new ReservationSummaryDto(reservationId, UUID.randomUUID(), "Le Taennel", "le-taennel", null,
                            "lieu", "salle", "lieu", "CONFIRMED", 0, false)));
        }
    }

    // JWT set-password valide portant le claim actionTokenId, et token d'action du type donné pour EMAIL
    private ActionToken stubValidActionToken(ActionType type) {
        UUID actionTokenId = UUID.randomUUID();
        Claims claims = mock(Claims.class);
        when(claims.get("actionTokenId", String.class)).thenReturn(actionTokenId.toString());
        when(setPasswordTokenJwtService.isExpired(SP_TOKEN)).thenReturn(false);
        when(setPasswordTokenJwtService.extractClaims(SP_TOKEN)).thenReturn(claims);

        ActionToken actionToken = ActionToken.builder().id(actionTokenId).type(type).build();
        when(actionTokenService.findById(actionTokenId)).thenReturn(actionToken);
        when(actionTokenService.readPayload(actionToken)).thenReturn(Map.of("email", EMAIL));
        when(keycloakAdminService.getUserIdByEmail(EMAIL)).thenReturn(KC_USER_ID);
        if (type == ActionType.PRESTATAIRE_ONBOARDING) {
            // par défaut un prestataire provisionné par le BO (pas un prestataire externe)
            lenient().when(prestataireService.getByUtilisateurEmail(EMAIL)).thenReturn(
                    Prestataire.builder().id(PRESTATAIRE_ID).status(PrestataireStatus.DRAFT).build());
        }

        return actionToken;
    }

    private ConfirmAccountRequest buildRequest() {
        return buildRequest(null);
    }

    @Nested
    class CompletePrestataireOnboardingAtLogin {

        private static final String EMAIL = "nina@sgilt.test";

        @Test
        void givenOpenOnboardingLink_whenCompleteAtLogin_thenActivatesAndClosesLink() {
            ActionToken actionToken = ActionToken.builder().id(UUID.randomUUID()).build();
            when(actionTokenService.findOptionalPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, EMAIL))
                    .thenReturn(Optional.of(actionToken));

            onboardingService.completePrestataireOnboardingAtLogin(EMAIL);

            verify(utilisateurService).activateIfInvited(EMAIL);
            verify(actionTokenService).consume(actionToken);
        }

        @Test
        void givenNoOpenOnboardingLink_whenCompleteAtLogin_thenActivatesOnly() {
            when(actionTokenService.findOptionalPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, EMAIL))
                    .thenReturn(Optional.empty());

            onboardingService.completePrestataireOnboardingAtLogin(EMAIL);

            verify(utilisateurService).activateIfInvited(EMAIL);
            verify(actionTokenService, never()).consume(any());
        }
    }

    @Nested
    class CompleteClientInvitationAtLogin {

        private static final String EMAIL = "clara@sgilt.test";

        @Test
        void givenOpenInvitationLink_whenCompleteAtLogin_thenActivatesAndClosesLink() {
            ActionToken actionToken = ActionToken.builder().id(UUID.randomUUID()).build();
            when(actionTokenService.findOptionalPendingByEmail(ActionType.CLIENT_INVITATION, EMAIL))
                    .thenReturn(Optional.of(actionToken));

            onboardingService.completeClientInvitationAtLogin(EMAIL);

            verify(utilisateurService).activateIfInvited(EMAIL);
            verify(actionTokenService).consume(actionToken);
        }

        @Test
        void givenNoOpenInvitationLink_whenCompleteAtLogin_thenActivatesOnly() {
            when(actionTokenService.findOptionalPendingByEmail(ActionType.CLIENT_INVITATION, EMAIL))
                    .thenReturn(Optional.empty());

            onboardingService.completeClientInvitationAtLogin(EMAIL);

            verify(utilisateurService).activateIfInvited(EMAIL);
            verify(actionTokenService, never()).consume(any());
        }
    }

    private ConfirmAccountRequest buildRequest(UUID reservationId) {
        return new ConfirmAccountRequest(SP_TOKEN, "p@ssw0rd!", true, reservationId);
    }
}
