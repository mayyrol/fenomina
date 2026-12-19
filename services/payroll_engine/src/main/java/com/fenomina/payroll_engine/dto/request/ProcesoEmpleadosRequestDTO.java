package com.fenomina.payroll_engine.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ProcesoEmpleadosRequestDTO(
        @NotEmpty List<@NotNull @Valid ProcesoEmpleadoRequestDTO> empleados
) {}