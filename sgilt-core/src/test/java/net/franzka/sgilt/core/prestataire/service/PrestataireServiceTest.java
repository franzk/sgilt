package net.franzka.sgilt.core.prestataire.service;

import net.franzka.sgilt.core.jwt.domain.ActionToken;
import net.franzka.sgilt.core.jwt.domain.ActionType;
import net.franzka.sgilt.core.jwt.service.ActionLinkService;
import net.franzka.sgilt.core.jwt.service.ActionTokenService;
import net.franzka.sgilt.core.prestataire.domain.MediaType;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.prestataire.domain.PrestataireFlow;
import net.franzka.sgilt.core.prestataire.domain.PrestataireStatus;
import net.franzka.sgilt.core.prestataire.dto.*;
import net.franzka.sgilt.core.prestataire.exception.*;
import net.franzka.sgilt.core.prestataire.mailer.PrestataireMailerService;
import net.franzka.sgilt.core.prestataire.mapper.PrestataireMapper;
import net.franzka.sgilt.core.prestataire.repository.PrestataireRepository;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.service.ReservationService;
import net.franzka.sgilt.core.storage.FileStorageException;
import net.franzka.sgilt.core.storage.FileStorageService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.domain.UtilisateurStatus;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PrestataireServiceTest {

    @Mock
    private PrestataireRepository prestataireRepository;

    @Mock
    private PrestataireMapper prestataireMapper;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private ReservationService reservationService;

    @Mock
    private ActionLinkService actionLinkService;

    @Mock
    private ActionTokenService actionTokenService;

    @Mock
    private PrestataireMailerService prestataireMailerService;

    @Mock
    private UtilisateurService utilisateurService;

    @InjectMocks
    private PrestataireService prestataireService;

    private static final String SLUG = "photographe-jean";
    private static final String ACTION_URL = "https://sgilt.fr/onboarding/verify?token=abc";

    private final Utilisateur utilisateur = Utilisateur.builder()
            .id(UUID.randomUUID()).email("pro@sgilt.fr").firstName("Jean").build();

    // -------------------------------------------------------------------------
    // getBySlug
    // -------------------------------------------------------------------------

    @Nested
    class GetBySlug {

        @Test
        void givenPublishedPrestataire_whenGetBySlug_thenReturnsDto() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.PUBLISHED);
            PrestataireDetailDto dto = dummyDetailDto();
            when(prestataireRepository.findBySlugAndStatusAndDeletedAtIsNull(SLUG, PrestataireStatus.PUBLISHED))
                    .thenReturn(Optional.of(prestataire));
            when(prestataireMapper.toMetaDto(prestataire)).thenReturn(dto);

            PrestataireDetailDto result = prestataireService.getBySlug(SLUG);

            assertThat(result).isEqualTo(dto);
        }

        @Test
        void givenNoPublishedPrestataireForSlug_whenGetBySlug_thenThrowsNotFound() {
            when(prestataireRepository.findBySlugAndStatusAndDeletedAtIsNull(SLUG, PrestataireStatus.PUBLISHED))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.getBySlug(SLUG))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // ensurePublished
    // -------------------------------------------------------------------------

    @Nested
    class EnsurePublished {

        @Test
        void givenPublishedPrestataire_whenEnsurePublished_thenDoesNotThrow() {
            UUID id = UUID.randomUUID();
            when(prestataireRepository.existsByIdAndStatusAndDeletedAtIsNull(id, PrestataireStatus.PUBLISHED))
                    .thenReturn(true);

            assertThatCode(() -> prestataireService.ensurePublished(id)).doesNotThrowAnyException();
        }

        @Test
        void givenNoPublishedPrestataireForId_whenEnsurePublished_thenThrowsNotFound() {
            // la requête filtre déjà par statut PUBLISHED et deletedAt IS NULL : id inconnu,
            // non publié (DRAFT/IN_REVIEW) et soft-deleted produisent tous false ici —
            // même exception dans les 3 cas, pour ne pas exposer la distinction à l'appelant
            UUID id = UUID.randomUUID();
            when(prestataireRepository.existsByIdAndStatusAndDeletedAtIsNull(id, PrestataireStatus.PUBLISHED))
                    .thenReturn(false);

            assertThatThrownBy(() -> prestataireService.ensurePublished(id))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // getMaFiche
    // -------------------------------------------------------------------------

    @Nested
    class GetByUtilisateurOwner {

        @Test
        void givenDraftPrestataire_whenGetByUtilisateurOwner_thenReturnsDto() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            PrestataireDetailDto dto = dummyDetailDto();
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));
            when(prestataireMapper.toMetaDto(prestataire)).thenReturn(dto);

            assertThat(prestataireService.getByUtilisateurOwner(utilisateur)).isEqualTo(dto);
        }

        @Test
        void givenNoLinkedPrestataire_whenGetByUtilisateurOwner_thenThrowsNotFound() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.getByUtilisateurOwner(utilisateur))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // getByUtilisateurEmail
    // -------------------------------------------------------------------------

    @Nested
    class GetByUtilisateurEmail {

        @Test
        void givenPrestataireLinkedToEmail_whenGetByUtilisateurEmail_thenReturnsPrestataire() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findByUtilisateur_EmailAndDeletedAtIsNull(utilisateur.getEmail()))
                    .thenReturn(Optional.of(prestataire));

            assertThat(prestataireService.getByUtilisateurEmail(utilisateur.getEmail())).isEqualTo(prestataire);
        }

        @Test
        void givenNoPrestataireForEmail_whenGetByUtilisateurEmail_thenThrowsNotFound() {
            when(prestataireRepository.findByUtilisateur_EmailAndDeletedAtIsNull(utilisateur.getEmail()))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.getByUtilisateurEmail(utilisateur.getEmail()))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // submitMaFiche
    // -------------------------------------------------------------------------

    @Nested
    class SubmitMaFiche {

        @Test
        void givenDraftPrestataire_whenSubmitMaFiche_thenStatusBecomesInReview() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            prestataireService.submitMaFiche(utilisateur);

            assertThat(prestataire.getStatus()).isEqualTo(PrestataireStatus.IN_REVIEW);
            verify(prestataireRepository).save(prestataire);
        }

        @Test
        void givenInReviewPrestataire_whenSubmitMaFiche_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.IN_REVIEW);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.submitMaFiche(utilisateur))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenPublishedPrestataire_whenSubmitMaFiche_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.PUBLISHED);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.submitMaFiche(utilisateur))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // renameMaFiche
    // -------------------------------------------------------------------------

    @Nested
    class RenameMaFiche {

        @Test
        void givenGuestPrestataire_whenRenameMaFiche_thenSavesTheTrimmedName() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.GUEST);
            prestataire.setName("Fleurs Durand");
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            prestataireService.renameMaFiche(utilisateur, "  Les Fleurs de Léa  ");

            assertThat(prestataire.getName()).isEqualTo("Les Fleurs de Léa");
            assertThat(prestataire.getStatus()).isEqualTo(PrestataireStatus.GUEST);
            verify(prestataireRepository).save(prestataire);
        }

        @Test
        void givenPrestataireManagedBySgilt_whenRenameMaFiche_thenThrowsInvalidStateWithoutSaving() {
            for (PrestataireStatus status : List.of(PrestataireStatus.DRAFT, PrestataireStatus.IN_REVIEW,
                    PrestataireStatus.WAITING_FOR_CREATION_SERVICE, PrestataireStatus.PUBLISHED)) {
                Prestataire prestataire = prestataireWith(status);
                prestataire.setName("Léa Fleurs");
                when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

                assertThatThrownBy(() -> prestataireService.renameMaFiche(utilisateur, "Autre nom"))
                        .isInstanceOf(PrestataireInvalidStateException.class);
                assertThat(prestataire.getName()).isEqualTo("Léa Fleurs");
            }
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenNoPrestataire_whenRenameMaFiche_thenThrowsNotFound() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.renameMaFiche(utilisateur, "Nom"))
                    .isInstanceOf(PrestataireNotFoundException.class);
            verify(prestataireRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // search
    // -------------------------------------------------------------------------

    @Nested
    class Search {

        @Test
        void givenNoFilters_whenSearch_thenQueriesOnlyPublishedStatus() {
            when(prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED)).thenReturn(List.of());

            prestataireService.search(null, null);

            verify(prestataireRepository, atLeastOnce()).findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED);
        }

        @Test
        void givenCategoryFilter_whenSearch_thenQueriesCategoryWithPublishedStatus() {
            when(prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED)).thenReturn(List.of());
            when(prestataireRepository.findByCategoryKeyAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc("musique", PrestataireStatus.PUBLISHED))
                    .thenReturn(List.of());

            prestataireService.search("musique", null);

            verify(prestataireRepository).findByCategoryKeyAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc("musique", PrestataireStatus.PUBLISHED);
        }

        @Test
        void givenSubcatFilter_whenSearch_thenQueriesSubcatsWithPublishedStatus() {
            List<String> subcats = List.of("dj");
            when(prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED)).thenReturn(List.of());
            when(prestataireRepository.findBySubcatKeyInAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(subcats, PrestataireStatus.PUBLISHED))
                    .thenReturn(List.of());

            prestataireService.search(null, subcats);

            verify(prestataireRepository).findBySubcatKeyInAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(subcats, PrestataireStatus.PUBLISHED);
        }
    }

    // -------------------------------------------------------------------------
    // shuffleDisplayOrder
    // -------------------------------------------------------------------------

    @Nested
    class ShuffleDisplayOrder {

        @Test
        void givenScheduledRun_whenShuffleDisplayOrder_thenDelegatesToBulkRepositoryUpdate() {
            prestataireService.shuffleDisplayOrder();

            verify(prestataireRepository).shuffleDisplayOrder();
        }
    }

    // -------------------------------------------------------------------------
    // createPrestataire
    // -------------------------------------------------------------------------

    @Nested
    class CreatePrestataireCleEnMain {

        @Test
        void givenCleEnMainFlow_whenCreatePrestataire_thenStatusIsWaitingForCreationServiceAndNoMailSent() {
            ArgumentCaptor<Prestataire> captor = ArgumentCaptor.forClass(Prestataire.class);
            when(prestataireRepository.save(captor.capture())).thenAnswer(invocation -> invocation.getArgument(0));

            PrestataireService.CreationResult result = prestataireService.createPrestataireCleEnMain(
                    utilisateur, SLUG, "Jean Photographe", "services", "photographe");

            assertThat(captor.getValue().getStatus()).isEqualTo(PrestataireStatus.WAITING_FOR_CREATION_SERVICE);
            assertThat(captor.getValue().getFlow()).isEqualTo(PrestataireFlow.CREATION_CLE_EN_MAIN);
            assertThat(result.onboardingEmail()).isNull();
            verifyNoInteractions(prestataireMailerService);
        }
    }

    @Nested
    class CreatePrestataireAutonome {

        @Test
        void givenAutonomeFlow_whenCreatePrestataire_thenStatusIsDraftAndOnboardingMailPreparedButNotSent() {
            ArgumentCaptor<Prestataire> captor = ArgumentCaptor.forClass(Prestataire.class);
            when(prestataireRepository.save(captor.capture())).thenAnswer(invocation -> invocation.getArgument(0));
            when(actionLinkService.createLink(ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", utilisateur.getEmail())))
                    .thenReturn(ACTION_URL);

            PrestataireService.CreationResult result = prestataireService.createPrestataireAutonome(
                    utilisateur, SLUG, "Jean Photographe", "services", "photographe");

            assertThat(captor.getValue().getStatus()).isEqualTo(PrestataireStatus.DRAFT);
            assertThat(captor.getValue().getFlow()).isEqualTo(PrestataireFlow.CREATION_AUTONOME);
            assertThat(result.onboardingEmail())
                    .isEqualTo(new PrestataireService.OnboardingEmail(utilisateur.getEmail(), "Jean", ACTION_URL));
            verifyNoInteractions(prestataireMailerService);
        }
    }

    // -------------------------------------------------------------------------
    // sendOnboardingEmail
    // -------------------------------------------------------------------------

    @Nested
    class SendOnboardingEmail {

        private final PrestataireService.OnboardingEmail onboardingEmail =
                new PrestataireService.OnboardingEmail("pro@sgilt.fr", "Jean", ACTION_URL);

        @Test
        void givenNoOnboardingEmail_whenSendOnboardingEmail_thenSendsNothingAndReturnsTrue() {
            assertThat(prestataireService.sendOnboardingEmail(null)).isTrue();
            verifyNoInteractions(prestataireMailerService);
        }

        @Test
        void givenOnboardingEmail_whenSendOnboardingEmail_thenSendsItAndReturnsTrue() {
            when(prestataireMailerService.sendPrestataireOnboardingEmail("pro@sgilt.fr", "Jean", ACTION_URL))
                    .thenReturn(true);

            assertThat(prestataireService.sendOnboardingEmail(onboardingEmail)).isTrue();
        }

        @Test
        void givenMailerFailure_whenSendOnboardingEmail_thenReturnsFalse() {
            when(prestataireMailerService.sendPrestataireOnboardingEmail("pro@sgilt.fr", "Jean", ACTION_URL))
                    .thenReturn(false);

            assertThat(prestataireService.sendOnboardingEmail(onboardingEmail)).isFalse();
        }
    }

    // -------------------------------------------------------------------------
    // publish
    // -------------------------------------------------------------------------

    @Nested
    class Publish {

        @Test
        void givenInReviewPrestataire_whenPublish_thenStatusBecomesPublishedAndSendsPublishedEmail() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.IN_REVIEW, PrestataireFlow.CREATION_AUTONOME);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));
            when(prestataireMailerService.sendPrestatairePublishedEmail(utilisateur.getEmail(), "Jean", SLUG))
                    .thenReturn(true);

            boolean delivered = prestataireService.publish(prestataire.getId());

            assertThat(prestataire.getStatus()).isEqualTo(PrestataireStatus.PUBLISHED);
            assertThat(delivered).isTrue();
            verify(prestataireRepository).save(prestataire);
            verify(prestataireMailerService, never()).sendPrestatairePageReadyEmail(any(), any(), any(), any());
        }

        @Test
        void givenWaitingForCreationServicePrestataire_whenPublish_thenStatusBecomesPublishedAndSendsPageReadyEmail() {
            Prestataire prestataire = prestataireWith(
                    PrestataireStatus.WAITING_FOR_CREATION_SERVICE, PrestataireFlow.CREATION_CLE_EN_MAIN);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));
            when(actionLinkService.createLink(ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", utilisateur.getEmail())))
                    .thenReturn(ACTION_URL);
            when(prestataireMailerService.sendPrestatairePageReadyEmail(utilisateur.getEmail(), "Jean", ACTION_URL, SLUG))
                    .thenReturn(true);

            boolean delivered = prestataireService.publish(prestataire.getId());

            assertThat(prestataire.getStatus()).isEqualTo(PrestataireStatus.PUBLISHED);
            assertThat(delivered).isTrue();
            verify(prestataireRepository).save(prestataire);
            verify(prestataireMailerService, never()).sendPrestatairePublishedEmail(any(), any(), any());
        }

        @Test
        void givenMailerFailure_whenPublish_thenNotificationDeliveredIsFalse() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.IN_REVIEW, PrestataireFlow.CREATION_AUTONOME);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));
            when(prestataireMailerService.sendPrestatairePublishedEmail(utilisateur.getEmail(), "Jean", SLUG))
                    .thenReturn(false);

            boolean delivered = prestataireService.publish(prestataire.getId());

            assertThat(delivered).isFalse();
        }

        @Test
        void givenDraftPrestataire_whenPublish_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.publish(prestataire.getId()))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenPublishedPrestataire_whenPublish_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.PUBLISHED);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.publish(prestataire.getId()))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // relaunchOnboarding
    // -------------------------------------------------------------------------

    @Nested
    class RelaunchOnboarding {

        // un lien d'activation en attente pour le prestataire, reconstruit à l'identique
        private void givenPendingLink() {
            ActionToken token = ActionToken.builder().id(UUID.randomUUID()).build();
            when(actionTokenService.findPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, utilisateur.getEmail())).thenReturn(token);
            when(actionLinkService.rebuildLink(token)).thenReturn(ACTION_URL);
        }

        @Test
        void givenAutonomeFlow_whenRelaunchOnboarding_thenSendsOnboardingEmailWithTheRebuiltLink() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT, PrestataireFlow.CREATION_AUTONOME);
            givenPendingLink();
            when(prestataireMailerService.sendPrestataireOnboardingEmail(utilisateur.getEmail(), "Jean", ACTION_URL))
                    .thenReturn(true);

            boolean delivered = prestataireService.relaunchOnboarding(prestataire);

            assertThat(delivered).isTrue();
            verify(prestataireMailerService, never()).sendPrestatairePageReadyEmail(any(), any(), any(), any());
        }

        @Test
        void givenCleEnMainFlow_whenRelaunchOnboarding_thenSendsPageReadyEmailWithTheRebuiltLink() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.PUBLISHED, PrestataireFlow.CREATION_CLE_EN_MAIN);
            givenPendingLink();
            when(prestataireMailerService.sendPrestatairePageReadyEmail(utilisateur.getEmail(), "Jean", ACTION_URL, SLUG))
                    .thenReturn(true);

            boolean delivered = prestataireService.relaunchOnboarding(prestataire);

            assertThat(delivered).isTrue();
            verify(prestataireMailerService, never()).sendPrestataireOnboardingEmail(any(), any(), any());
        }
    }

    // -------------------------------------------------------------------------
    // sendBackToReview
    // -------------------------------------------------------------------------

    @Nested
    class SendBackToReview {

        @Test
        void givenPublishedPrestataire_whenSendBackToReview_thenStatusBecomesInReview() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.PUBLISHED);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            prestataireService.sendBackToReview(prestataire.getId());

            assertThat(prestataire.getStatus()).isEqualTo(PrestataireStatus.IN_REVIEW);
            verify(prestataireRepository).save(prestataire);
        }

        @Test
        void givenDraftPrestataire_whenSendBackToReview_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.sendBackToReview(prestataire.getId()))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenInReviewPrestataire_whenSendBackToReview_thenThrowsInvalidState() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.IN_REVIEW);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.sendBackToReview(prestataire.getId()))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verify(prestataireRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // getAllForAdmin
    // -------------------------------------------------------------------------

    @Nested
    class GetConfirmedPrestataires {

        @Test
        void givenConfirmedPrestatairesWithMixedStatuses_whenGetConfirmedPrestataires_thenReturnsAllRegardlessOfStatus() {
            Prestataire draft = prestataireWith(PrestataireStatus.DRAFT);
            Prestataire published = prestataireWith(PrestataireStatus.PUBLISHED);
            PrestataireAdminListItemDto draftDto = new PrestataireAdminListItemDto(
                    draft.getId(), "Jean", SLUG, PrestataireStatus.DRAFT, "pro@sgilt.fr", "photo", "photographe", emptyCounts());
            PrestataireAdminListItemDto publishedDto = new PrestataireAdminListItemDto(
                    published.getId(), "Jean", SLUG, PrestataireStatus.PUBLISHED, "pro@sgilt.fr", "photo", "photographe", emptyCounts());
            when(prestataireRepository.findConfirmedByDeletedAtIsNull()).thenReturn(List.of(draft, published));
            when(reservationService.getStatusCountsByPrestataire(any())).thenReturn(Map.of());
            when(prestataireMapper.toAdminListItemDto(eq(draft), any())).thenReturn(draftDto);
            when(prestataireMapper.toAdminListItemDto(eq(published), any())).thenReturn(publishedDto);

            List<PrestataireAdminListItemDto> result = prestataireService.getConfirmedPrestataires();

            assertThat(result).containsExactly(draftDto, publishedDto);
        }

        @Test
        void givenPrestataireWithReservations_whenGetConfirmedPrestataires_thenBuildsCountsFromReservationService() {
            Prestataire published = prestataireWith(PrestataireStatus.PUBLISHED);
            when(prestataireRepository.findConfirmedByDeletedAtIsNull()).thenReturn(List.of(published));
            when(reservationService.getStatusCountsByPrestataire(published.getId())).thenReturn(Map.of(
                    ReservationStatus.NEW, 2,
                    ReservationStatus.IN_DISCUSSION, 1
            ));
            ArgumentCaptor<PrestataireReservationCountsDto> countsCaptor =
                    ArgumentCaptor.forClass(PrestataireReservationCountsDto.class);
            when(prestataireMapper.toAdminListItemDto(eq(published), countsCaptor.capture()))
                    .thenReturn(new PrestataireAdminListItemDto(
                            published.getId(), "Jean", SLUG, PrestataireStatus.PUBLISHED, "pro@sgilt.fr",
                            "photo", "photographe", emptyCounts()));

            prestataireService.getConfirmedPrestataires();

            assertThat(countsCaptor.getValue().nouvelleCount()).isEqualTo(2);
            assertThat(countsCaptor.getValue().inDiscussionCount()).isEqualTo(1);
            assertThat(countsCaptor.getValue().confirmedCount()).isZero();
        }
    }

    // -------------------------------------------------------------------------
    // getEntityByUtilisateurOwner
    // -------------------------------------------------------------------------

    @Nested
    class GetEntityByUtilisateurOwner {

        @Test
        void givenLinkedPrestataire_whenGetEntityByUtilisateurOwner_thenReturnsEntity() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            assertThat(prestataireService.getEntityByUtilisateurOwner(utilisateur)).isEqualTo(prestataire);
        }

        @Test
        void givenNoLinkedPrestataire_whenGetEntityByUtilisateurOwner_thenThrowsNotFound() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.getEntityByUtilisateurOwner(utilisateur))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // update
    // -------------------------------------------------------------------------

    @Nested
    class Update {

        private final PrestataireUpdateDto patch = new PrestataireUpdateDto(
                "Nouveau nom", null, null, null, null, null, null, null, null, null, null, null);

        @Test
        void givenOwner_whenUpdate_thenMapsPatchAndSaves() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            prestataireService.update(prestataire.getId(), patch, utilisateur);

            verify(prestataireMapper).updatePrestataire(prestataire, patch);
            verify(prestataireRepository).save(prestataire);
        }

        @Test
        void givenSoftDeletedPrestataire_whenUpdate_thenThrowsNotFound() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            prestataire.setDeletedAt(java.time.Instant.now());
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.update(prestataire.getId(), patch, utilisateur))
                    .isInstanceOf(PrestataireNotFoundException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenNotOwner_whenUpdate_thenThrowsForbidden() {
            Utilisateur other = Utilisateur.builder().id(UUID.randomUUID()).email("autre@sgilt.fr").build();
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findById(prestataire.getId())).thenReturn(Optional.of(prestataire));

            assertThatThrownBy(() -> prestataireService.update(prestataire.getId(), patch, other))
                    .isInstanceOf(PrestataireForbiddenException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenPrestataireWithoutUtilisateur_whenUpdate_thenThrowsForbidden() {
            Prestataire libre = Prestataire.builder().id(UUID.randomUUID()).status(PrestataireStatus.GUEST).build();
            when(prestataireRepository.findById(libre.getId())).thenReturn(Optional.of(libre));

            assertThatThrownBy(() -> prestataireService.update(libre.getId(), patch, utilisateur))
                    .isInstanceOf(PrestataireForbiddenException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenGuestOwner_whenUpdate_thenThrowsInvalidStateWithoutSaving() {
            Prestataire guest = prestataireWith(PrestataireStatus.GUEST);
            when(prestataireRepository.findById(guest.getId())).thenReturn(Optional.of(guest));

            assertThatThrownBy(() -> prestataireService.update(guest.getId(), patch, utilisateur))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            verifyNoInteractions(prestataireMapper);
            verify(prestataireRepository, never()).save(any());
        }
    }

    // -------------------------------------------------------------------------
    // countUsingSubcategory
    // -------------------------------------------------------------------------

    @Nested
    class CountUsingSubcategory {

        @Test
        void givenPrestatairesInSubcategory_whenCountUsingSubcategory_thenReturnsRepositoryCount() {
            when(prestataireRepository.countBySubcatKey("dj")).thenReturn(2L);

            assertThat(prestataireService.countUsingSubcategory("dj")).isEqualTo(2L);
        }
    }

    // -------------------------------------------------------------------------
    // existsBySlug
    // -------------------------------------------------------------------------

    @Nested
    class ExistsBySlug {

        @Test
        void givenExistingSlug_whenExistsBySlug_thenReturnsTrue() {
            when(prestataireRepository.existsBySlug(SLUG)).thenReturn(true);

            assertThat(prestataireService.existsBySlug(SLUG)).isTrue();
        }

        @Test
        void givenUnknownSlug_whenExistsBySlug_thenReturnsFalse() {
            when(prestataireRepository.existsBySlug(SLUG)).thenReturn(false);

            assertThat(prestataireService.existsBySlug(SLUG)).isFalse();
        }
    }

    // -------------------------------------------------------------------------
    // getSlugByUtilisateur
    // -------------------------------------------------------------------------

    @Nested
    class GetSlugByUtilisateur {

        @Test
        void givenLinkedPrestataire_whenGetSlugByUtilisateur_thenReturnsSlug() {
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));

            assertThat(prestataireService.getSlugByUtilisateur(utilisateur)).isEqualTo(SLUG);
        }

        @Test
        void givenNoLinkedPrestataire_whenGetSlugByUtilisateur_thenReturnsNull() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.empty());

            assertThat(prestataireService.getSlugByUtilisateur(utilisateur)).isNull();
        }
    }

    // -------------------------------------------------------------------------
    // linkBootstrapUtilisateur
    // -------------------------------------------------------------------------

    @Nested
    class LinkBootstrapUtilisateur {

        @Test
        void givenPrestataireLinkedToDifferentUtilisateur_whenLinkBootstrapUtilisateur_thenRelinksAndSaves() {
            Utilisateur ancien = Utilisateur.builder().id(UUID.randomUUID()).email("ancien@sgilt.fr").build();
            Prestataire prestataire = Prestataire.builder().id(UUID.randomUUID()).utilisateur(ancien).slug(SLUG).build();
            when(prestataireRepository.findBySlugAndDeletedAtIsNull(SLUG)).thenReturn(Optional.of(prestataire));

            prestataireService.linkBootstrapUtilisateur(SLUG, utilisateur);

            assertThat(prestataire.getUtilisateur()).isEqualTo(utilisateur);
            verify(prestataireRepository).save(prestataire);
        }

        @Test
        void givenPrestataireAlreadyLinkedToUtilisateur_whenLinkBootstrapUtilisateur_thenDoesNothing() {
            Prestataire prestataire = Prestataire.builder().id(UUID.randomUUID()).utilisateur(utilisateur).slug(SLUG).build();
            when(prestataireRepository.findBySlugAndDeletedAtIsNull(SLUG)).thenReturn(Optional.of(prestataire));

            prestataireService.linkBootstrapUtilisateur(SLUG, utilisateur);

            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenGuest_whenLinkBootstrapUtilisateur_thenThrowsInvalidStateWithoutLinking() {
            Prestataire libre = Prestataire.builder().id(UUID.randomUUID()).slug(SLUG).status(PrestataireStatus.GUEST).build();
            when(prestataireRepository.findBySlugAndDeletedAtIsNull(SLUG)).thenReturn(Optional.of(libre));

            assertThatThrownBy(() -> prestataireService.linkBootstrapUtilisateur(SLUG, utilisateur))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            assertThat(libre.getUtilisateur()).isNull();
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenUnknownSlug_whenLinkBootstrapUtilisateur_thenThrowsNotFound() {
            when(prestataireRepository.findBySlugAndDeletedAtIsNull(SLUG)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> prestataireService.linkBootstrapUtilisateur(SLUG, utilisateur))
                    .isInstanceOf(PrestataireNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // uploadMedia
    // -------------------------------------------------------------------------

    @Nested
    class UploadMedia {

        private final MockMultipartFile file =
                new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});

        @Test
        void givenValidFile_whenUploadMedia_thenReturnsStorageKey() throws IOException {
            when(fileStorageService.upload(file, "uploads")).thenReturn("uploads/abc.jpg");

            var result = prestataireService.uploadMedia(utilisateur, file);

            assertThat(result.key()).isEqualTo("uploads/abc.jpg");
        }

        @Test
        void givenStorageFailure_whenUploadMedia_thenThrowsFileStorageException() throws IOException {
            when(fileStorageService.upload(file, "uploads")).thenThrow(new IOException("disk full"));

            assertThatThrownBy(() -> prestataireService.uploadMedia(utilisateur, file))
                    .isInstanceOf(FileStorageException.class);
        }
    }

    // -------------------------------------------------------------------------
    // updateMedias
    // -------------------------------------------------------------------------

    @Nested
    class UpdateMedias {

        @Test
        void givenHeroImageAtPositionZero_whenUpdateMedias_thenSavesAndReturnsDto() {
            List<MediaDto> medias = List.of(
                    new MediaDto(MediaType.IMAGE, "img1.jpg", 0),
                    new MediaDto(MediaType.YOUTUBE, "abc123", 1));
            Prestataire prestataire = prestataireWith(PrestataireStatus.DRAFT);
            PrestataireDetailDto dto = dummyDetailDto();
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(prestataire));
            when(prestataireRepository.save(prestataire)).thenReturn(prestataire);
            when(prestataireMapper.toMetaDto(prestataire)).thenReturn(dto);

            PrestataireDetailDto result = prestataireService.updateMedias(utilisateur, medias);

            assertThat(result).isEqualTo(dto);
            assertThat(prestataire.getMedias()).contains("img1.jpg").contains("abc123");
        }

        @Test
        void givenNoImageAtPositionZero_whenUpdateMedias_thenThrowsMediasInvalid() {
            List<MediaDto> medias = List.of(new MediaDto(MediaType.YOUTUBE, "abc123", 0));

            assertThatThrownBy(() -> prestataireService.updateMedias(utilisateur, medias))
                    .isInstanceOf(MediasInvalidException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenGuest_whenUpdateMedias_thenThrowsInvalidStateWithoutSaving() {
            List<MediaDto> medias = List.of(new MediaDto(MediaType.IMAGE, "img1.jpg", 0));
            Prestataire guest = prestataireWith(PrestataireStatus.GUEST);
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.of(guest));

            assertThatThrownBy(() -> prestataireService.updateMedias(utilisateur, medias))
                    .isInstanceOf(PrestataireInvalidStateException.class);
            assertThat(guest.getMedias()).isNull();
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenEmptyMediaList_whenUpdateMedias_thenThrowsMediasInvalid() {
            assertThatThrownBy(() -> prestataireService.updateMedias(utilisateur, List.of()))
                    .isInstanceOf(MediasInvalidException.class);
        }
    }

    // -------------------------------------------------------------------------
    // Application de contenu généré (replace/append)
    // -------------------------------------------------------------------------

    @Nested
    class ContentApplication {

        private Prestataire prestataire;
        private PrestataireDetailDto dto;

        @BeforeEach
        void setUp() {
            prestataire = prestataireWith(PrestataireStatus.DRAFT);
            dto = dummyDetailDto();
            lenient().when(prestataireRepository.save(prestataire)).thenReturn(prestataire);
            lenient().when(prestataireMapper.toMetaDto(prestataire)).thenReturn(dto);
        }

        @Test
        void givenBaseline_whenReplaceBaseline_thenSetsFieldAndSaves() {
            assertThat(prestataireService.replaceBaseline(prestataire, "Nouvelle baseline")).isEqualTo(dto);
            assertThat(prestataire.getBaseline()).isEqualTo("Nouvelle baseline");
        }

        @Test
        void givenShortDescription_whenReplaceShortDescription_thenSetsFieldAndSaves() {
            assertThat(prestataireService.replaceShortDescription(prestataire, "Résumé")).isEqualTo(dto);
            assertThat(prestataire.getShortDescription()).isEqualTo("Résumé");
        }

        @Test
        void givenIdentity_whenReplaceIdentity_thenSerializesAndSaves() {
            IdentityDto identity = new IdentityDto("Citation", "Bio");
            assertThat(prestataireService.replaceIdentity(prestataire, identity)).isEqualTo(dto);
            assertThat(prestataire.getIdentity()).contains("Citation").contains("Bio");
        }

        @Test
        void givenBudget_whenReplaceBudget_thenSerializesAndSaves() {
            assertThat(prestataireService.replaceBudget(prestataire, "500-1000€")).isEqualTo(dto);
            assertThat(prestataire.getBudget()).contains("500-1000");
        }

        @Test
        void givenOfferings_whenReplaceOfferings_thenSerializesAndSaves() {
            assertThat(prestataireService.replaceOfferings(prestataire, List.of("Offre A"))).isEqualTo(dto);
            assertThat(prestataire.getOfferings()).contains("Offre A");
        }

        @Test
        void givenExistingOfferings_whenAppendOfferings_thenConcatenatesToExisting() {
            prestataire.setOfferings("[\"Offre A\"]");
            assertThat(prestataireService.appendOfferings(prestataire, List.of("Offre B"))).isEqualTo(dto);
            assertThat(prestataire.getOfferings()).contains("Offre A").contains("Offre B");
        }

        @Test
        void givenNoExistingOfferings_whenAppendOfferings_thenListContainsOnlyAppended() {
            prestataire.setOfferings(null);
            assertThat(prestataireService.appendOfferings(prestataire, List.of("Offre B"))).isEqualTo(dto);
            assertThat(prestataire.getOfferings()).contains("Offre B");
        }

        @Test
        void givenTestimonials_whenReplaceTestimonials_thenSerializesAndSaves() {
            List<TestimonialDto> testimonials = List.of(new TestimonialDto("Marie", "Super prestataire"));
            assertThat(prestataireService.replaceTestimonials(prestataire, testimonials)).isEqualTo(dto);
            assertThat(prestataire.getTestimonials()).contains("Marie");
        }

        @Test
        void givenExistingTestimonials_whenAppendTestimonials_thenConcatenatesToExisting() {
            prestataire.setTestimonials("[{\"author\":\"Marie\",\"text\":\"Top\"}]");
            List<TestimonialDto> toAppend = List.of(new TestimonialDto("Paul", "Génial"));

            assertThat(prestataireService.appendTestimonials(prestataire, toAppend)).isEqualTo(dto);
            assertThat(prestataire.getTestimonials()).contains("Marie").contains("Paul");
        }

        @Test
        void givenDetails_whenReplaceDetails_thenSerializesAndSaves() {
            List<DetailDto> details = List.of(new DetailDto("Contenu", null));
            assertThat(prestataireService.replaceDetails(prestataire, details)).isEqualTo(dto);
            assertThat(prestataire.getDetails()).contains("Contenu");
        }

        @Test
        void givenExistingDetails_whenAppendDetails_thenConcatenatesToExisting() {
            prestataire.setDetails("[{\"content\":\"Existant\"}]");
            List<DetailDto> toAppend = List.of(new DetailDto("Nouveau", null));

            assertThat(prestataireService.appendDetails(prestataire, toAppend)).isEqualTo(dto);
            assertThat(prestataire.getDetails()).contains("Existant").contains("Nouveau");
        }

        @Test
        void givenFaq_whenReplaceFaq_thenSerializesAndSaves() {
            List<FaqItemDto> faq = List.of(new FaqItemDto("Question ?", "Réponse."));
            assertThat(prestataireService.replaceFaq(prestataire, faq)).isEqualTo(dto);
            assertThat(prestataire.getFaq()).contains("Question ?");
        }

        @Test
        void givenExistingFaq_whenAppendFaq_thenConcatenatesToExisting() {
            prestataire.setFaq("[{\"question\":\"Q1\",\"answer\":\"R1\"}]");
            List<FaqItemDto> toAppend = List.of(new FaqItemDto("Q2", "R2"));

            assertThat(prestataireService.appendFaq(prestataire, toAppend)).isEqualTo(dto);
            assertThat(prestataire.getFaq()).contains("Q1").contains("Q2");
        }

        @Test
        void givenCorruptedStoredJson_whenAppendOfferings_thenThrowsIllegalStateException() {
            prestataire.setOfferings("{invalide");

            assertThatThrownBy(() -> prestataireService.appendOfferings(prestataire, List.of("Offre B")))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // -------------------------------------------------------------------------
    // search — compteurs par catégorie et sous-catégorie
    // -------------------------------------------------------------------------

    @Nested
    class SearchCounts {

        @Test
        void givenPrestatairesInDifferentCategories_whenSearchWithoutFilter_thenCountsPerCategoryAndTotal() {
            Prestataire photo1 = Prestataire.builder().id(UUID.randomUUID()).categoryKey("photo").subcatKey("photographe").build();
            Prestataire photo2 = Prestataire.builder().id(UUID.randomUUID()).categoryKey("photo").subcatKey("photographe").build();
            Prestataire musique = Prestataire.builder().id(UUID.randomUUID()).categoryKey("musique").subcatKey("dj").build();
            when(prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED))
                    .thenReturn(List.of(photo1, photo2, musique));

            var result = prestataireService.search(null, null);

            assertThat(result.countsByCategory()).containsEntry("all", 3L).containsEntry("photo", 2L).containsEntry("musique", 1L);
            assertThat(result.subcatCounts()).isEmpty();
        }

        @Test
        void givenSubcatFilterMatchingPrestataires_whenSearch_thenCountsSubcatsForActiveCategory() {
            List<String> subcats = List.of("dj");
            Prestataire dj = Prestataire.builder().id(UUID.randomUUID())
                    .categoryKey("musique").subcatKey("dj").build();
            when(prestataireRepository.findByStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(PrestataireStatus.PUBLISHED)).thenReturn(List.of(dj));
            when(prestataireRepository.findBySubcatKeyInAndStatusAndDeletedAtIsNullOrderByDisplayOrderAsc(subcats, PrestataireStatus.PUBLISHED))
                    .thenReturn(List.of(dj));

            var result = prestataireService.search(null, subcats);

            assertThat(result.subcatCounts()).containsOnly(Map.entry("dj", 1L));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Prestataire prestataireWith(PrestataireStatus status) {
        return Prestataire.builder()
                .id(UUID.randomUUID())
                .utilisateur(utilisateur)
                .slug(SLUG)
                .status(status)
                .build();
    }

    private Prestataire prestataireWith(PrestataireStatus status, PrestataireFlow flow) {
        return Prestataire.builder()
                .id(UUID.randomUUID())
                .utilisateur(utilisateur)
                .slug(SLUG)
                .status(status)
                .flow(flow)
                .build();
    }

    private PrestataireReservationCountsDto emptyCounts() {
        return new PrestataireReservationCountsDto(0, 0, 0, 0, 0, 0);
    }

    private PrestataireDetailDto dummyDetailDto() {
        return new PrestataireDetailDto(
                UUID.randomUUID().toString(), "Jean Photographe", SLUG, null, null, null, null, null, "photo",
                "photographe", List.of(), List.of(), List.of(), null, null, List.of(), List.of(), List.of(),
                PrestataireStatus.PUBLISHED
        );
    }

    // -------------------------------------------------------------------------
    // requiresExternalOnboarding / designateExternalPrestataire
    // -------------------------------------------------------------------------

    @Nested
    class RequiresExternalOnboarding {

        private static final String EMAIL = "dj.max@exemple.fr";

        @Test
        void givenEmailOfAPrestataire_whenRequiresExternalOnboarding_thenFalse() {
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL))
                    .thenReturn(Optional.of(Prestataire.builder().build()));

            assertThat(prestataireService.requiresExternalOnboarding(EMAIL)).isFalse();
        }

        @Test
        void givenEmailOfAClientAccount_whenRequiresExternalOnboarding_thenThrowsUnavailable() {
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.empty());
            when(utilisateurService.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);

            assertThatThrownBy(() -> prestataireService.requiresExternalOnboarding(EMAIL))
                    .isInstanceOf(GuestEmailUnavailableException.class);
        }

        @Test
        void givenUnknownEmail_whenRequiresExternalOnboarding_thenTrue() {
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.empty());

            assertThat(prestataireService.requiresExternalOnboarding(EMAIL)).isTrue();
        }
    }

    @Nested
    class DesignateExternalPrestataire {

        private static final String EMAIL = "dj.max@exemple.fr";

        // le prestataire sauvegardé est renvoyé tel quel
        private void givenSaveReturnsItsArgument() {
            when(prestataireRepository.save(any(Prestataire.class))).thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void givenNoEmail_whenDesignateExternalPrestataire_thenCreatesAGuestWithoutUtilisateurNorInvitation() {
            givenSaveReturnsItsArgument();

            PrestataireService.ExternalDesignation designation = prestataireService.designateExternalPrestataire("DJ beau-frère", null);

            Prestataire guest = designation.prestataire();
            assertThat(guest.getStatus()).isEqualTo(PrestataireStatus.GUEST);
            assertThat(guest.getFlow()).isEqualTo(PrestataireFlow.AJOUT_ORGANISATEUR);
            assertThat(guest.getName()).isEqualTo("DJ beau-frère");
            assertThat(guest.getUtilisateur()).isNull();
            assertThat(guest.getSlug()).startsWith("guest-");
            assertThat(guest.getCategoryKey()).isNull();
            assertThat(guest.getSubcatKey()).isNull();
            assertThat(designation.invitation()).isNull();
            assertThat(designation.activated()).isFalse();
            verify(utilisateurService, never()).createInvitedUtilisateur(any(), any(), any(), any());
        }

        // prestataire publié dont le compte est dans le statut donné
        private Prestataire proWithAccount(UtilisateurStatus accountStatus) {
            Utilisateur account = Utilisateur.builder().id(UUID.randomUUID()).email(EMAIL).status(accountStatus).build();
            return Prestataire.builder().id(UUID.randomUUID()).status(PrestataireStatus.PUBLISHED)
                    .flow(PrestataireFlow.CREATION_AUTONOME).utilisateur(account).build();
        }

        @Test
        void givenEmailOfAnActivatedPrestataire_whenDesignateExternalPrestataire_thenReturnsThatPrestataireActivatedWithoutInvitation() {
            Prestataire pro = proWithAccount(UtilisateurStatus.ACTIVE);
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.of(pro));

            PrestataireService.ExternalDesignation designation = prestataireService.designateExternalPrestataire("DJ Max", EMAIL);

            assertThat(designation.prestataire()).isSameAs(pro);
            assertThat(designation.invitation()).isNull();
            assertThat(designation.activated()).isTrue();
            // un lien resté ouvert (activé via « mot de passe oublié ») n'y change rien
            verifyNoInteractions(actionTokenService);
            verify(prestataireRepository, never()).save(any());
            verify(utilisateurService, never()).createInvitedUtilisateur(any(), any(), any(), any());
            verifyNoInteractions(prestataireMailerService);
        }

        @Test
        void givenEmailOfANonActivatedPrestataire_whenDesignateExternalPrestataire_thenPreparesAReminderWithTheSameLinkRenewed() {
            Prestataire pro = proWithAccount(UtilisateurStatus.INVITED);
            ActionToken token = ActionToken.builder().id(UUID.randomUUID()).build();
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.of(pro));
            when(actionTokenService.findOptionalPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, EMAIL)).thenReturn(Optional.of(token));
            when(actionLinkService.rebuildLink(token)).thenReturn(ACTION_URL);

            PrestataireService.ExternalDesignation designation = prestataireService.designateExternalPrestataire("DJ Max", EMAIL);

            assertThat(designation.prestataire()).isSameAs(pro);
            assertThat(designation.invitation()).isEqualTo(new PrestataireService.PendingInvitation(ACTION_URL, true));
            assertThat(designation.activated()).isFalse();
            verify(actionLinkService, never()).createLink(any(), any());
            verifyNoInteractions(prestataireMailerService);
        }

        @Test
        void givenEmailOfACleEnMainPrestataireNotYetPublished_whenDesignateExternalPrestataire_thenReturnsItNotActivatedWithoutInvitation() {
            Utilisateur account = Utilisateur.builder().id(UUID.randomUUID()).email(EMAIL).status(UtilisateurStatus.INVITED).build();
            Prestataire cleEnMain = Prestataire.builder().id(UUID.randomUUID()).status(PrestataireStatus.WAITING_FOR_CREATION_SERVICE)
                    .flow(PrestataireFlow.CREATION_CLE_EN_MAIN).utilisateur(account).build();
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.of(cleEnMain));
            when(actionTokenService.findOptionalPendingByEmail(ActionType.PRESTATAIRE_ONBOARDING, EMAIL)).thenReturn(Optional.empty());

            PrestataireService.ExternalDesignation designation = prestataireService.designateExternalPrestataire("DJ Max", EMAIL);

            assertThat(designation.prestataire()).isSameAs(cleEnMain);
            assertThat(designation.invitation()).isNull();
            assertThat(designation.activated()).isFalse();
        }

        @Test
        void givenEmailOfAClientAccount_whenDesignateExternalPrestataire_thenThrowsUnavailable() {
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.empty());
            when(utilisateurService.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);

            assertThatThrownBy(() -> prestataireService.designateExternalPrestataire("DJ Max", EMAIL))
                    .isInstanceOf(GuestEmailUnavailableException.class);
            verify(prestataireRepository, never()).save(any());
        }

        @Test
        void givenUnknownEmail_whenDesignateExternalPrestataire_thenCreatesAGuestAndPreparesAFirstInvitation() {
            Utilisateur guestUtilisateur = Utilisateur.builder().id(UUID.randomUUID()).email(EMAIL).build();
            when(prestataireRepository.findByUtilisateur_EmailIgnoreCaseAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.empty());
            when(utilisateurService.createInvitedUtilisateur("", "", EMAIL, null)).thenReturn(guestUtilisateur);
            givenSaveReturnsItsArgument();
            when(actionLinkService.createLink(ActionType.PRESTATAIRE_ONBOARDING, Map.of("email", EMAIL))).thenReturn(ACTION_URL);

            PrestataireService.ExternalDesignation designation = prestataireService.designateExternalPrestataire("DJ Max", EMAIL);

            Prestataire guest = designation.prestataire();
            assertThat(guest.getStatus()).isEqualTo(PrestataireStatus.GUEST);
            assertThat(guest.getName()).isEqualTo("DJ Max");
            assertThat(guest.getUtilisateur()).isSameAs(guestUtilisateur);
            assertThat(designation.invitation()).isEqualTo(new PrestataireService.PendingInvitation(ACTION_URL, false));
            assertThat(designation.activated()).isFalse();
            verifyNoInteractions(prestataireMailerService);
        }
    }

    // -------------------------------------------------------------------------
    // isPrestataire
    // -------------------------------------------------------------------------

    @Nested
    class IsPrestataire {

        @Test
        void givenUtilisateurWithAPrestataire_whenIsPrestataire_thenTrue() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur))
                    .thenReturn(Optional.of(Prestataire.builder().utilisateur(utilisateur).build()));

            assertThat(prestataireService.isPrestataire(utilisateur)).isTrue();
        }

        @Test
        void givenUtilisateurWithoutPrestataire_whenIsPrestataire_thenFalse() {
            when(prestataireRepository.findByUtilisateurAndDeletedAtIsNull(utilisateur)).thenReturn(Optional.empty());

            assertThat(prestataireService.isPrestataire(utilisateur)).isFalse();
        }
    }

    // -------------------------------------------------------------------------
    // prepareExternalInvitation
    // -------------------------------------------------------------------------

    @Nested
    class PrepareExternalInvitation {

        private final UUID reservationId = UUID.randomUUID();
        private final Utilisateur organizer = Utilisateur.builder().firstName("Camille").lastName("Martin").build();
        private final Prestataire guest = Prestataire.builder().id(UUID.randomUUID()).utilisateur(utilisateur).build();
        private final LocalDate eventDate = LocalDate.of(2027, 1, 3);

        @Test
        void givenNoInvitation_whenPrepareExternalInvitation_thenReturnsNull() {
            PrestataireService.ExternalInvitationEmail result = prestataireService.prepareExternalInvitation(
                    new PrestataireService.ExternalDesignation(guest, null, false), organizer, eventDate, reservationId);

            assertThat(result).isNull();
        }

        @Test
        void givenInvitation_whenPrepareExternalInvitation_thenReturnsTheMailWithALinkToTheReservationWithoutSendingIt() {
            PrestataireService.ExternalInvitationEmail result = prestataireService.prepareExternalInvitation(
                    new PrestataireService.ExternalDesignation(
                            guest, new PrestataireService.PendingInvitation(ACTION_URL, true), false),
                    organizer, eventDate, reservationId);

            assertThat(result).isEqualTo(new PrestataireService.ExternalInvitationEmail(
                    guest.getId(), "pro@sgilt.fr", true, "Camille", "Camille Martin", eventDate,
                    ACTION_URL + "&reservation=" + reservationId));
            verifyNoInteractions(prestataireMailerService);
        }
    }

    // -------------------------------------------------------------------------
    // sendExternalInvitation
    // -------------------------------------------------------------------------

    @Nested
    class SendExternalInvitation {

        private final PrestataireService.ExternalInvitationEmail invitationEmail =
                new PrestataireService.ExternalInvitationEmail(UUID.randomUUID(), "pro@sgilt.fr", true,
                        "Camille", "Camille Martin", LocalDate.of(2027, 1, 3), ACTION_URL);

        @Test
        void givenNoInvitation_whenSendExternalInvitation_thenSendsNothing() {
            prestataireService.sendExternalInvitation(null);

            verifyNoInteractions(prestataireMailerService);
        }

        @Test
        void givenInvitation_whenSendExternalInvitation_thenSendsIt() {
            when(prestataireMailerService.sendPrestataireInvitationEmail(any(), anyBoolean(), any(), any(), any(), any()))
                    .thenReturn(true);

            prestataireService.sendExternalInvitation(invitationEmail);

            verify(prestataireMailerService).sendPrestataireInvitationEmail(
                    "pro@sgilt.fr", true, "Camille", "Camille Martin", LocalDate.of(2027, 1, 3), ACTION_URL);
        }

        @Test
        void givenUndeliveredInvitation_whenSendExternalInvitation_thenDoesNotThrow() {
            when(prestataireMailerService.sendPrestataireInvitationEmail(any(), anyBoolean(), any(), any(), any(), any()))
                    .thenReturn(false);

            assertThatCode(() -> prestataireService.sendExternalInvitation(invitationEmail)).doesNotThrowAnyException();
        }
    }
}
