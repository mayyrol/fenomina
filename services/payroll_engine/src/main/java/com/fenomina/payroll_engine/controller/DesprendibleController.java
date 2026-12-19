package com.fenomina.payroll_engine.controller;

import com.fenomina.payroll_engine.client.dto.ParametroGeneralDTO;
import com.fenomina.payroll_engine.dto.response.DesprendiblePrestacionResponseDTO;
import com.fenomina.payroll_engine.dto.response.DesprendibleResponseDTO;
import com.fenomina.payroll_engine.dto.response.EnvioDesprendibleResponseDTO;
import com.fenomina.payroll_engine.dto.response.PreviewEnvioResponseDTO;
import com.fenomina.payroll_engine.entity.*;
import com.fenomina.payroll_engine.repository.CabeceraLiquiPrestacionRepository;
import com.fenomina.payroll_engine.repository.DetalleLiquiPrestacionRepository;
import com.fenomina.payroll_engine.security.SecurityUtils;
import com.fenomina.payroll_engine.service.proceso.EnvioDesprendibleService;
import com.fenomina.payroll_engine.service.proceso.ProcesoLiquidacionService;
import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.ConceptoNominaDTO;
import com.fenomina.payroll_engine.client.dto.EmpleadoDTO;
import com.fenomina.payroll_engine.repository.NominaCabeceraRepository;
import com.fenomina.payroll_engine.repository.ReporteNominaDetalleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/payroll/desprendibles")
@RequiredArgsConstructor
@Slf4j
public class DesprendibleController {

    private final ProcesoLiquidacionService procesoService;
    private final NominaCabeceraRepository nominaCabeceraRepository;
    private final ReporteNominaDetalleRepository reporteNominaDetalleRepository;
    private final MasterDataClientWrapper masterDataClient;
    private final CabeceraLiquiPrestacionRepository cabeceraLiquiPrestacionRepository;
    private final DetalleLiquiPrestacionRepository detalleLiquiPrestacionRepository;
    private final EnvioDesprendibleService envioDesprendibleService;

    @GetMapping("/nomina/{procesoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<List<DesprendibleResponseDTO>> getDesprendiblesNomina(
            @PathVariable("procesoId") Long procesoId
    ) {
        log.debug("Generando desprendibles nómina - proceso: {}", procesoId);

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

        return ResponseEntity.ok(desprendibles);
    }

    @GetMapping("/prima/{procesoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<List<DesprendiblePrestacionResponseDTO>> getDesprendiblesPrima(
            @PathVariable("procesoId") Long procesoId
    ) {
        log.debug("Generando desprendibles prima - proceso: {}", procesoId);

        return ResponseEntity.ok(
                buildDesprendiblesPrestacion(procesoId, "PRIMA_SEMESTRAL")
        );
    }

    @GetMapping("/cesantias/{procesoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<List<DesprendiblePrestacionResponseDTO>> getDesprendiblesCesantias(
            @PathVariable("procesoId") Long procesoId
    ) {
        log.debug("Generando desprendibles cesantías - proceso: {}", procesoId);

        return ResponseEntity.ok(
                buildDesprendiblesPrestacion(procesoId, "CESANTIAS_ANUAL")
        );
    }

    @GetMapping("/intereses-cesantias/{procesoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<List<DesprendiblePrestacionResponseDTO>> getDesprendiblesIntereses(
            @PathVariable("procesoId") Long procesoId
    ) {
        log.debug("Generando desprendibles intereses cesantías - proceso: {}", procesoId);

        return ResponseEntity.ok(
                buildDesprendiblesPrestacion(procesoId, "INTERESES_CESANTIAS_ANUAL")
        );
    }

    private List<DesprendiblePrestacionResponseDTO> buildDesprendiblesPrestacion(
            Long procesoId,
            String tipoPrestacion
    ) {
        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        List<EmpleadoDTO> empleados = masterDataClient
                .findEmpleadosActivos(proceso.getFkIdEmpresa());

        Map<Long, EmpleadoDTO> empleadosPorId = empleados.stream()
                .collect(Collectors.toMap(EmpleadoDTO::empleadoId, e -> e));

        CabeceraLiquiPrestacion cabecera = cabeceraLiquiPrestacionRepository
                .findByFkProcesoLiquiId(procesoId)
                .orElseThrow(() -> new com.fenomina.payroll_engine.exception
                        .ProcesoLiquidacionNotFoundException(
                        String.format("No existe cabecera de prestación para proceso %d",
                                procesoId)
                ));

        List<DetalleLiquiPrestacion> detalles = detalleLiquiPrestacionRepository
                .findByFkCabeLiquiPrestacionId(cabecera.getCabeLiquiPrestacionId());

        List<ParametroGeneralDTO> parametros = masterDataClient.findAllParametros();

        BigDecimal auxTransporte = parametros.stream()
                .filter(p -> "AUXILIO_TRANSPORTE".equals(p.nombreParamGeneral()))
                .filter(p -> !p.fechaParamGeneral().isAfter(proceso.getFechaFinPeriodo()))
                .max(java.util.Comparator.comparing(ParametroGeneralDTO::fechaParamGeneral))
                .map(ParametroGeneralDTO::valorParamGeneral)
                .orElse(java.math.BigDecimal.ZERO);

        return detalles.stream()
                .map(detalle -> {
                    EmpleadoDTO empleado = empleadosPorId.get(detalle.getFkEmpleadoId());
                    BigDecimal auxTransporteEmpleado = empleado != null
                            && Boolean.TRUE.equals(empleado.tieneAuxTransporte())
                            ? auxTransporte
                            : java.math.BigDecimal.ZERO;

                    return DesprendiblePrestacionResponseDTO.builder()
                            .cabeLiquiPrestacionId(cabecera.getCabeLiquiPrestacionId())
                            .empleadoId(detalle.getFkEmpleadoId())
                            .nombresEmpleado(empleado != null
                                    ? empleado.nombresEmp() : "N/A")
                            .apellidosEmpleado(empleado != null
                                    ? empleado.apellidosEmp() : "N/A")
                            .documentoEmpleado(empleado != null
                                    ? empleado.documentoEmp() : "N/A")
                            .fondoCesantias(empleado != null ? empleado.fondoCesantiasEmp() : "N/A")
                            .anio(cabecera.getAnioLiquiPrestacion())
                            .periodo(cabecera.getPeriodoLiquiPrestacion())
                            .fechaInicioCorte(detalle.getFechaInicioCorteEmp())
                            .fechaFinCorte(detalle.getFechaFinCorteEmp())
                            .diasLiquidados(detalle.getDiasLiquidadosInt())
                            .salarioBase(detalle.getSalarioFijoMomento())
                            .auxTransporte(auxTransporteEmpleado)
                            .baseLiquidacion(detalle.getBaseLiquiTotal())
                            .valorPrestacion(detalle.getValorNetaPresta())
                            .valorInteresesCesantias(detalle.getValorIntCesantias())
                            .tipoPrestacion(tipoPrestacion)
                            .auxTransporte(detalle.getPromedioAuxTransporte() != null
                                    ? detalle.getPromedioAuxTransporte()
                                    : java.math.BigDecimal.ZERO)
                            .cargoEmpleado(empleado != null ? empleado.cargoEmp() : "N/A")
                            .build();
                })
                .toList();
    }

    @GetMapping("/prima/preview/{empresaId}/empleado/{empleadoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<Map<String, Object>> getPreviewPrimaEmpleado(
            @PathVariable("empresaId") Long empresaId,
            @PathVariable("empleadoId") Long empleadoId,
            @RequestParam("semestre") Integer semestre,
            @RequestParam("anio") Integer anio
    ) {
        log.debug("Preview prima - empresa: {}, empleado: {}, semestre: {}, anio: {}",
                empresaId, empleadoId, semestre, anio);

        LocalDate fechaInicio = semestre == 1
                ? LocalDate.of(anio, 1, 1)
                : LocalDate.of(anio, 7, 1);
        LocalDate fechaFin = semestre == 1
                ? LocalDate.of(anio, 6, 30)
                : LocalDate.of(anio, 12, 31);

        // Cabeceras de nóminas pagadas del empleado en el semestre
        List<NominaCabecera> cabeceras = nominaCabeceraRepository
                .findNominasDelSemestre(empleadoId, empresaId, fechaInicio, fechaFin);

        // Sumar días laborados (concepto ID=1)
        int diasLaborados = cabeceras.stream()
                .mapToInt(cabecera -> {
                    List<ReporteNominaDetalle> detalles = reporteNominaDetalleRepository
                            .findByFkCabecNominaId(cabecera.getCabecNominaId());
                    return detalles.stream()
                            .filter(d -> d.getFkConcepNominaId() == 1L)
                            .mapToInt(d -> d.getCantidadConcept() != null
                                    ? d.getCantidadConcept().intValue() : 0)
                            .sum();
                })
                .sum();

        int diasLnr = cabeceras.stream()
                .mapToInt(cabecera -> {
                    List<ReporteNominaDetalle> detalles = reporteNominaDetalleRepository
                            .findByFkCabecNominaId(cabecera.getCabecNominaId());
                    return detalles.stream()
                            .filter(d -> d.getFkConcepNominaId() != null && d.getFkConcepNominaId().equals(15L))
                            .mapToInt(d -> d.getCantidadConcept() != null ? d.getCantidadConcept().intValue() : 0)
                            .sum();
                })
                .sum();

        int diasParaFormula = Math.max(0, diasLaborados - diasLnr);

        // Conceptos variables del semestre (excluir salario base, deducciones y aportes patronales)
        List<Long> CONCEPTOS_EXCLUIDOS = List.of(1L, 16L, 22L, 23L, 32L, 33L, 34L, 35L, 36L,
                37L, 38L, 39L, 40L, 41L, 42L, 43L, 44L, 45L, 46L, 47L);

        List<ConceptoNominaDTO> todosConceptos = masterDataClient.findAllConceptosNomina();
        Map<Long, ConceptoNominaDTO> conceptosPorId = todosConceptos.stream()
                .collect(Collectors.toMap(ConceptoNominaDTO::concepNominaId, c -> c));

        List<Map<String, Object>> novedades = cabeceras.stream()
                .flatMap(cabecera -> {
                    List<ReporteNominaDetalle> detalles = reporteNominaDetalleRepository
                            .findByFkCabecNominaId(cabecera.getCabecNominaId());
                    return detalles.stream()
                            .filter(d -> !CONCEPTOS_EXCLUIDOS.contains(d.getFkConcepNominaId()))
                            .map(d -> {
                                ConceptoNominaDTO concepto = conceptosPorId
                                        .get(d.getFkConcepNominaId());
                                return Map.<String, Object>of(
                                        "nombreConcepto", concepto != null
                                                ? concepto.nombreConcepNomina() : "N/A",
                                        "valorResultado", d.getValorResultConcept() != null
                                                ? d.getValorResultConcept() : BigDecimal.ZERO,
                                        "cantidad", d.getCantidadConcept() != null
                                                ? d.getCantidadConcept() : BigDecimal.ZERO,
                                        "periodo", cabecera.getPeriodoCotiNomina(),
                                        "anio", cabecera.getAnioCabecNomina()
                                );
                            });
                })
                .toList();

        return ResponseEntity.ok(Map.of(
                "diasLaborados", diasLaborados,
                "diasParaFormula", diasParaFormula,
                "novedades", novedades,
                "fechaInicio", fechaInicio.toString(),
                "fechaFin", fechaFin.toString()
        ));
    }

    // Conceptos que no se listan: el salario y el auxilio van aparte; los demás no son base
    private static final java.util.Set<String> NO_BASE_CESANTIAS = java.util.Set.of(
            "Salario días trabajados",
            "Auxilio de transporte",
            "Beneficios o extralegales no salariales",
            "Otro concepto a devenir no salarial",
            "Otros pagos que no constituyen salario permanente",
            "Bonificaciones ocasionales o por mera liberalidad");

    private static final java.util.Set<Long> IDS_DIAS_BASE =
            java.util.Set.of(1L, 2L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L);

    // Solo visualización: no calcula ni guarda ninguna liquidación
    @GetMapping("/cesantias/preview/{empresaId}/empleado/{empleadoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<Map<String, Object>> getPreviewCesantiasEmpleado(
            @PathVariable("empresaId") Long empresaId,
            @PathVariable("empleadoId") Long empleadoId,
            @RequestParam("anio") Integer anio
    ) {
        log.debug("Preview cesantías - empresa: {}, empleado: {}, anio: {}", empresaId, empleadoId, anio);

        // Nóminas pagadas del año, igual que la liquidación
        List<NominaCabecera> cabeceras = nominaCabeceraRepository.findNominasDelSemestre(
                empleadoId, empresaId, LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31));

        Map<Long, ConceptoNominaDTO> conceptosPorId = masterDataClient.findAllConceptosNomina()
                .stream()
                .collect(Collectors.toMap(ConceptoNominaDTO::concepNominaId, c -> c));

        int diasLaborados = 0;
        int diasLnr = 0;
        List<Map<String, Object>> conceptos = new java.util.ArrayList<>();

        for (NominaCabecera cabecera : cabeceras) {
            for (ReporteNominaDetalle d : reporteNominaDetalleRepository
                    .findByFkCabecNominaId(cabecera.getCabecNominaId())) {

                Long conceptoId = d.getFkConcepNominaId();
                if (conceptoId == null) continue;

                int cantidad = d.getCantidadConcept() != null ? d.getCantidadConcept().intValue() : 0;
                if (IDS_DIAS_BASE.contains(conceptoId)) diasLaborados += cantidad;
                if (conceptoId == 15L) diasLnr += cantidad;

                ConceptoNominaDTO concepto = conceptosPorId.get(conceptoId);
                if (concepto == null
                        || !"DEVENGO".equals(concepto.categoriaConcNomina())
                        || NO_BASE_CESANTIAS.contains(concepto.nombreConcepNomina())) {
                    continue;
                }

                conceptos.add(Map.of(
                        "nombreConcepto", concepto.nombreConcepNomina(),
                        "valorResultado", d.getValorResultConcept() != null
                                ? d.getValorResultConcept() : BigDecimal.ZERO,
                        "cantidad", d.getCantidadConcept() != null
                                ? d.getCantidadConcept() : BigDecimal.ZERO,
                        "periodo", cabecera.getPeriodoCotiNomina(),
                        "anio", cabecera.getAnioCabecNomina()
                ));
            }
        }

        int diasParaFormula = Math.max(0, Math.min(diasLaborados, 360) - diasLnr);

        return ResponseEntity.ok(Map.of(
                "diasParaFormula", diasParaFormula,
                "novedades", conceptos
        ));
    }


    @GetMapping("/{procesoId}/preview-envio")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<PreviewEnvioResponseDTO> previewEnvio(
            @PathVariable("procesoId") Long procesoId
    ) {
        log.debug("Generando preview de envío - proceso: {}", procesoId);
        return ResponseEntity.ok(envioDesprendibleService.obtenerPreview(procesoId));
    }

    @PostMapping(value = "/{procesoId}/enviar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<EnvioDesprendibleResponseDTO> enviarDesprendibles(
            @PathVariable("procesoId") Long procesoId,
            @RequestPart("desprendiblePdf") MultipartFile desprendiblePdf
    ) {
        Long usuarioId = SecurityUtils.getCurrentUserId();
        log.info("Solicitud de envío de desprendibles - proceso: {}, usuario: {}", procesoId, usuarioId);

        EnvioDesprendibleResponseDTO response =
                envioDesprendibleService.enviar(procesoId, usuarioId, desprendiblePdf);

        return ResponseEntity.ok(response);
    }
}
