package net.franzka.sgilt.core.admin.service;

import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.onboarding.domain.Onboarding;
import net.franzka.sgilt.core.onboarding.domain.OnboardingState;
import net.franzka.sgilt.core.onboarding.dto.InitOnboardingRequest;
import net.franzka.sgilt.core.onboarding.dto.OnboardingPendingDto;
import net.franzka.sgilt.core.onboarding.mapper.OnboardingMapper;
import net.franzka.sgilt.core.onboarding.service.OnboardingSessionService;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.exception.PrestataireInvalidStateException;
import net.franzka.sgilt.core.prestataire.dto.PrestataireOnboardingPendingDto;
import net.franzka.sgilt.core.prestataire.mapper.PrestataireMapper;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.domain.UtilisateurStatus;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOnboardingServiceTest {

    @Mock
    private ActionTokenService actionTokenService;

    @Mock
    private PrestataireService prestataireService;

    @Mock
    private PrestataireMapper prestataireMapper;

    @Mock
    private OnboardingSessionService onboardingSessionService;

    @Mock
    private OnboardingMapper onboardingMapper;

    @InjectMocks
    private AdminOnboardingService adminOnboardingService;

    private static final String EMAIL = "pro@sgilt.fr";
    private static final String FIRST_NAME = "Jean";

    private final Utilisateur utilisateur = Utilisateur.builder()
            .id(UUID.randomUUID())
            .firstName(FIRST_NAME)
            .lastName("Photographe")
            .email(EMAIL)
            .status(UtilisateurStatus.ACTIVE)
            .build();

    private final Prestataire prestataire = Prestataire.builder()
            .id(UUID.randomUUID())
            .utilisateur(utilisateur)
            .name("Jean Photographe")
            .slug("jean-photographe")
            .build();

    // -------------------------------------------------------------------------
    // listPendingOnboardings
    // -------------------------------------------------------------------------

    @Nested
    class ListPendingOnboardings {

        @Test
        void givenPendingTokens_whenListPendingOnboardings_thenReturnsDtosResolvedFromPayload() {
            ActionToken token = ActionToken.builder()
                    .id(UUID.randomUUID())
                    .type(ActionType.PRESTATAIRE_ONBOARDING)
                    .createdAt(Instant.now().minus(Duration.ofDays(1)))
                    .expiresAt(Instant.now().plus(Duration.ofDays(6)))
                    .build();
            PrestataireOnboardingPendingDto dto = new PrestataireOnboardingPendingDto(
                    prestataire.getId(), prestataire.getName(), EMAIL, token.getCreatedAt(), token.getExpiresAt(), false);
            when(actionTokenService.findAllByType(ActionType.PRESTATAIRE_ONBOARDING)).thenReturn(List.of(token));
            when(actionTokenService.readPayload(token)).thenReturn(Map.of("email", EMAIL));
            when(prestataireService.getByUtilisateurEmail(EMAIL)).thenReturn(prestataire);
            when(prestataireMapper.toOnboardingPendingDto(prestataire, token.getCreatedAt(), token.getExpiresAt()))
                    .thenReturn(dto);

            List<PrestataireOnboardingPendingDto> result = adminOnboardingService.listPendingOnboardings();

            assertThat(result).containsExactly(dto);
        }

        @Test
        void givenNoPendingTokens_whenListPendingOnboardings_thenReturnsEmptyList() {
            when(actionTokenService.findAllByType(ActionType.PRESTATAIRE_ONBOARDING)).thenReturn(List.of());

            assertThat(adminOnboardingService.listPendingOnboardings()).isEmpty();
        }
    }

    // -------------------------------------------------------------------------
    // resendOnboardingEmail
    // -------------------------------------------------------------------------

    @Nested
    class ResendOnboardingEmail {

        @Test
        void givenPendingOnboarding_whenResendOnboardingEmail_thenDelegatesTheRelaunchToPrestataireService() {
            when(prestataireService.getById(prestataire.getId())).thenReturn(prestataire);
            when(prestataireService.relaunchOnboarding(prestataire)).thenReturn(true);

            boolean result = adminOnboardingService.resendOnboardingEmail(prestataire.getId());

            assertThat(result).isTrue();
        }

        @Test
        void givenDelegateFailure_whenResendOnboardingEmail_thenReturnsFalse() {
            when(prestataireService.getById(prestataire.getId())).thenReturn(prestataire);
            when(prestataireService.relaunchOnboarding(prestataire)).thenReturn(false);

            assertThat(adminOnboardingService.resendOnboardingEmail(prestataire.getId())).isFalse();
        }

        @Test
        void givenGuestPrestataire_whenResendOnboardingEmail_thenThrowsInvalidStateWithoutRelaunching() {
            Prestataire guest = Prestataire.builder()
                    .id(UUID.randomUUID())
                    .utilisateur(utilisateur)
                    .name("DJ beau-frère")
                    .status(PrestataireStatus.GUEST)
                    .build();
            when(prestataireService.getById(guest.getId())).thenReturn(guest);

            assertThatThrownBy(() -> adminOnboardingService.resendOnboardingEmail(guest.getId()))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireService, never()).relaunchOnboarding(any());
        }
    }

    // -------------------------------------------------------------------------
    // listPendingUserOnboardings
    // -------------------------------------------------------------------------

    @Nested
    class ListPendingUserOnboardings {

        @Test
        void givenPendingSessions_whenListPendingUserOnboardings_thenReturnsMappedDtos() {
            Onboarding onboarding = Onboarding.builder()
                    .id(UUID.randomUUID())
                    .email("client@example.com")
                    .state(OnboardingState.OPEN)
                    .build();
            InitOnboardingRequest content = mock(InitOnboardingRequest.class);
            OnboardingPendingDto dto = new OnboardingPendingDto(
                    onboarding.getId(), "client@example.com", "mariage", LocalDate.of(2027, 6, 12), 1,
                    OnboardingState.OPEN, Instant.now(), Instant.now().plus(Duration.ofHours(24)));
            when(onboardingSessionService.listPending())
                    .thenReturn(List.of(new OnboardingSessionService.PendingOnboarding(onboarding, content)));
            when(onboardingMapper.toPendingDto(onboarding, content)).thenReturn(dto);

            List<OnboardingPendingDto> result = adminOnboardingService.listPendingUserOnboardings();

            assertThat(result).containsExactly(dto);
        }

        @Test
        void givenNoPendingSessions_whenListPendingUserOnboardings_thenReturnsEmptyList() {
            when(onboardingSessionService.listPending()).thenReturn(List.of());

            assertThat(adminOnboardingService.listPendingUserOnboardings()).isEmpty();
        }
    }
}
