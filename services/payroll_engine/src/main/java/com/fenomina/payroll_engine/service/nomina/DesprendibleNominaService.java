package com.fenomina.payroll_engine.service.nomina;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.ConceptoNominaDTO;
import com.fenomina.payroll_engine.client.dto.EmpleadoDTO;
import com.fenomina.payroll_engine.dto.response.DesprendibleResponseDTO;
import com.fenomina.payroll_engine.entity.NominaCabecera;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.entity.ReporteNominaDetalle;
import com.fenomina.payroll_engine.repository.NominaCabeceraRepository;
import com.fenomina.payroll_engine.repository.ReporteNominaDetalleRepository;
import com.fenomina.payroll_engine.service.proceso.ProcesoLiquidacionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DesprendibleNominaService {

    private final ProcesoLiquidacionService procesoService;
    private final NominaCabeceraRepository nominaCabeceraRepository;
    private final ReporteNominaDetalleRepository reporteNominaDetalleRepository;
    private final MasterDataClientWrapper masterDataClient;

    public List<DesprendibleResponseDTO> construir(Long procesoId) {

        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        List<EmpleadoDTO> empleados = masterDataClient
                .findEmpleadosActivos(proceso.getFkIdEmpresa());

        Map<Long, EmpleadoDTO> empleadosPorId = empleados.stream()
                .collect(Collectors.toMap(EmpleadoDTO::empleadoId, e -> e));

        List<ConceptoNominaDTO> conceptos = masterDataClient.findAllConceptosNomina();

        Map<Long, ConceptoNominaDTO> conceptosPorId = conceptos.stream()
                .collect(Collectors.toMap(ConceptoNominaDTO::concepNominaId, c -> c));

        List<NominaCabecera> cabeceras = nominaCabeceraRepository
                .findByFkProcesoLiquiId(procesoId);

        List<DesprendibleResponseDTO> desprendibles = cabeceras.stream()
                .map(cabecera -> {
                    EmpleadoDTO empleado = empleadosPorId.get(cabecera.getFkEmpleadoId());

                    java.time.LocalDate fechaInicioProceso = proceso.getFechaInicioPeriodo();
                    java.time.LocalDate fechaIngresoEmp = empleado != null
                            ? empleado.fechaIngresoEmp() : null;
                    java.time.LocalDate fechaInicioCorteEmpleado =
                            (fechaIngresoEmp != null && fechaIngresoEmp.isAfter(fechaInicioProceso))
                                    ? fechaIngresoEmp
                                    : fechaInicioProceso;

                    List<ReporteNominaDetalle> detalles = reporteNominaDetalleRepository
                            .findByFkCabecNominaId(cabecera.getCabecNominaId());

                    BigDecimal salarioHistorico = detalles.stream()
                            .filter(d -> d.getFkConcepNominaId() != null
                                    && d.getFkConcepNominaId().equals(1L))
                            .map(ReporteNominaDetalle::getBaseCalculoConcept)
                            .filter(v -> v != null)
                            .findFirst()
                            .orElse(empleado != null ? empleado.salarioBascMensual() : null);

                    String advertenciaNoSalarial = null;
                    if (empleado != null) {
                        // Calcular exceso no salarial real
                        List<ReporteNominaDetalle> detallesEmpleado = detalles;

                        // Los permanentes (21 y 23) ya vienen en el detalle de la nómina,
                        // por eso el no salarial se toma completo del detalle.
                        BigDecimal totalNoSalarialNovedades = detallesEmpleado.stream()
                                .filter(d -> {
                                    ConceptoNominaDTO c = conceptosPorId.get(d.getFkConcepNominaId());
                                    return c != null
                                            && "DEVENGO".equals(c.categoriaConcNomina())
                                            && Boolean.FALSE.equals(c.esSalario())
                                            && Boolean.FALSE.equals(c.esIbc())
                                            && !"Bonificaciones ocasionales o por mera liberalidad"
                                            .equals(c.nombreConcepNomina())
                                            && !"Auxilio de transporte"
                                            .equals(c.nombreConcepNomina())
                                            && !"Vacaciones compensadas en dinero"
                                            .equals(c.nombreConcepNomina())
                                            && !"Cesantías".equals(c.nombreConcepNomina())
                                            && !"Prima de servicios".equals(c.nombreConcepNomina())
                                            && !"Intereses sobre las cesantías"
                                            .equals(c.nombreConcepNomina());
                                })
                                .map(d -> d.getValorResultConcept() != null
                                        ? d.getValorResultConcept() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                        BigDecimal totalNoSalarial = totalNoSalarialNovedades;

                        BigDecimal otrosPagosSalariales = detallesEmpleado.stream()
                                .filter(d -> {
                                    ConceptoNominaDTO c = conceptosPorId.get(d.getFkConcepNominaId());
                                    return c != null
                                            && com.fenomina.payroll_engine.domain.vo.ConceptosPermanentes
                                            .OTROS_PAGOS_SALARIO.equals(c.nombreConcepNomina());
                                })
                                .map(d -> d.getValorResultConcept() != null
                                        ? d.getValorResultConcept() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                        BigDecimal totalSalarial = empleado.salarioBascMensual()
                                .add(otrosPagosSalariales);
                        BigDecimal totalRemuneracion = totalSalarial.add(totalNoSalarial);

                        if (totalSalarial.compareTo(BigDecimal.ZERO) > 0
                                && totalNoSalarial.compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal limite = totalRemuneracion
                                    .multiply(new BigDecimal("0.40"))
                                    .setScale(2, java.math.RoundingMode.HALF_UP);
                            BigDecimal exceso = totalNoSalarial.subtract(limite);

                            log.debug("=== DEBUG TOPE 40% empleado {} ===", empleado.empleadoId());
                            log.debug("totalSalarial: {}", totalSalarial);
                            log.debug("totalNoSalarialNovedades: {}", totalNoSalarialNovedades);
                            log.debug("totalNoSalarial: {}", totalNoSalarial);
                            log.debug("totalRemuneracion: {}", totalRemuneracion);
                            log.debug("limite: {}", limite);
                            log.debug("exceso: {}", exceso);
                            log.debug("=====================================");

                            if (exceso.compareTo(BigDecimal.ZERO) > 0) {
                                advertenciaNoSalarial = String.format(
                                        "El IBC incluye $%s adicionales por exceso de pagos no salariales " +
                                                "sobre el límite del 40%% (Art. 30 Ley 1393 de 2010).",
                                        exceso.setScale(0, java.math.RoundingMode.HALF_UP)
                                );
                            }
                        }
                    }

                    return DesprendibleResponseDTO.builder()
                            .cabecNominaId(cabecera.getCabecNominaId())
                            .empleadoId(cabecera.getFkEmpleadoId())
                            .nombresEmpleado(empleado != null
                                    ? empleado.nombresEmp() : "N/A")
                            .apellidosEmpleado(empleado != null
                                    ? empleado.apellidosEmp() : "N/A")
                            .documentoEmpleado(empleado != null
                                    ? empleado.documentoEmp() : "N/A")
                            .salarioBasico(salarioHistorico)
                            .anio(cabecera.getAnioCabecNomina())
                            .fechaInicioCorteEmpleado(fechaInicioCorteEmpleado)
                            .periodo(cabecera.getPeriodoCotiNomina())
                            .totalDevengado(cabecera.getTotalDevengadoEmp())
                            .totalDeducciones(cabecera.getTotalDeduccionEmp())
                            .netoAPagar(cabecera.getNetoNominaEmp())
                            .advertenciaNoSalarial(advertenciaNoSalarial)
                            .conceptos(detalles.stream()
                                    .map(d -> {
                                        ConceptoNominaDTO concepto = conceptosPorId
                                                .get(d.getFkConcepNominaId());
                                        String unidadCantidad = null;
                                        if (d.getCantidadConcept() != null && concepto != null) {
                                            boolean esHoras = concepto.nombreConcepNomina() != null && (
                                                    concepto.nombreConcepNomina().startsWith("Hora extra") ||
                                                            concepto.nombreConcepNomina().startsWith("Recargo")
                                            );
                                            unidadCantidad = esHoras ? "horas" : "días";
                                        }
                                        return DesprendibleResponseDTO.ConceptoDetalleDTO
                                                .builder()
                                                .concepNominaId(d.getFkConcepNominaId())
                                                .nombreConcepto(concepto != null
                                                        ? concepto.nombreConcepNomina()
                                                        : "N/A")
                                                .categoria(concepto != null
                                                        ? concepto.categoriaConcNomina()
                                                        : "N/A")
                                                .cantidad(d.getCantidadConcept())
                                                .unidadCantidad(unidadCantidad)
                                                .baseCalculo(d.getBaseCalculoConcept())
                                                .valorResultado(d.getValorResultConcept())
                                                .observacion(d.getObservacionConcept())
                                                .build();
                                    })
                                    .toList())

                            .build();
                })
                .toList();

        return desprendibles;
    }
}
