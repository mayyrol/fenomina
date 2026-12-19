package com.fenomina.payroll_engine.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ContratoConceptoMasterDTO(
        Long contratoConceptId,
        Long empleadoId,
        Long conceptoNominaId,
        String conceptoNombre,
        String conceptoCategoria,
        BigDecimal valorFijo
) {}