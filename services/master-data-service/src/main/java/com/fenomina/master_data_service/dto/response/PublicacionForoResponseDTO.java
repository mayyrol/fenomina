package com.fenomina.master_data_service.dto.response;

import java.time.LocalDateTime;

public record PublicacionForoResponseDTO(
        Long id,
        String titulo,
        String descripcion,
        String archivoUrl,
        String archivoNombre,
        LocalDateTime fechaPublicacion
) {
}