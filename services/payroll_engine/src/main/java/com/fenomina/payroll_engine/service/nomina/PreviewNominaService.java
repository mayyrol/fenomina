package com.fenomina.payroll_engine.service.nomina;

import com.fenomina.payroll_engine.dto.response.DesprendibleResponseDTO;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.EstadoProceso;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.exception.ProcesoYaCerradoException;
import com.fenomina.payroll_engine.exception.ValidacionNominaException;
import com.fenomina.payroll_engine.service.calculo.engine.CalculoNominaEngine;
import com.fenomina.payroll_engine.service.proceso.ProcesoLiquidacionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PreviewNominaService {

    private final ProcesoLiquidacionService procesoService;
    private final CalculoNominaEngine calculoNominaEngine;
    private final DesprendibleNominaService desprendibleNominaService;

    @Transactional
    public List<DesprendibleResponseDTO> previsualizar(
            Long procesoId,
            List<Long> empleadosSeleccionados,
            Map<Long, Integer> diasLaborados
    ) {
        // Se marca desde el inicio para que ningún camino pueda confirmar cambios
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();

        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        if (proceso.getTipoProceso() != TipoProceso.NOMINA_MENSUAL
                && proceso.getTipoProceso() != TipoProceso.NOMINA_QUINCENAL) {
            throw new ValidacionNominaException("procesoId",
                    "La previsualización solo aplica a nómina mensual y quincenal");
        }
        if (proceso.getEstadoProcNomina() != EstadoProceso.BORRADOR
                && proceso.getEstadoProcNomina() != EstadoProceso.CERRADO) {
            throw new ProcesoYaCerradoException(String.format(
                    "Solo se puede previsualizar un proceso en BORRADOR o CERRADO. " +
                            "Estado actual: %s", proceso.getEstadoProcNomina()));
        }

        log.info("Previsualizando nómina - proceso: {}", procesoId);
        calculoNominaEngine.liquidar(proceso, empleadosSeleccionados, diasLaborados);

        return desprendibleNominaService.construir(procesoId);
    }
}