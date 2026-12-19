package com.fenomina.payroll_engine.client.dto;

import java.math.BigDecimal;

public record ContratoConceptoDTO(
        Long contratoConceptId,
        Long empleadoId,
        Long conceptoNominaId,
        String nombreConcepto,
        String categoriaConcepto,
        Boolean esSalario,
        Boolean esIbc,
        BigDecimal valorFijo,      // valor aplicado en el proceso
        BigDecimal porcentaje,     // porcentaje aplicado (100 por defecto)
        BigDecimal valorPerfil     // valor registrado en el perfil
) {}