package com.fenomina.master_data_service.dto.response;

import com.fenomina.master_data_service.enums.TipoFechaImportante;

import java.time.LocalDateTime;

public record FechaImportanteResponseDTO(
        Long id,
        TipoFechaImportante tipo,
        String titulo,
        String descripcion,
        String archivoUrl,
        String archivoNombre,
        LocalDateTime fechaActualizacion
) {
}