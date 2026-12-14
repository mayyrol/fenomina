package com.fenomina.master_data_service.dto.response;

import java.time.LocalDateTime;

public record CalendarioCumpleanosResponseDTO(
        String archivoUrl,
        String archivoNombre,
        LocalDateTime fechaActualizacion
) {
}