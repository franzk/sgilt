package net.franzka.sgilt.core.reservation.service;

import java.time.Instant;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.reservation.domain.Document;
import net.franzka.sgilt.core.reservation.domain.FeedCaller;
import net.franzka.sgilt.core.reservation.domain.Note;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.reservation.domain.ReservationFeed;
import net.franzka.sgilt.core.reservation.dto.AddNoteRequest;
import net.franzka.sgilt.core.reservation.dto.FeedItemDto;
import net.franzka.sgilt.core.reservation.event.FeedItemType;
import net.franzka.sgilt.core.reservation.event.ReservationEventPublisher;
import net.franzka.sgilt.core.reservation.exception.ReservationFeedItemNotFoundException;
import net.franzka.sgilt.core.reservation.exception.ReservationNotAllowedException;
import net.franzka.sgilt.core.reservation.exception.UploadConflictException;
import net.franzka.sgilt.core.reservation.mapper.ReservationFeedMapper;
import net.franzka.sgilt.core.reservation.repository.DocumentRepository;
import net.franzka.sgilt.core.reservation.repository.ReservationFeedRepository;
import net.franzka.sgilt.core.storage.FileStorageException;
import net.franzka.sgilt.core.storage.FileStorageService;
import net.franzka.sgilt.core.storage.FileStreamResult;
import net.franzka.sgilt.core.storage.FileTooLargeException;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationFeedServiceTest {

    @Mock
    private ReservationService reservationService;

    @Mock
    private ReservationFeedRepository feedRepository;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ReservationFeedMapper feedMapper;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private ReservationEventPublisher reservationEventPublisher;

    @InjectMocks
    private ReservationFeedService reservationFeedService;

    private final UUID reservationId = UUID.randomUUID();

    // -------------------------------------------------------------------------
    // addNote
    // -------------------------------------------------------------------------

    @Nested
    class AddNote {

        @Test
        void givenNonPersonalNoteFromPrestataire_whenAddNote_thenDelegatesPublicationAsNonPersonalNoteFromPrestataire() {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(feedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            reservationFeedService.addNote(reservationId, FeedCaller.PRESTATAIRE, null,
                    new AddNoteRequest("Titre", "Contenu", false));

            verify(reservationEventPublisher).publishFeedItemAdded(reservation, FeedCaller.PRESTATAIRE, FeedItemType.NOTE, false, 1);
        }

        @Test
        void givenNonPersonalNoteFromClient_whenAddNote_thenDelegatesPublicationAsNoteFromClient() {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur client = Utilisateur.builder().id(UUID.randomUUID()).build();
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(feedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            reservationFeedService.addNote(reservationId, FeedCaller.CLIENT, client,
                    new AddNoteRequest("Titre", "Contenu", false));

            verify(reservationEventPublisher).publishFeedItemAdded(reservation, FeedCaller.CLIENT, FeedItemType.NOTE, false, 1);
        }

        @Test
        void givenPersonalNote_whenAddNote_thenDelegatesPublicationAsPersonal() {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(feedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            reservationFeedService.addNote(reservationId, FeedCaller.PRESTATAIRE, null,
                    new AddNoteRequest("Titre", "Contenu", true));

            verify(reservationEventPublisher).publishFeedItemAdded(reservation, FeedCaller.PRESTATAIRE, FeedItemType.NOTE, true, 1);
        }
    }

    // -------------------------------------------------------------------------
    // addDocument
    // -------------------------------------------------------------------------

    @Nested
    class AddDocument {

        @Test
        void givenDocumentFromPrestataire_whenAddDocument_thenSavesItInItsUploadWithoutNotifying() throws Exception {
            UUID uploadId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(fileStorageService.uploadDocument(any(), any())).thenReturn("path/to/file");
            when(feedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            var file = new MockMultipartFile("file", "devis.pdf", "application/pdf", "contenu".getBytes());
            reservationFeedService.addDocument(reservationId, FeedCaller.PRESTATAIRE, null, file, false, uploadId);

            var captor = org.mockito.ArgumentCaptor.forClass(Document.class);
            verify(feedRepository).save(captor.capture());
            assertThat(captor.getValue().getUploadId()).isEqualTo(uploadId);
            verifyNoInteractions(reservationEventPublisher);
        }

        @Test
        void givenUploadAlreadyHoldingCallerDocuments_whenAddDocument_thenSavesWithoutConflict() throws Exception {
            UUID uploadId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Document firstDocument = Document.builder().reservation(reservation)
                    .prestataire(Prestataire.builder().build()).isPersonal(false).uploadId(uploadId).build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(firstDocument));
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(fileStorageService.uploadDocument(any(), any())).thenReturn("path/to/file");
            when(feedRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            var file = new MockMultipartFile("file", "contrat.pdf", "application/pdf", "contenu".getBytes());
            reservationFeedService.addDocument(reservationId, FeedCaller.PRESTATAIRE, null, file, false, uploadId);

            verify(feedRepository).save(any(Document.class));
        }

        @Test
        void givenUploadStartedByOtherParty_whenAddDocument_thenThrowsWithoutStoringFile() {
            UUID uploadId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Document clientDocument = Document.builder().reservation(reservation)
                    .utilisateur(Utilisateur.builder().id(UUID.randomUUID()).build()).isPersonal(false).build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(clientDocument));

            var file = new MockMultipartFile("file", "devis.pdf", "application/pdf", "contenu".getBytes());

            assertThatThrownBy(() -> reservationFeedService.addDocument(reservationId, FeedCaller.PRESTATAIRE, null, file, false, uploadId))
                    .isInstanceOf(UploadConflictException.class);
            verifyNoInteractions(fileStorageService);
            verify(feedRepository, never()).save(any());
        }

        @Test
        void givenUploadOnOtherReservation_whenAddDocument_thenThrowsUploadConflict() {
            UUID uploadId = UUID.randomUUID();
            Reservation otherReservation = Reservation.builder().id(UUID.randomUUID()).build();
            Document otherDocument = Document.builder().reservation(otherReservation)
                    .prestataire(Prestataire.builder().build()).isPersonal(false).build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(otherDocument));

            var file = new MockMultipartFile("file", "devis.pdf", "application/pdf", "contenu".getBytes());

            assertThatThrownBy(() -> reservationFeedService.addDocument(reservationId, FeedCaller.PRESTATAIRE, null, file, false, uploadId))
                    .isInstanceOf(UploadConflictException.class);
        }

        @Test
        void givenUploadWithOtherVisibility_whenAddDocument_thenThrowsUploadConflict() {
            UUID uploadId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Document sharedDocument = Document.builder().reservation(reservation)
                    .prestataire(Prestataire.builder().build()).isPersonal(false).build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(sharedDocument));

            var file = new MockMultipartFile("file", "perso.pdf", "application/pdf", "contenu".getBytes());

            assertThatThrownBy(() -> reservationFeedService.addDocument(reservationId, FeedCaller.PRESTATAIRE, null, file, true, uploadId))
                    .isInstanceOf(UploadConflictException.class);
        }
    }

    // -------------------------------------------------------------------------
    // completeUpload
    // -------------------------------------------------------------------------

    @Nested
    class CompleteUpload {

        private final UUID uploadId = UUID.randomUUID();

        @Test
        void givenSharedDocumentsInUpload_whenCompleteUpload_thenPublishesOneDocumentNotification() {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur client = Utilisateur.builder().id(UUID.randomUUID()).build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(
                    Document.builder().reservation(reservation).utilisateur(client).isPersonal(false).build(),
                    Document.builder().reservation(reservation).utilisateur(client).isPersonal(false).build()));
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);

            reservationFeedService.completeUpload(reservationId, FeedCaller.CLIENT, uploadId);

            verify(reservationEventPublisher).publishFeedItemAdded(reservation, FeedCaller.CLIENT, FeedItemType.DOCUMENT, false, 2);
        }

        @Test
        void givenOnlyDeletedOrPersonalDocumentsInUpload_whenCompleteUpload_thenPublishesNothing() {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Prestataire prestataire = Prestataire.builder().build();
            when(documentRepository.findByUploadId(uploadId)).thenReturn(List.of(
                    Document.builder().reservation(reservation).prestataire(prestataire).isPersonal(true).build(),
                    Document.builder().reservation(reservation).prestataire(prestataire).isPersonal(false)
                            .deletedAt(java.time.Instant.now()).build()));

            reservationFeedService.completeUpload(reservationId, FeedCaller.PRESTATAIRE, uploadId);

            verifyNoInteractions(reservationEventPublisher);
            verify(reservationService, never()).getReservationById(any());
        }
    }

    // -------------------------------------------------------------------------
    // getFeed
    // -------------------------------------------------------------------------

    @Nested
    class GetFeed {

        @Test
        void givenCaller_whenGetFeed_thenReturnsMappedVisibleItems() {
            Note note = Note.builder().id(UUID.randomUUID()).build();
            List<ReservationFeed> visible = List.of(note);
            List<FeedItemDto> mapped = List.of(FeedItemDto.builder().build());
            when(feedRepository.findVisible(reservationId, FeedCaller.CLIENT)).thenReturn(visible);
            when(feedMapper.toFeedItems(visible, reservationId)).thenReturn(mapped);

            assertThat(reservationFeedService.getFeed(reservationId, FeedCaller.CLIENT)).isEqualTo(mapped);
        }
    }

    // -------------------------------------------------------------------------
    // addDocument — cas particuliers
    // -------------------------------------------------------------------------

    @Nested
    class AddDocumentEdgeCases {

        @Test
        void givenFileTooLarge_whenAddDocument_thenThrowsFileTooLargeWithoutTouchingReservation() {
            var file = new MockMultipartFile("file", "gros.pdf", "application/pdf", new byte[11 * 1024 * 1024]);

            assertThatThrownBy(() -> reservationFeedService.addDocument(reservationId, FeedCaller.CLIENT, null, file, false, UUID.randomUUID()))
                    .isInstanceOf(FileTooLargeException.class);
            verify(reservationService, never()).getReservationById(any());
        }

        @Test
        void givenUploadIOException_whenAddDocument_thenThrowsFileStorageException() throws IOException {
            Reservation reservation = Reservation.builder().id(reservationId).build();
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(fileStorageService.uploadDocument(any(), any())).thenThrow(new IOException("erreur R2"));

            var file = new MockMultipartFile("file", "devis.pdf", "application/pdf", "contenu".getBytes());

            assertThatThrownBy(() -> reservationFeedService.addDocument(reservationId, FeedCaller.CLIENT, null, file, false, UUID.randomUUID()))
                    .isInstanceOf(FileStorageException.class);
        }

        @Test
        void givenNoOriginalFilename_whenAddDocument_thenFallsBackToDefaultName() throws IOException {
            // MockMultipartFile convertit un originalFilename null en "" : on mocke MultipartFile
            // directement pour simuler une vraie absence de filename dans le Content-Disposition.
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur client = Utilisateur.builder().id(UUID.randomUUID()).build();
            MultipartFile file = mock(MultipartFile.class);
            when(file.getSize()).thenReturn(7L);
            when(file.getOriginalFilename()).thenReturn(null);
            when(file.getContentType()).thenReturn("application/pdf");
            when(reservationService.getReservationById(reservationId)).thenReturn(reservation);
            when(fileStorageService.uploadDocument(any(), any())).thenReturn("path/to/file");
            when(feedMapper.toFeedItem(any(), eq(false), eq(reservationId))).thenReturn(FeedItemDto.builder().build());

            reservationFeedService.addDocument(reservationId, FeedCaller.CLIENT, client, file, false, UUID.randomUUID());

            var captor = org.mockito.ArgumentCaptor.forClass(Document.class);
            verify(feedRepository).save(captor.capture());
            assertThat(captor.getValue().getFileName()).isEqualTo("document");
        }
    }

    // -------------------------------------------------------------------------
    // streamDocument
    // -------------------------------------------------------------------------

    @Nested
    class StreamDocument {

        @Test
        void givenExistingDocumentInReservation_whenStreamDocument_thenReturnsStreamResult() throws IOException {
            UUID documentId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Document document = Document.builder().id(documentId).reservation(reservation)
                    .fileName("devis.pdf").filePath("path/devis.pdf").mimeType("application/pdf").build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));
            var stream = new ByteArrayInputStream("contenu".getBytes());
            when(fileStorageService.streamDocument("path/devis.pdf")).thenReturn(stream);

            FileStreamResult result = reservationFeedService.streamDocument(reservationId, documentId);

            assertThat(result.fileName()).isEqualTo("devis.pdf");
            assertThat(result.mimeType()).isEqualTo("application/pdf");
            assertThat(result.inputStream()).isEqualTo(stream);
        }

        @Test
        void givenUnknownDocument_whenStreamDocument_thenThrowsNotFound() {
            UUID documentId = UUID.randomUUID();
            when(feedRepository.findById(documentId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reservationFeedService.streamDocument(reservationId, documentId))
                    .isInstanceOf(ReservationFeedItemNotFoundException.class);
        }

        @Test
        void givenDocumentBelongsToAnotherReservation_whenStreamDocument_thenThrowsNotFound() {
            UUID documentId = UUID.randomUUID();
            Reservation otherReservation = Reservation.builder().id(UUID.randomUUID()).build();
            Document document = Document.builder().id(documentId).reservation(otherReservation).build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));

            assertThatThrownBy(() -> reservationFeedService.streamDocument(reservationId, documentId))
                    .isInstanceOf(ReservationFeedItemNotFoundException.class);
        }

        @Test
        void givenFeedItemIsNote_whenStreamDocument_thenThrowsNotFound() {
            UUID noteId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Note note = Note.builder().id(noteId).reservation(reservation).build();
            when(feedRepository.findById(noteId)).thenReturn(Optional.of(note));

            assertThatThrownBy(() -> reservationFeedService.streamDocument(reservationId, noteId))
                    .isInstanceOf(ReservationFeedItemNotFoundException.class);
        }
    }

    // -------------------------------------------------------------------------
    // deleteDocument
    // -------------------------------------------------------------------------

    @Nested
    class DeleteDocument {

        @Test
        void givenUtilisateurAuthor_whenDeleteDocument_thenDeletesFromStorageAndMarksDeleted() throws IOException {
            UUID documentId = UUID.randomUUID();
            UUID userId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur author = Utilisateur.builder().id(userId).build();
            Document document = Document.builder().id(documentId).reservation(reservation)
                    .utilisateur(author).filePath("path/devis.pdf").build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));

            reservationFeedService.deleteDocument(reservationId, documentId, userId);

            verify(fileStorageService).deleteDocument("path/devis.pdf");
            assertThat(document.getDeletedAt()).isNotNull();
            verify(feedRepository).save(document);
        }

        @Test
        void givenPrestataireAuthor_whenDeleteDocument_thenResolvesAuthorFromPrestataireUtilisateur() throws IOException {
            UUID documentId = UUID.randomUUID();
            UUID userId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur prestataireUtilisateur = Utilisateur.builder().id(userId).build();
            Prestataire prestataire = Prestataire.builder().utilisateur(prestataireUtilisateur).build();
            Document document = Document.builder().id(documentId).reservation(reservation)
                    .prestataire(prestataire).filePath("path/devis.pdf").build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));

            reservationFeedService.deleteDocument(reservationId, documentId, userId);

            verify(fileStorageService).deleteDocument("path/devis.pdf");
        }

        @Test
        void givenNotAuthor_whenDeleteDocument_thenThrowsNotAllowedWithoutDeleting() {
            UUID documentId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur author = Utilisateur.builder().id(UUID.randomUUID()).build();
            Document document = Document.builder().id(documentId).reservation(reservation).utilisateur(author).build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));

            assertThatThrownBy(() -> reservationFeedService.deleteDocument(reservationId, documentId, UUID.randomUUID()))
                    .isInstanceOf(ReservationNotAllowedException.class);
        }

        @Test
        void givenUnknownDocument_whenDeleteDocument_thenThrowsNotFound() {
            UUID documentId = UUID.randomUUID();
            when(feedRepository.findById(documentId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reservationFeedService.deleteDocument(reservationId, documentId, UUID.randomUUID()))
                    .isInstanceOf(ReservationFeedItemNotFoundException.class);
        }

        @Test
        void givenDocumentBelongsToAnotherReservation_whenDeleteDocument_thenThrowsNotFound() {
            UUID documentId = UUID.randomUUID();
            Reservation otherReservation = Reservation.builder().id(UUID.randomUUID()).build();
            Document document = Document.builder().id(documentId).reservation(otherReservation).build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));

            assertThatThrownBy(() -> reservationFeedService.deleteDocument(reservationId, documentId, UUID.randomUUID()))
                    .isInstanceOf(ReservationFeedItemNotFoundException.class);
        }

        @Test
        void givenStorageDeletionFails_whenDeleteDocument_thenThrowsFileStorageException() throws IOException {
            UUID documentId = UUID.randomUUID();
            UUID userId = UUID.randomUUID();
            Reservation reservation = Reservation.builder().id(reservationId).build();
            Utilisateur author = Utilisateur.builder().id(userId).build();
            Document document = Document.builder().id(documentId).reservation(reservation)
                    .utilisateur(author).filePath("path/devis.pdf").build();
            when(feedRepository.findById(documentId)).thenReturn(Optional.of(document));
            doThrow(new IOException("erreur R2")).when(fileStorageService).deleteDocument("path/devis.pdf");

            assertThatThrownBy(() -> reservationFeedService.deleteDocument(reservationId, documentId, userId))
                    .isInstanceOf(FileStorageException.class);
        }
    }
}
