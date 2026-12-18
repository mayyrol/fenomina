package com.fenomina.payroll_engine.service.permanente;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.ConceptoNominaDTO;
import com.fenomina.payroll_engine.client.dto.ContratoConceptoDTO;
import com.fenomina.payroll_engine.client.dto.EmpleadoDTO;
import com.fenomina.payroll_engine.domain.vo.ConceptosPermanentes;
import com.fenomina.payroll_engine.dto.request.PermanenteProcesoRequestDTO;
import com.fenomina.payroll_engine.dto.response.PermanenteProcesoResponseDTO;
import com.fenomina.payroll_engine.dto.response.PermanentesEmpleadoResponseDTO;
import com.fenomina.payroll_engine.entity.PermanenteProceso;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.EstadoProceso;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.exception.ProcesoLiquidacionNotFoundException;
import com.fenomina.payroll_engine.exception.ProcesoYaCerradoException;
import com.fenomina.payroll_engine.exception.ValidacionNominaException;
import com.fenomina.payroll_engine.repository.NovedadRepository;
import com.fenomina.payroll_engine.repository.PermanenteProcesoRepository;
import com.fenomina.payroll_engine.repository.ProcesoLiquidacionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PermanenteProcesoService {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final ProcesoLiquidacionRepository procesoRepository;
    private final PermanenteProcesoRepository permanenteProcesoRepository;
    private final NovedadRepository novedadRepository;
    private final MasterDataClientWrapper masterDataClient;

    @Transactional(readOnly = true)
    public PermanentesEmpleadoResponseDTO consultar(Long procesoId, Long empleadoId) {
        ProcesoLiquidacion proceso = obtenerProceso(procesoId);

        if (!esNominaPeriodica(proceso)) {
            return new PermanentesEmpleadoResponseDTO(List.of(), List.of());
        }

        EmpleadoDTO empleado = obtenerEmpleado(proceso, empleadoId);
        Map<Long, ConceptoNominaDTO> conceptosPorId = catalogo();

        Map<Long, PermanenteProceso> ajustes = permanenteProcesoRepository
                .findByFkProcesoLiquiIdAndFkEmpleadoId(procesoId, empleadoId)
                .stream()
                .collect(Collectors.toMap(
                        PermanenteProceso::getFkContratoConcepId, Function.identity()));

        List<PermanenteProcesoResponseDTO> filas = masterDataClient
                .findPermanentesByEmpleado(empleadoId, conceptosPorId)
                .stream()
                .map(c -> aDto(c, ajustes.get(c.contratoConceptId())))
                .toList();

        return new PermanentesEmpleadoResponseDTO(
                filas, advertencias(proceso, empleado, filas, conceptosPorId));
    }

    @Transactional
    public PermanenteProcesoResponseDTO actualizar(
            Long procesoId,
            Long empleadoId,
            Long contratoConceptId,
            PermanenteProcesoRequestDTO request,
            Long usuarioId
    ) {
        ProcesoLiquidacion proceso = obtenerProceso(procesoId);

        if (proceso.getEstadoProcNomina() != EstadoProceso.BORRADOR) {
            throw new ProcesoYaCerradoException(String.format(
                    "No se pueden modificar los conceptos permanentes de un proceso en estado %s. " +
                            "El proceso debe estar en BORRADOR", proceso.getEstadoProcNomina()));
        }
        if (!esNominaPeriodica(proceso)) {
            throw new ValidacionNominaException("procesoId",
                    "Los conceptos permanentes solo aplican a nómina mensual y quincenal");
        }
        if (request.porcentaje() == null && request.omitido() == null) {
            throw new ValidacionNominaException("porcentaje",
                    "Debe indicar el porcentaje o si el concepto se omite en este proceso");
        }

        obtenerEmpleado(proceso, empleadoId);

        ContratoConceptoDTO concepto = masterDataClient
                .findPermanentesByEmpleado(empleadoId, catalogo())
                .stream()
                .filter(c -> c.contratoConceptId().equals(contratoConceptId))
                .findFirst()
                .orElseThrow(() -> new ValidacionNominaException("contratoConceptId",
                        "El concepto permanente no existe para este empleado"));

        PermanenteProceso ajuste = permanenteProcesoRepository
                .findByFkProcesoLiquiIdAndFkEmpleadoIdAndFkContratoConcepId(
                        procesoId, empleadoId, contratoConceptId)
                .orElseGet(() -> PermanenteProceso.builder()
                        .fkProcesoLiquiId(procesoId)
                        .fkEmpleadoId(empleadoId)
                        .fkContratoConcepId(contratoConceptId)
                        .createdBy(usuarioId)
                        .build());

        if (request.porcentaje() != null) {
            BigDecimal pct = request.porcentaje().setScale(2, RoundingMode.HALF_UP);
            if (pct.signum() <= 0 || pct.compareTo(CIEN) > 0) {
                throw new ValidacionNominaException("porcentaje",
                        "El porcentaje debe ser mayor a 0 y menor o igual a 100");
            }
            ajuste.setPorcentaje(pct);
        }
        if (request.omitido() != null) {
            ajuste.setOmitido(request.omitido());
        }
        ajuste.setUpdatedBy(usuarioId);

        // Si queda en su estado por defecto (100% y sin omitir) no se guarda nada
        boolean porDefecto = !Boolean.TRUE.equals(ajuste.getOmitido())
                && ajuste.getPorcentaje().compareTo(CIEN) == 0;
        if (porDefecto) {
            if (ajuste.getPermanenteProcesoId() != null) {
                permanenteProcesoRepository.delete(ajuste);
            }
            return aDto(concepto, null);
        }

        return aDto(concepto, permanenteProcesoRepository.save(ajuste));
    }

    // --- Helpers ---

    private PermanenteProcesoResponseDTO aDto(ContratoConceptoDTO c, PermanenteProceso ajuste) {
        boolean omitido = ajuste != null && Boolean.TRUE.equals(ajuste.getOmitido());
        BigDecimal pct = (ajuste != null && ajuste.getPorcentaje() != null)
                ? ajuste.getPorcentaje() : CIEN.setScale(2);
        BigDecimal aplicado = omitido
                ? BigDecimal.ZERO.setScale(2)
                : c.valorPerfil().multiply(pct).divide(CIEN, 2, RoundingMode.HALF_UP);

        return new PermanenteProcesoResponseDTO(
                c.contratoConceptId(), c.conceptoNominaId(), c.nombreConcepto(),
                c.categoriaConcepto(), c.esSalario(), c.valorPerfil(), pct, aplicado, omitido);
    }

    private List<String> advertencias(
            ProcesoLiquidacion proceso,
            EmpleadoDTO empleado,
            List<PermanenteProcesoResponseDTO> filas,
            Map<Long, ConceptoNominaDTO> conceptosPorId
    ) {
        List<String> advertencias = new ArrayList<>();

        boolean retencionActiva = filas.stream().anyMatch(f -> !f.omitido()
                && ConceptosPermanentes.RETENCION_FUENTE.equals(f.nombreConcepto()));

        if (retencionActiva) {
            boolean hayNovedadRetencion = novedadRepository
                    .findByFkEmpleadoIdAndProcesoLiquid(
                            empleado.empleadoId(), proceso.getProcesoLiquiId())
                    .stream()
                    .map(n -> conceptosPorId.get(n.getFkConcepNominaId()))
                    .anyMatch(c -> c != null
                            && ConceptosPermanentes.RETENCION_FUENTE.equals(c.nombreConcepNomina()));

            if (hayNovedadRetencion) {
                advertencias.add("Este empleado tiene una retención en la fuente permanente y " +
                        "también una novedad manual de retención en este proceso. " +
                        "Se descontarán ambas.");
            }
        }

        if (Boolean.TRUE.equals(empleado.esSalarioIntegral())) {
            filas.stream()
                    .filter(f -> !f.omitido())
                    .filter(f -> ConceptosPermanentes.OTROS_PAGOS_SALARIO.equals(f.nombreConcepto())
                            || ConceptosPermanentes.OTROS_PAGOS_NO_SALARIO.equals(f.nombreConcepto()))
                    .forEach(f -> advertencias.add(String.format(
                            "El empleado tiene salario integral. El concepto '%s' se pagará, " +
                                    "pero no se incorpora al IBC (calculado sobre el 70%% del " +
                                    "salario integral) ni genera prestaciones.",
                            f.nombreConcepto())));
        }

        return advertencias;
    }

    private boolean esNominaPeriodica(ProcesoLiquidacion proceso) {
        return proceso.getTipoProceso() == TipoProceso.NOMINA_MENSUAL
                || proceso.getTipoProceso() == TipoProceso.NOMINA_QUINCENAL;
    }

    private ProcesoLiquidacion obtenerProceso(Long procesoId) {
        return procesoRepository.findById(procesoId)
                .orElseThrow(() -> new ProcesoLiquidacionNotFoundException(
                        String.format("Proceso de liquidación no encontrado: %d", procesoId)));
    }

    private EmpleadoDTO obtenerEmpleado(ProcesoLiquidacion proceso, Long empleadoId) {
        return masterDataClient.findEmpleadosActivos(proceso.getFkIdEmpresa()).stream()
                .filter(e -> e.empleadoId().equals(empleadoId))
                .findFirst()
                .orElseThrow(() -> new ValidacionNominaException("empleadoId",
                        "El empleado no existe o no pertenece a la empresa del proceso"));
    }

    private Map<Long, ConceptoNominaDTO> catalogo() {
        return masterDataClient.findAllConceptosNomina().stream()
                .collect(Collectors.toMap(ConceptoNominaDTO::concepNominaId, c -> c));
    }
}