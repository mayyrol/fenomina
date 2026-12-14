package com.fenomina.master_data_service.controller;

import com.fenomina.master_data_service.dto.response.CalendarioCumpleanosResponseDTO;
import com.fenomina.master_data_service.service.CalendarioCumpleanosService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/master/cumpleanos")
@RequiredArgsConstructor
public class CalendarioCumpleanosController {

    private final CalendarioCumpleanosService service;

    @GetMapping
    public ResponseEntity<CalendarioCumpleanosResponseDTO> obtener() {
        return ResponseEntity.ok(service.obtener());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<CalendarioCumpleanosResponseDTO> guardar(
            @RequestPart(value = "archivo", required = false) MultipartFile archivo) {

        return ResponseEntity.ok(service.guardar(archivo));
    }
}