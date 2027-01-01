package net.franzka.sgilt.core.reservation.service;

import java.time.Instant;
import net.franzka.sgilt.core.evenement.service.JournalEvenementService;
import lombok.RequiredArgsConstructor;
import net.franzka.sgilt.core.evenement.domain.Evenement;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.reservation.domain.ExternalInvitationFailure;
import net.franzka.sgilt.core.reservation.domain.Note;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.reservation.domain.ReservationStatus;
import net.franzka.sgilt.core.reservation.dto.ActiveReservationItemDto;
import net.franzka.sgilt.core.reservation.dto.ActiveReservationsDto;
import net.franzka.sgilt.core.reservation.dto.AdminReservationListItemDto;
import net.franzka.sgilt.core.reservation.dto.ProReservationDetailDto;
import net.franzka.sgilt.core.reservation.dto.ProReservationSummaryDto;
import net.franzka.sgilt.core.reservation.dto.ReservationCounts;
import net.franzka.sgilt.core.reservation.dto.ReservationMetaDto;
import net.franzka.sgilt.core.reservation.dto.ReservationSummaryDto;
import net.franzka.sgilt.core.reservation.dto.RefuseReservationRequest;
import net.franzka.sgilt.core.reservation.event.ReservationEventPublisher;
import net.franzka.sgilt.core.reservation.exception.InvalidStateException;
import net.franzka.sgilt.core.reservation.exception.ReservationNotAllowedException;
import net.franzka.sgilt.core.reservation.exception.ReservationNotFoundException;
import net.franzka.sgilt.core.reservation.mapper.ReservationMapper;
import net.franzka.sgilt.core.reservation.repository.NoteRepository;
import net.franzka.sgilt.core.reservation.repository.ReservationRepository;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;



/**
 * Service métier pour l'entité {@link Reservation}.
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final NoteRepository noteRepository;
    private final ReservationMapper reservationMapper;
    private final JournalEvenementService journalEvenementService;
    private final ReservationEventPublisher reservationEventPublisher;

    /**
     * Retourne les demandes actives (NEW et IN_DISCUSSION) de l'utilisateur, triées NEW en premier,
     * ainsi qu'un indicateur de présence d'au moins une réservation CONFIRMED.
     * Utilisé par la home de l'espace client.
     *
     * @param utilisateurId l'identifiant de l'utilisateur connecté
     * @return le wrapper contenant les items et le flag hasConfirmed
     */
    public ActiveReservationsDto getActiveReservations(UUID utilisateurId) {
        List<Reservation> pending = reservationRepository.findByUtilisateurIdAndStatusIn(
                utilisateurId,
                List.of(ReservationStatus.NEW, ReservationStatus.IN_DISCUSSION)
        );
        boolean hasConfirmed = reservationRepository.existsByUtilisateurIdAndStatus(
                utilisateurId,
                ReservationStatus.CONFIRMED
        );
        List<ActiveReservationItemDto> items = pending.stream()
                .sorted(Comparator.comparing(r -> r.getStatus() == ReservationStatus.NEW ? 0 : 1))
                .map(reservationMapper::toActiveItemDto)
                .toList();
        return new ActiveReservationsDto(items, hasConfirmed);
    }

    /**
     * Retourne le nombre de réservations nouvelles, confirmées et en discussion pour un événement.
     * Utilisé par le résumé de la liste des événements.
     *
     * @param evenementId l'identifiant de l'événement
     * @return les compteurs confirmées / en discussion / nouvelles
     */
    public ReservationCounts getCountsForEvenement(UUID evenementId) {
        List<Reservation> reservations = reservationRepository.findByEvenementId(evenementId);
        return new ReservationCounts(
                count(reservations, ReservationStatus.CONFIRMED),
                count(reservations, ReservationStatus.IN_DISCUSSION),
                count(reservations, ReservationStatus.NEW)
        );
    }

    /**
     * Retourne le nombre de réservations par statut pour un prestataire.
     * Données brutes — la construction du DTO est à la charge de l'appelant.
     *
     * @param prestataireId l'identifiant du prestataire
     * @return une map statut → nombre de réservations
     */
    public Map<ReservationStatus, Integer> getStatusCountsByPrestataire(UUID prestataireId) {
        List<Reservation> reservations = reservationRepository.findByPrestataireId(prestataireId);
        return reservations.stream()
            .collect(
                    Collectors.groupingBy(
                            Reservation::getStatus, Collectors.summingInt(r -> 1)));
    }

    /**
     * Retourne les résumés de réservations pour l'EventBoard.
     *
     * @param evenementId l'identifiant de l'événement
     * @return la liste des résumés de réservations
     */
    public List<ReservationSummaryDto> getReservationSummaries(UUID evenementId) {
        return reservationRepository.findByEvenementId(evenementId).stream()
                .map(reservationMapper::toSummaryDto)
                .toList();
    }

    /**
     * Crée et persiste une réservation en statut NEW,
     * accompagnée d'une note initiale contenant le message du client.
     *
     * @param evenement      l'événement associé
     * @param prestataire    le prestataire ciblé
     * @param utilisateur    l'utilisateur à l'origine de la réservation
     * @param date           la date souhaitée pour la prestation
     * @param initialMessage le message initial adressé au prestataire (peut être null)
     * @param rubriqueKey    la rubrique de l'événement où la réservation est rangée
     * @return la réservation sauvegardée
     */
    public Reservation create(Evenement evenement,
                              Prestataire prestataire,
                              Utilisateur utilisateur,
                              LocalDate date,
                              String initialMessage,
                              String rubriqueKey
    ) {
        Reservation reservation = buildAndSave(evenement, prestataire, utilisateur, date, rubriqueKey, ReservationStatus.NEW);

        Note note = Note.builder()
                .reservation(reservation)
                .utilisateur(utilisateur)
                .title("Demande de réservation")
                .isPersonal(false)
                .content(initialMessage)
                .build();
        noteRepository.save(note);

        reservationEventPublisher.publishCreated(reservation);

        return reservation;
    }

    /**
     * Crée et persiste une réservation directement en statut CONFIRMED : le deal a été conclu hors
     * Sgilt et le client est invité depuis le BO. Le feed reçoit la note système de confirmation et
     * le prestataire reçoit une notification dédiée (réservation ajoutée par Sgilt) ; le client, lui,
     * n'est pas notifié.
     *
     * @param evenement   l'événement associé
     * @param prestataire le prestataire réservé
     * @param utilisateur le client
     * @param date        la date de la prestation
     * @param rubriqueKey la rubrique de l'événement où la réservation est rangée
     * @return la réservation sauvegardée
     */
    public Reservation createConfirmed(Evenement evenement,
                                       Prestataire prestataire,
                                       Utilisateur utilisateur,
                                       LocalDate date,
                                       String rubriqueKey
    ) {
        Reservation reservation = buildAndSave(evenement, prestataire, utilisateur, date, rubriqueKey, ReservationStatus.CONFIRMED);

        // crée une note système pour alimenter le feed de la réservation, visible par tout le monde
        noteRepository.save(Note.builder()
                .reservation(reservation)
                .utilisateur(utilisateur)
                .generatedKey("feed.system.confirmed")
                .isPersonal(false)
                .build());

        reservationEventPublisher.publishAddedBySgilt(reservation);

        return reservation;
    }

    /**
     * Crée et persiste la réservation d'un prestataire trouvé hors Sgilt par l'organisateur, dans le
     * statut de départ qu'il a choisi (la réservation lui est utile dès la saisie, qu'il pilote
     * seul tant que le prestataire n'est pas sur Sgilt). Pas de demande initiale : le fil s'ouvre sur
     * une note système de création (« X a ajouté Y à son événement : statut »), visible des deux
     * côtés, qui garde le nom du prestataire tel qu'à l'ajout. Un prestataire déjà activé sur Sgilt
     * est notifié de l'ajout ; les autres ne le sont pas (un prestataire pas encore activé reçoit
     * son invitation à la place, un prestataire libre n'a pas de compte).
     *
     * @param evenement            l'événement associé
     * @param prestataire          le prestataire, externe ou déjà sur Sgilt
     * @param utilisateur          l'organisateur
     * @param date                 la date de la prestation
     * @param rubriqueKey          la rubrique de l'événement où la réservation est rangée
     * @param status               le statut de départ (NEW, IN_DISCUSSION ou CONFIRMED)
     * @param prestataireActivated si le prestataire a déjà activé son compte Sgilt (il est alors notifié)
     * @return la réservation sauvegardée
     */
    public Reservation createExternal(Evenement evenement,
                                      Prestataire prestataire,
                                      Utilisateur utilisateur,
                                      LocalDate date,
                                      String rubriqueKey,
                                      ReservationStatus status,
                                      boolean prestataireActivated
    ) {
        Reservation reservation = buildAndSave(evenement, prestataire, utilisateur, date, rubriqueKey, status);

        // note système de création : ouvre le fil, à la place de la demande initiale qu'il n'y a pas
        noteRepository.save(Note.builder()
                .reservation(reservation)
                .utilisateur(utilisateur)
                .generatedKey(externalCreationKey(status))
                .title(prestataire.getName())
                .isPersonal(false)
                .build());

        if (prestataireActivated) {
            reservationEventPublisher.publishAddedByOrganizer(reservation);
        }

        return reservation;
    }

    /**
     * Enregistre qu'une réservation externe a été créée sans l'email de son prestataire, faute
     * d'avoir pu l'inviter (à la création de l'événement) : repère « invitation impossible » sur la
     * réservation, note qui en explique la raison à l'organisateur — personnelle : elle parle d'un
     * autre compte Sgilt — et avertissement de l'organisateur (notification).
     *
     * @param reservation      la réservation, créée sans email
     * @param utilisateur      l'organisateur
     * @param prestataireEmail l'email saisi pour le prestataire, rappelé dans la note
     * @param failure          la raison de l'échec
     */
    public void recordExternalInvitationFailure(Reservation reservation, Utilisateur utilisateur,
                                                String prestataireEmail, ExternalInvitationFailure failure) {
        reservation.setInvitationFailed(true);
        reservationRepository.save(reservation);

        noteRepository.save(Note.builder()
                .reservation(reservation)
                .utilisateur(utilisateur)
                .generatedKey(failure.getGeneratedKey())
                .title(reservation.getPrestataire().getName())
                .content(prestataireEmail)
                .isPersonal(true)
                .build());

        reservationEventPublisher.publishInvitationFailed(reservation);
    }

    // Clé du texte de la note de création d'une réservation externe, selon son statut de départ.
    private String externalCreationKey(ReservationStatus status) {
        return switch (status) {
            case NEW           -> "feed.system.added.nouvelle";
            case IN_DISCUSSION -> "feed.system.added.en_discussion";
            case CONFIRMED     -> "feed.system.added.confirmee";
            default -> throw new IllegalArgumentException(
                    "Statut de départ invalide pour une réservation externe : " + status);
        };
    }

    // Construit et persiste une réservation dans le statut initial donné.
    private Reservation buildAndSave(Evenement evenement, Prestataire prestataire, Utilisateur utilisateur,
                                     LocalDate date, String rubriqueKey, ReservationStatus status) {
        return reservationRepository.save(Reservation.builder()
                .evenement(evenement)
                .prestataire(prestataire)
                .utilisateur(utilisateur)
                .date(date)
                .status(status)
                .rubriqueKey(rubriqueKey)
                .build());
    }

    /**
     * Vérifie si l'utilisateur est un prestataire ayant au moins une réservation sur l'événement.
     *
     * @param evenementId   l'identifiant de l'événement
     * @param utilisateurId l'identifiant de l'utilisateur lié au prestataire
     * @return true si une réservation existe
     */
    public boolean prestataireAReservationSurEvenement(UUID evenementId, UUID utilisateurId) {
        return reservationRepository.existsByEvenementIdAndPrestataireUtilisateurId(evenementId, utilisateurId);
    }

    /**
     * Retourne les métadonnées d'une réservation.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @return les métadonnées de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     */
    public ReservationMetaDto getMeta(UUID reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        return reservationMapper.toReservationMetaDto(reservation);
    }

    /**
     * Annule une réservation, à l'initiative du client. Transitions valides :
     * - NEW → CANCELED_BY_CLIENT_PRE_CONTACT,
     * - IN_DISCUSSION → CANCELED_BY_CLIENT_POST_CONTACT,
     * - CONFIRMED → CANCELED_BY_CLIENT_POST_CONFIRMATION.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @param reason        le motif de l'annulation, facultatif
     * @param isPersonal    si {@code true}, le motif n'est visible que par le client (pas par le
     *                      prestataire)
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut ne permet pas l'annulation
     */
    public void cancel(UUID reservationId, String reason, boolean isPersonal) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        ReservationStatus cancelled = switch (reservation.getStatus()) {
            case NEW           -> ReservationStatus.CANCELED_BY_CLIENT_PRE_CONTACT;
            case IN_DISCUSSION -> ReservationStatus.CANCELED_BY_CLIENT_POST_CONTACT;
            case CONFIRMED     -> ReservationStatus.CANCELED_BY_CLIENT_POST_CONFIRMATION;
            default -> throw new InvalidStateException(
                    "La réservation ne peut pas être annulée depuis le statut " + reservation.getStatus());
        };
        reservation.setStatus(cancelled);
        // save reservation
        reservationRepository.save(reservation);

        // crée une note système pour alimenter le feed de la réservation — le motif peut être privé
        noteRepository.save(Note.builder()
                .reservation(reservation)
                .utilisateur(reservation.getUtilisateur())
                .generatedKey("feed.system.cancelled")
                .content(reason)
                .isPersonal(isPersonal)
                .build());

        reservationEventPublisher.publishStatusChangedToPro(reservation);
    }

    /**
     * Retourne les réservations du prestataire, triées par statut métier.
     *
     * @param utilisateurId l'identifiant de l'utilisateur lié au prestataire
     * @return la liste des résumés de réservations pro
     */
    public List<ProReservationSummaryDto> getProReservations(UUID utilisateurId) {
        return toProSummaries(reservationRepository.findByPrestataireUtilisateurIdOrderByStatus(utilisateurId));
    }

    /**
     * Retourne les réservations que le prestataire a à traiter : nouvelles demandes (à contacter)
     * et réservations en discussion (à conclure).
     *
     * @param utilisateurId l'identifiant de l'utilisateur lié au prestataire
     * @return la liste des résumés de réservations pro à traiter
     */
    public List<ProReservationSummaryDto> getProReservationsToHandle(UUID utilisateurId) {
        return toProSummaries(reservationRepository.findByPrestataireUtilisateurIdAndStatusInOrderByStatus(
                utilisateurId, List.of(ReservationStatus.NEW, ReservationStatus.IN_DISCUSSION)));
    }

    /**
     * Retourne les réservations confirmées du prestataire.
     *
     * @param utilisateurId l'identifiant de l'utilisateur lié au prestataire
     * @return la liste des résumés de réservations pro confirmées
     */
    public List<ProReservationSummaryDto> getProConfirmedReservations(UUID utilisateurId) {
        return toProSummaries(reservationRepository.findByPrestataireUtilisateurIdAndStatusInOrderByStatus(
                utilisateurId, List.of(ReservationStatus.CONFIRMED)));
    }

    // Mappe des réservations vers leurs résumés côté prestataire.
    private List<ProReservationSummaryDto> toProSummaries(List<Reservation> reservations) {
        return reservations.stream()
                .map(reservationMapper::toProReservationSummaryDto)
                .toList();
    }

    /**
     * Indique si une réservation est celle d'un prestataire donné, sans rien lever : une réservation
     * inexistante ou d'un autre prestataire donne {@code false}.
     *
     * @param reservationId l'identifiant de la réservation
     * @param prestataireId l'identifiant du prestataire
     * @return {@code true} si la réservation existe et appartient à ce prestataire
     */
    public boolean isReservationOfPrestataire(UUID reservationId, UUID prestataireId) {
        return reservationRepository.findById(reservationId)
                .map(reservation -> reservation.getPrestataire().getId().equals(prestataireId))
                .orElse(false);
    }

    /**
     * Vérifie que l'utilisateur est le prestataire lié à la réservation.
     * Appelée par le controller avant toute opération métier sur une réservation pro.
     *
     * @param reservationId l'identifiant de la réservation
     * @param utilisateurId l'identifiant de l'utilisateur lié au prestataire
     * @throws ReservationNotFoundException   si la réservation n'existe pas
     * @throws ReservationNotAllowedException si le prestataire n'est pas lié à cette réservation
     */
    public void verifyProOwnershipByReservationId(UUID reservationId, UUID utilisateurId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        // un prestataire externe pas encore rejoint n'a pas d'utilisateur : aucun pro n'y a accès
        Utilisateur proUtilisateur = reservation.getPrestataire().getUtilisateur();
        if (proUtilisateur == null || !proUtilisateur.getId().equals(utilisateurId)) {
            throw new ReservationNotAllowedException();
        }
    }

    /**
     * Retourne le détail d'une réservation pour le prestataire, avec l'événement complet et la date
     * de sa dernière modification (journal).
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @return le détail de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     */
    public ProReservationDetailDto getProReservationDetail(UUID reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        Instant lastUpdateDate = journalEvenementService
                .derniereModification(reservation.getEvenement().getId())
                .orElse(null);
        return reservationMapper.toProReservationDetailDto(reservation, lastUpdateDate);
    }

    /**
     * Marque la réservation comme contactée — passe de NEW à IN_DISCUSSION, déclaré par le client.
     * Le client et le prestataire peuvent chacun le déclarer : une déclaration arrivant après que
     * l'autre partie a fait avancer le statut est rejetée (pas de verrou : deux déclarations
     * strictement simultanées passeraient toutes les deux). La note du fil est signée par le
     * client, le prestataire est notifié.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut courant n'est pas NEW
     */
    public void markContacted(UUID reservationId) {
        advanceStatus(reservationId, ReservationStatus.NEW, ReservationStatus.IN_DISCUSSION,
                "feed.system.contacted", false);
    }

    /**
     * Marque la réservation comme contactée — passe de NEW à IN_DISCUSSION, déclaré par le
     * prestataire. La note du fil est signée par le prestataire, le client est notifié.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut courant n'est pas NEW
     */
    public void markContactedByPro(UUID reservationId) {
        advanceStatus(reservationId, ReservationStatus.NEW, ReservationStatus.IN_DISCUSSION,
                "feed.system.contacted", true);
    }

    /**
     * Passe la réservation de IN_DISCUSSION à CONFIRMED, déclaré par le client.
     * Le client et le prestataire peuvent chacun le déclarer : une déclaration arrivant après que
     * l'autre partie a fait avancer le statut est rejetée (pas de verrou : deux déclarations
     * strictement simultanées passeraient toutes les deux). La note du fil est signée par le
     * client, le prestataire est notifié.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut courant n'est pas IN_DISCUSSION
     */
    public void confirm(UUID reservationId) {
        advanceStatus(reservationId, ReservationStatus.IN_DISCUSSION, ReservationStatus.CONFIRMED,
                "feed.system.confirmed", false);
    }

    /**
     * Passe la réservation de IN_DISCUSSION à CONFIRMED, déclaré par le prestataire. La note du fil
     * est signée par le prestataire, le client est notifié.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut courant n'est pas IN_DISCUSSION
     */
    public void confirmByPro(UUID reservationId) {
        advanceStatus(reservationId, ReservationStatus.IN_DISCUSSION, ReservationStatus.CONFIRMED,
                "feed.system.confirmed", true);
    }

    /**
     * Fait avancer le statut d'une étape (contacté, confirmé) : vérifie le statut de départ, crée la
     * note système du fil (visible par tout le monde) signée par celui qui déclare, et notifie
     * l'autre partie.
     */
    private void advanceStatus(UUID reservationId, ReservationStatus from, ReservationStatus to,
                               String generatedKey, boolean byPro) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        if (reservation.getStatus() != from) {
            throw new InvalidStateException(
                    "La réservation ne peut pas passer à " + to + " depuis le statut " + reservation.getStatus());
        }
        reservation.setStatus(to);
        reservationRepository.save(reservation);

        noteRepository.save(Note.builder()
                .reservation(reservation)
                .utilisateur(byPro ? null : reservation.getUtilisateur())
                .prestataire(byPro ? reservation.getPrestataire() : null)
                .generatedKey(generatedKey)
                .isPersonal(false)
                .build());

        if (byPro) {
            reservationEventPublisher.publishStatusChangedToClient(reservation);
        } else {
            reservationEventPublisher.publishStatusChangedToPro(reservation);
        }
    }

    /**
     * Annule une réservation confirmée par le prestataire — passe de CONFIRMED à
     * CANCELED_BY_PRO_POST_CONFIRMATION.
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @param reason        le motif de l'annulation, facultatif
     * @param isPersonal    si {@code true}, le motif n'est visible que par le prestataire (pas par
     *                      le client)
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut courant n'est pas CONFIRMED
     */
    public void cancelByPro(UUID reservationId, String reason, boolean isPersonal) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new InvalidStateException(
                    "La réservation ne peut pas être annulée par le prestataire depuis le statut " + reservation.getStatus());
        }
        reservation.setStatus(ReservationStatus.CANCELED_BY_PRO_POST_CONFIRMATION);
        reservationRepository.save(reservation);

        noteRepository.save(Note.builder()
                .reservation(reservation)
                .prestataire(reservation.getPrestataire())
                .generatedKey("feed.system.cancelled")
                .content(reason)
                .isPersonal(isPersonal)
                .build());

        reservationEventPublisher.publishStatusChangedToClient(reservation);
    }

    /**
     * Refuse la réservation (NEW → REFUSED_PRE_CONTACT, IN_DISCUSSION → REFUSED_POST_CONTACT).
     * une note visible par le client est créée avec la raison si le prestataire l'a renseignée
     * L'ownership doit être vérifié par l'appelant avant d'invoquer cette méthode.
     *
     * @param reservationId l'identifiant de la réservation
     * @param request       la raison et le choix de communication
     * @throws ReservationNotFoundException si la réservation n'existe pas
     * @throws InvalidStateException        si le statut ne permet pas le refus
     */
    public void refuse(UUID reservationId, RefuseReservationRequest request) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        ReservationStatus refused = switch (reservation.getStatus()) {
            case NEW           -> ReservationStatus.REFUSED_PRE_CONTACT;
            case IN_DISCUSSION -> ReservationStatus.REFUSED_POST_CONTACT;
            default -> throw new InvalidStateException(
                    "La réservation ne peut pas être refusée depuis le statut " + reservation.getStatus());
        };
        reservation.setStatus(refused);
        reservationRepository.save(reservation);

        // note générée pour statuer le refus
        noteRepository.save(Note.builder()
                .reservation(reservation)
                .prestataire(reservation.getPrestataire())
                .generatedKey("feed.system.refused")
                .content(request.reason())
                .isPersonal(false)
                .build());

        reservationEventPublisher.publishStatusChangedToClient(reservation);
    }

    /**
     * Vérifie que l'utilisateur est le propriétaire de l'événement parent de la réservation.
     * Remonte la chaîne reservation → evenement → utilisateur pour s'assurer de l'ownership complet.
     * Appelée par le controller avant toute opération métier sur une réservation cliente.
     *
     * @param reservationId l'identifiant de la réservation
     * @param utilisateurId l'identifiant de l'utilisateur connecté
     * @throws ReservationNotFoundException   si la réservation n'existe pas
     * @throws ReservationNotAllowedException si l'utilisateur n'est pas le propriétaire de l'événement parent
     */
    public void verifyOwnershipByReservationId(UUID reservationId, UUID utilisateurId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
        if (!reservation.getEvenement().getUtilisateur().getId().equals(utilisateurId)) {
            throw new ReservationNotAllowedException();
        }
    }

    /**
     * Retourne la réservation sans vérification d'ownership.
     * Réservé à un usage interne entre services du même package — l'appelant est responsable
     * de s'assurer que l'ownership a déjà été vérifié au niveau du controller.
     *
     * @param reservationId l'identifiant de la réservation
     * @return la réservation
     * @throws ReservationNotFoundException si la réservation n'existe pas
     */
    Reservation getReservationById(UUID reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(ReservationNotFoundException::new);
    }

    /**
     * Retourne le nombre de réservations d'un statut donné dans une liste de réservations.
     *
     * @param reservations la liste de réservations
     * @param status       le statut recherché
     * @return le compte
     */
    private int count(List<Reservation> reservations, ReservationStatus status) {
        return (int) reservations.stream().filter(r -> status.equals(r.getStatus())).count();
    }

    /**
     * Retourne toutes les réservations pour le back-office admin, triées par date de création
     * décroissante, filtrées par statut si fourni.
     *
     * @param status le statut à filtrer, ou {@code null} pour toutes les réservations
     * @return la liste des réservations pour l'admin
     */
    public List<AdminReservationListItemDto> getAdminReservations(ReservationStatus status) {
        List<Reservation> reservations = status == null
                ? reservationRepository.findAllByOrderByCreatedAtDesc()
                : reservationRepository.findByStatusOrderByCreatedAtDesc(status);
        return reservations.stream()
                .map(reservationMapper::toAdminListItemDto)
                .toList();
    }

}
