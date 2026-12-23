package net.franzka.sgilt.core.prestataire.api;

import jakarta.validation.Valid;
import net.franzka.sgilt.core.prestataire.dto.CategorieDto;
import net.franzka.sgilt.core.prestataire.dto.MediaUploadDto;
import net.franzka.sgilt.core.prestataire.dto.MediasPutRequest;
import net.franzka.sgilt.core.prestataire.dto.PrestataireDetailDto;
import net.franzka.sgilt.core.prestataire.dto.PrestataireSearchResponseDto;
import net.franzka.sgilt.core.prestataire.dto.PrestataireUpdateDto;
import net.franzka.sgilt.core.prestataire.dto.RenameMaFicheRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RequestMapping("api/v1/prestataires")
public interface PrestataireApi {

    @GetMapping
    ResponseEntity<PrestataireSearchResponseDto> search(
            @RequestParam(required = false) String categoryKey,
            @RequestParam(required = false) List<String> subcatKey
    );

    @GetMapping("/{slug}")
    ResponseEntity<PrestataireDetailDto> getBySlug(@PathVariable String slug);

    @GetMapping("/engagements")
    ResponseEntity<List<String>> getEngagementKeys();

    @GetMapping("/categories")
    ResponseEntity<List<CategorieDto>> getCategories();

    @GetMapping("/ma-fiche")
    ResponseEntity<PrestataireDetailDto> getMaFiche();

    @PostMapping("/ma-fiche/submit")
    ResponseEntity<Void> submit();

    @PutMapping("/ma-fiche/name")
    ResponseEntity<Void> rename(@RequestBody @Valid RenameMaFicheRequest body);

    @PatchMapping("/{id}")
    ResponseEntity<Void> update(@PathVariable UUID id, @RequestBody PrestataireUpdateDto dto);

    @PostMapping("/ma-fiche/medias/upload")
    ResponseEntity<MediaUploadDto> uploadMedia(@RequestPart("file") MultipartFile file);

    @PutMapping("/ma-fiche/medias")
    ResponseEntity<PrestataireDetailDto> updateMedias(@RequestBody MediasPutRequest body);
}
