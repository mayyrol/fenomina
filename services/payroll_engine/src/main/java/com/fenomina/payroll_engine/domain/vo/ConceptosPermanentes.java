package com.fenomina.payroll_engine.domain.vo;

import com.fenomina.payroll_engine.client.dto.ContratoConceptoDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

public final class ConceptosPermanentes {

    public static final String OTROS_PAGOS_SALARIO = "Otros pagos que constituyen salario";
    public static final String OTROS_PAGOS_NO_SALARIO =
            "Otros pagos que no constituyen salario permanente";
    public static final String RETENCION_FUENTE = "Retención en la fuente";

    public static final Set<String> NOMBRES =
            Set.of(OTROS_PAGOS_SALARIO, OTROS_PAGOS_NO_SALARIO, RETENCION_FUENTE);

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private ConceptosPermanentes() {}

    /** Texto para el detalle cuando el usuario aplicó menos del 100%. */
    public static String observacion(ContratoConceptoDTO c) {
        if (c.porcentaje() == null || c.valorPerfil() == null
                || c.porcentaje().compareTo(CIEN) == 0) {
            return null;
        }
        return String.format("Permanente: valor del perfil $%s aplicado al %s%%",
                c.valorPerfil().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                c.porcentaje().stripTrailingZeros().toPlainString());
    }
}
