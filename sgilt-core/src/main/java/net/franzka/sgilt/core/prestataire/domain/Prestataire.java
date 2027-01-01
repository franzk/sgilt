package net.franzka.sgilt.core.prestataire.domain;

import jakarta.persistence.*;
import lombok.*;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Entité JPA représentant un prestataire de la plateforme Sgilt.
 */
@Entity
@Table(name = "prestataires")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Prestataire {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Nul pour un prestataire externe ({@link PrestataireStatus#GUEST}) ajouté sans email (prestataire libre). */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilisateur_id", unique = true)
    private Utilisateur utilisateur;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String slug;

    /** Nulle pour un prestataire externe ({@link PrestataireStatus#GUEST}). */
    @Column(name = "category_key")
    private String categoryKey;

    /**
     * Clé de la sous-catégorie, qui appartient toujours à {@link #categoryKey} (FK composite).
     * Nulle pour un prestataire externe ({@link PrestataireStatus#GUEST}).
     */
    @Column(name = "subcat_key")
    private String subcatKey;

    private String baseline;

    private String avatar;

    private String shortDescription;

    private String metaTitle;

    private String metaDescription;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String medias;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String badges;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String offerings;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String identity;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String budget;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String testimonials;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String details;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String faq;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "prestataire_status", nullable = false)
    private PrestataireStatus status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "prestataire_flow", nullable = false)
    private PrestataireFlow flow;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant deletedAt;

    /**
     * Rang d'affichage aléatoire, réattribué en masse toutes les 30 minutes (voir
     * {@link net.franzka.sgilt.core.prestataire.service.PrestataireService#shuffleDisplayOrder()}).
     * Dernière clé de tri de toute recherche/liste de prestataires — {@code null} le temps qu'un
     * prestataire nouvellement publié soit inclus dans la prochaine réattribution.
     */
    @Column(name = "display_order")
    private Integer displayOrder;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }
}
