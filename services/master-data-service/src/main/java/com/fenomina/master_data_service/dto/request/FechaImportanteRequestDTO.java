package com.fenomina.master_data_service.dto.request;

import com.fenomina.master_data_service.util.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FechaImportanteRequestDTO(

        @NotBlank(message = ValidationMessages.FECHA_TITULO_REQUIRED)
        @Size(max = 100, message = ValidationMessages.FECHA_TITULO_SIZE)
        String titulo,

        String descripcion
) {
}