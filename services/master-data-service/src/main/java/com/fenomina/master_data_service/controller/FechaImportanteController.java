package com.fenomina.master_data_service.controller;

import com.fenomina.master_data_service.dto.request.FechaImportanteRequestDTO;
import com.fenomina.master_data_service.dto.response.FechaImportanteResponseDTO;
import com.fenomina.master_data_service.service.FechaImportanteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/master/fechas-importantes")
@RequiredArgsConstructor
public class FechaImportanteController {

    private final FechaImportanteService service;

    @GetMapping
    public ResponseEntity<List<FechaImportanteResponseDTO>> findAll() {
        return ResponseEntity.ok(service.findAll());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<FechaImportanteResponseDTO> create(
            @RequestPart("datos") @Valid FechaImportanteRequestDTO request,
            @RequestPart(value = "archivo", required = false) MultipartFile archivo) {

        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, archivo));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<FechaImportanteResponseDTO> update(
            @PathVariable("id") Long id,
            @RequestPart("datos") @Valid FechaImportanteRequestDTO request,
            @RequestPart(value = "archivo", required = false) MultipartFile archivo) {

        return ResponseEntity.ok(service.update(id, request, archivo));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}