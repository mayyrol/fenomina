package com.fenomina.payroll_engine.dto.response;

import java.math.BigDecimal;

public record PermanenteProcesoResponseDTO(
        Long contratoConceptId,
        Long conceptoNominaId,
        String nombreConcepto,
        String categoria,
        Boolean esSalario,
        BigDecimal valorPerfil,
        BigDecimal porcentaje,
        BigDecimal valorAplicado,
        Boolean omitido
) {}