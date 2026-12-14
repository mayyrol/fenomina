package com.fenomina.master_data_service.controller;

import com.fenomina.master_data_service.dto.request.PublicacionForoRequestDTO;
import com.fenomina.master_data_service.dto.response.PublicacionForoResponseDTO;
import com.fenomina.master_data_service.service.PublicacionForoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/master/foro/publicaciones")
@RequiredArgsConstructor
public class PublicacionForoController {

    private final PublicacionForoService service;

    @GetMapping
    public ResponseEntity<Page<PublicacionForoResponseDTO>> findAll(
            @RequestParam(name = "periodo", required = false) String periodo,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return ResponseEntity.ok(service.findAll(periodo, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicacionForoResponseDTO> findById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(service.findById(id));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<PublicacionForoResponseDTO> create(
            @RequestPart("datos") @Valid PublicacionForoRequestDTO request,
            @RequestPart(value = "archivo", required = false) MultipartFile archivo) {

        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, archivo));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}