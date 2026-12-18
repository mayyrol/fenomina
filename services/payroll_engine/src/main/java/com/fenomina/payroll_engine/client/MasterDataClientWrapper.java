package com.fenomina.payroll_engine.client;

import com.fenomina.payroll_engine.client.dto.*;
import com.fenomina.payroll_engine.domain.vo.ConceptosPermanentes;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class MasterDataClientWrapper {

    private static final String ESTADO_ACTIVO = "ACTIVO";

    @Value("${internal.api.key}")
    private String internalApiKey;

    private final MasterDataClient masterDataClient;

    public List<EmpleadoDTO> findEmpleadosActivos(Long empresaId) {
        return masterDataClient.findEmpleadosActivos(empresaId, ESTADO_ACTIVO, internalApiKey);
    }

    public List<ParametroGeneralDTO> findAllParametros() {
        return masterDataClient.findAllParametros(internalApiKey);
    }

    public List<ContratoConceptoDTO> findPermanentesByEmpleado(
            Long empleadoId,
            Map<Long, ConceptoNominaDTO> conceptosPorId
    ) {
        return masterDataClient.findConceptosContratoByEmpleado(empleadoId, internalApiKey)
                .stream()
                .filter(c -> c.conceptoNominaId() != null && c.valorFijo() != null)
                .map(c -> {
                    ConceptoNominaDTO cat = conceptosPorId.get(c.conceptoNominaId());
                    if (cat == null
                            || !ConceptosPermanentes.NOMBRES.contains(cat.nombreConcepNomina())) {
                        return null;   // 16, 18 y 20 quedan fuera: siguen sin liquidarse
                    }
                    return new ContratoConceptoDTO(
                            c.contratoConceptId(), c.empleadoId(), c.conceptoNominaId(),
                            cat.nombreConcepNomina(), cat.categoriaConcNomina(),
                            cat.esSalario(), cat.esIbc(),
                            c.valorFijo(), BigDecimal.valueOf(100), c.valorFijo());
                })
                .filter(Objects::nonNull)
                .toList();
    }

    public List<ConceptoNominaDTO> findAllConceptosNomina() {
        return masterDataClient.findAllConceptosNomina(internalApiKey);
    }

    public EmpresaDTO findEmpresaById(Long empresaId) {
        return masterDataClient.findEmpresaById(empresaId, internalApiKey);
    }
}
