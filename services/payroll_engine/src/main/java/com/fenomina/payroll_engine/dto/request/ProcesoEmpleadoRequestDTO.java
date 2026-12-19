package com.fenomina.payroll_engine.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ProcesoEmpleadoRequestDTO(
        @NotNull Long empleadoId,
        @Min(0) @Max(30) Integer diasLaborados
) {}