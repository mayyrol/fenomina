package com.fenomina.payroll_engine.dto.response;

import java.util.List;

public record PermanentesEmpleadoResponseDTO(
        List<PermanenteProcesoResponseDTO> permanentes,
        List<String> advertencias
) {}