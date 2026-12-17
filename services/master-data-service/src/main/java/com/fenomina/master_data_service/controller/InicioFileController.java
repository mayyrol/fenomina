package com.fenomina.master_data_service.controller;

import com.fenomina.master_data_service.service.InicioFileStorageService;
import com.fenomina.master_data_service.util.FileUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/master/inicio/archivos")
@RequiredArgsConstructor
@Slf4j
public class InicioFileController {

    private final InicioFileStorageService storageService;

    @GetMapping("/{subcarpeta}/{archivo}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'AUDITOR')")
    public ResponseEntity<Resource> descargar(
            @PathVariable("subcarpeta") String subcarpeta,
            @PathVariable("archivo") String archivo) {

        log.debug("Solicitando archivo de Inicio: {}/{}", subcarpeta, archivo);

        Resource resource = storageService.loadFileAsResource(subcarpeta + "/" + archivo);

        return ResponseEntity.ok()
                .contentType(tipoContenido(archivo))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(archivo).build().toString())
                .body(resource);
    }

    private MediaType tipoContenido(String archivo) {
        return switch (FileUtils.getFileExtension(archivo)) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}