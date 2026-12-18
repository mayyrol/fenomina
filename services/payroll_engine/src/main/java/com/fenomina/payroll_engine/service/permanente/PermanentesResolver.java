package com.fenomina.payroll_engine.service.permanente;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.ConceptoNominaDTO;
import com.fenomina.payroll_engine.client.dto.ContratoConceptoDTO;
import com.fenomina.payroll_engine.entity.PermanenteProceso;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.repository.PermanenteProcesoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PermanentesResolver {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final MasterDataClientWrapper masterDataClient;
    private final PermanenteProcesoRepository permanenteProcesoRepository;

    /**
     * Permanentes del perfil con los ajustes del proceso aplicados:
     * omitidos descartados y valor ya multiplicado por el porcentaje.
     * Solo aplica a nómina mensual y quincenal.
     */
    public List<ContratoConceptoDTO> resolver(
            ProcesoLiquidacion proceso,
            Long empleadoId,
            Map<Long, ConceptoNominaDTO> conceptosPorId
    ) {
        if (proceso.getTipoProceso() != TipoProceso.NOMINA_MENSUAL
                && proceso.getTipoProceso() != TipoProceso.NOMINA_QUINCENAL) {
            return List.of();
        }

        List<ContratoConceptoDTO> permanentes =
                masterDataClient.findPermanentesByEmpleado(empleadoId, conceptosPorId);
        if (permanentes.isEmpty()) {
            return permanentes;
        }

        Map<Long, PermanenteProceso> ajustes = permanenteProcesoRepository
                .findByFkProcesoLiquiIdAndFkEmpleadoId(proceso.getProcesoLiquiId(), empleadoId)
                .stream()
                .collect(Collectors.toMap(
                        PermanenteProceso::getFkContratoConcepId, Function.identity()));

        List<ContratoConceptoDTO> resultado = new ArrayList<>();
        for (ContratoConceptoDTO c : permanentes) {
            PermanenteProceso ajuste = ajustes.get(c.contratoConceptId());

            if (ajuste != null && Boolean.TRUE.equals(ajuste.getOmitido())) {
                continue;
            }

            BigDecimal pct = (ajuste != null && ajuste.getPorcentaje() != null)
                    ? ajuste.getPorcentaje() : CIEN;

            BigDecimal valor = c.valorPerfil()
                    .multiply(pct)
                    .divide(CIEN, 2, RoundingMode.HALF_UP);

            if (valor.signum() <= 0) {
                continue;
            }

            resultado.add(new ContratoConceptoDTO(
                    c.contratoConceptId(), c.empleadoId(), c.conceptoNominaId(),
                    c.nombreConcepto(), c.categoriaConcepto(), c.esSalario(), c.esIbc(),
                    valor, pct, c.valorPerfil()));
        }
        return resultado;
    }
}