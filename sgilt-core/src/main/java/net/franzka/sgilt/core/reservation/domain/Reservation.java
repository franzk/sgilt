package net.franzka.sgilt.core.reservation.domain;

import jakarta.persistence.*;
import lombok.*;
import net.franzka.sgilt.core.evenement.domain.Evenement;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import net.franzka.sgilt.core.prestataire.domain.Prestataire;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;

import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

/**
 * Entité JPA représentant une réservation entre un utilisateur et un prestataire.
 */
@Entity
@Table(name = "reservations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evenement_id", nullable = false)
    private Evenement evenement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prestataire_id", nullable = false)
    private Prestataire prestataire;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "reservation_status", nullable = false)
    private ReservationStatus status;

    /** Rubrique de l'événement où la réservation est rangée, fixée à son entrée. */
    @Column(name = "rubrique_key", nullable = false)
    private String rubriqueKey;

    /**
     * Prestataire externe ajouté sans son e-mail, faute d'avoir pu l'inviter : la note
     * « Invitation impossible » du suivi l'explique à l'organisateur.
     */
    @Column(name = "invitation_failed", nullable = false)
    @Builder.Default
    private boolean invitationFailed = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}