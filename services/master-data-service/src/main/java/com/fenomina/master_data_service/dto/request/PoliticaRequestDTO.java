package com.fenomina.master_data_service.dto.request;

import com.fenomina.master_data_service.util.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PoliticaRequestDTO(

        @NotBlank(message = ValidationMessages.POLITICA_TITULO_REQUIRED)
        @Size(max = 150, message = ValidationMessages.POLITICA_TITULO_SIZE)
        String titulo,

        String descripcion
) {
}