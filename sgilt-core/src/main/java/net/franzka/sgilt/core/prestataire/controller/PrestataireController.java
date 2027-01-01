package net.franzka.sgilt.core.prestataire.controller;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.franzka.sgilt.core.prestataire.api.PrestataireApi;
import net.franzka.sgilt.core.prestataire.domain.Engagement;
import net.franzka.sgilt.core.prestataire.dto.CategorieDto;
import net.franzka.sgilt.core.prestataire.dto.MediaUploadDto;
import net.franzka.sgilt.core.prestataire.dto.MediasPutRequest;
import net.franzka.sgilt.core.prestataire.dto.PrestataireDetailDto;
import net.franzka.sgilt.core.prestataire.dto.PrestataireSearchResponseDto;
import net.franzka.sgilt.core.prestataire.dto.PrestataireUpdateDto;
import net.franzka.sgilt.core.prestataire.dto.RenameMaFicheRequest;
import net.franzka.sgilt.core.prestataire.service.CategorieService;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.security.CurrentUserService;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Controller HTTP pour la consultation des prestataires.
 * Endpoints publics : aucune authentification requise.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class PrestataireController implements PrestataireApi {

    private final PrestataireService prestataireService;
    private final CategorieService categorieService;
    private final CurrentUserService currentUserService;

    /**
     * Recherche des prestataires avec filtres optionnels.
     *
     * @param categoryKey clé de catégorie (null = toutes)
     * @param subcatKey   liste de clés de sous-catégorie (null ou vide = toutes)
     * @return réponse avec résultats et compteurs
     */
    @Override
    @Transactional
    public ResponseEntity<PrestataireSearchResponseDto> search(String categoryKey, List<String> subcatKey) {
        log.info("GET /prestataires — categoryKey={}", categoryKey);
        return ResponseEntity.ok(prestataireService.search(categoryKey, subcatKey));
    }

    /**
     * Charge la fiche complète d'un prestataire par son slug.
     *
     * @param slug le slug du prestataire
     * @return la fiche complète, ou 404
     */
    @Override
    @Transactional
    public ResponseEntity<PrestataireDetailDto> getBySlug(String slug) {
        log.info("GET /prestataires/{}", slug);
        return ResponseEntity.ok(prestataireService.getBySlug(slug));
    }

    /**
     * Retourne les clés de l'enum {@code Engagement}.
     * Réservé à l'édition de fiche — non exposé sur le chemin public/display.
     *
     * @return liste ordonnée des noms d'enum
     */
    @Override
    public ResponseEntity<List<String>> getEngagementKeys() {
        log.info("GET /prestataires/engagements");
        return ResponseEntity.ok(
                Arrays.stream(Engagement.values())
                        .map(Enum::name)
                        .toList()
        );
    }

    /**
     * Retourne les catégories et sous-catégories prestataire, triées. Public.
     *
     * @return les catégories, chacune avec ses sous-catégories
     */
    @Override
    @Transactional
    public ResponseEntity<List<CategorieDto>> getCategories() {
        log.info("GET /prestataires/categories");
        return ResponseEntity.ok(categorieService.getCategories());
    }

    /**
     * Charge la fiche complète du prestataire connecté, quel que soit son statut.
     * Réservé au prestataire connecté (ROLE_PRO).
     *
     * @return la fiche complète
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<PrestataireDetailDto> getMaFiche() {
        Utilisateur utilisateur = currentUserService.get();
        log.info("GET /prestataires/ma-fiche — email={}", utilisateur.getEmail());
        return ResponseEntity.ok(prestataireService.getByUtilisateurOwner(utilisateur));
    }

    /**
     * Soumet la fiche du prestataire connecté pour revue admin.
     * Réservé au prestataire connecté (ROLE_PRO).
     *
     * @return 204 No Content
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<Void> submit() {
        Utilisateur utilisateur = currentUserService.get();
        log.info("POST /prestataires/ma-fiche/submit — email={}", utilisateur.getEmail());
        prestataireService.submitMaFiche(utilisateur);
        return ResponseEntity.noContent().build();
    }

    /**
     * Renomme le prestataire externe connecté (nom saisi par l'organisateur qui l'a ajouté).
     * Réservé au prestataire connecté (ROLE_PRO), et seulement s'il est externe (GUEST).
     *
     * @param body le nouveau nom
     * @return 204 No Content
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<Void> rename(RenameMaFicheRequest body) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("PUT /prestataires/ma-fiche/name — email={}", utilisateur.getEmail());
        prestataireService.renameMaFiche(utilisateur, body.name());
        return ResponseEntity.noContent().build();
    }

    /**
     * Met à jour la fiche d'un prestataire.
     * Réservé au propriétaire de la fiche (ROLE_PRO).
     *
     * @param id  identifiant du prestataire à modifier
     * @param dto les champs à mettre à jour (null = non modifié)
     * @return 204 No Content
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<Void> update(UUID id, PrestataireUpdateDto dto) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("PATCH /prestataires/{} — email={}", id, utilisateur.getEmail());
        prestataireService.update(id, dto, utilisateur);
        return ResponseEntity.noContent().build();
    }

    /**
     * Upload une image vers R2 et retourne sa clé de stockage.
     * Réservé au prestataire connecté (ROLE_PRO).
     *
     * @param file le fichier image à uploader
     * @return la clé R2 du fichier uploadé
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<MediaUploadDto> uploadMedia(MultipartFile file) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("POST /prestataires/ma-fiche/medias/upload — email={}", utilisateur.getEmail());
        return ResponseEntity.ok(prestataireService.uploadMedia(utilisateur, file));
    }

    /**
     * Remplace la collection complète de médias du prestataire connecté.
     * Réservé au prestataire connecté (ROLE_PRO).
     *
     * @param body la liste des médias (remplacement total)
     * @return la fiche prestataire complète après sauvegarde
     */
    @Override
    @Transactional
    @PreAuthorize("hasAuthority('ROLE_PRO')")
    public ResponseEntity<PrestataireDetailDto> updateMedias(MediasPutRequest body) {
        Utilisateur utilisateur = currentUserService.get();
        log.info("PUT /prestataires/ma-fiche/medias — email={}", utilisateur.getEmail());
        return ResponseEntity.ok(prestataireService.updateMedias(utilisateur, body.medias()));
    }
}
