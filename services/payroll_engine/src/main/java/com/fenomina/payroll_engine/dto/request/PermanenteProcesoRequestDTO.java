package com.fenomina.payroll_engine.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

public record PermanenteProcesoRequestDTO(

        @DecimalMin(value = "0.01", message = "El porcentaje debe ser mayor a 0")
        @DecimalMax(value = "100", message = "El porcentaje no puede superar 100")
        @Digits(integer = 3, fraction = 2, message = "El porcentaje admite hasta 2 decimales")
        BigDecimal porcentaje,

        Boolean omitido
) {}