package com.fenomina.payroll_engine.dto.response;

public record ProcesoEmpleadoResponseDTO(
        Long empleadoId,
        Integer diasLaborados
) {}