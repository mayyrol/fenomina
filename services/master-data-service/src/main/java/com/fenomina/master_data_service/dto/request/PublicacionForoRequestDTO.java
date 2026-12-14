package com.fenomina.master_data_service.dto.request;

import com.fenomina.master_data_service.util.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PublicacionForoRequestDTO(

        @NotBlank(message = ValidationMessages.FORO_TITULO_REQUIRED)
        @Size(max = 200, message = ValidationMessages.FORO_TITULO_SIZE)
        String titulo,

        String descripcion
) {
}