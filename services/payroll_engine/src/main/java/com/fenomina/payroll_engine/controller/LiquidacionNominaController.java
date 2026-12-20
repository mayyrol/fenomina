package com.fenomina.payroll_engine.controller;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.EmpleadoDTO;
import com.fenomina.payroll_engine.dto.request.LiquidarNominaRequestDTO;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.exception.ValidacionNominaException;
import com.fenomina.payroll_engine.service.calculo.engine.CalculoNominaEngine;
import com.fenomina.payroll_engine.service.proceso.ProcesoLiquidacionService;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.EstadoProceso;
import com.fenomina.payroll_engine.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.fenomina.payroll_engine.dto.response.DesprendibleResponseDTO;
import com.fenomina.payroll_engine.service.nomina.PreviewNominaService;
import com.fenomina.payroll_engine.exception.ProcesoYaCerradoException;
import com.fenomina.payroll_engine.dto.response.ProcesoEmpleadoResponseDTO;
import com.fenomina.payroll_engine.service.proceso.ProcesoEmpleadoService;
import java.util.HashMap;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payroll/liquidacion")
@RequiredArgsConstructor
@Slf4j
public class LiquidacionNominaController {

    private final CalculoNominaEngine calculoNominaEngine;
    private final ProcesoLiquidacionService procesoService;
    private final MasterDataClientWrapper masterDataClient;
    private final PreviewNominaService previewNominaService;
    private final ProcesoEmpleadoService procesoEmpleadoService;

    @PostMapping("/nomina/{procesoId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<Map<String, String>> liquidarNomina(
            @PathVariable("procesoId") Long procesoId,
            @Valid @RequestBody LiquidarNominaRequestDTO request
    ) {
        Long usuarioId = SecurityUtils.getCurrentUserId();
        log.info("Liquidando nómina - proceso: {}, usuario: {}", procesoId, usuarioId);

        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        // Antes de calcular: el motor y el cambio de estado son transacciones separadas
        if (proceso.getEstadoProcNomina() != EstadoProceso.CERRADO) {
            throw new ProcesoYaCerradoException(String.format(
                    "Solo se puede liquidar un proceso en estado CERRADO. Estado actual: %s",
                    proceso.getEstadoProcNomina()));
        }

        validarSolicitud(proceso, request);

        calculoNominaEngine.liquidar(
                proceso,
                request.empleadosSeleccionados(),
                request.diasLaborados()
        );

        procesoService.cambiarEstado(
                procesoId,
                EstadoProceso.PENDIENTE_PAGO,
                usuarioId
        );

        return ResponseEntity.ok(Map.of(
                "mensaje", "Nómina liquidada exitosamente",
                "estado", EstadoProceso.PENDIENTE_PAGO.name()
        ));
    }

    // Devuelve los desprendibles tal como quedarian, sin guardar nada ni cambiar el estado
    @PostMapping("/nomina/{procesoId}/preview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<List<DesprendibleResponseDTO>> previsualizarNomina(
            @PathVariable("procesoId") Long procesoId,
            @Valid @RequestBody LiquidarNominaRequestDTO request
    ) {
        validarSolicitud(procesoService.findById(procesoId), request);

        return ResponseEntity.ok(previewNominaService.previsualizar(
                procesoId,
                request.empleadosSeleccionados(),
                request.diasLaborados()
        ));
    }

    @GetMapping("/nomina/{procesoId}/preview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'AUDITOR')")
    public ResponseEntity<List<DesprendibleResponseDTO>> previsualizarNominaCerrada(
            @PathVariable("procesoId") Long procesoId
    ) {
        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        if (proceso.getEstadoProcNomina() != EstadoProceso.CERRADO) {
            throw new ProcesoYaCerradoException(String.format(
                    "Solo se puede consultar la vista previa de un proceso CERRADO. " +
                            "Estado actual: %s", proceso.getEstadoProcNomina()));
        }

        List<ProcesoEmpleadoResponseDTO> guardados =
                procesoEmpleadoService.consultar(procesoId);

        List<Long> empleados = guardados.stream()
                .map(ProcesoEmpleadoResponseDTO::empleadoId)
                .toList();

        Map<Long, Integer> diasLaborados = new HashMap<>();
        guardados.stream()
                .filter(e -> e.diasLaborados() != null)
                .forEach(e -> diasLaborados.put(e.empleadoId(), e.diasLaborados()));

        validarSolicitud(proceso,
                new LiquidarNominaRequestDTO(empleados, diasLaborados));

        return ResponseEntity.ok(previewNominaService.previsualizar(
                procesoId, empleados, diasLaborados));
    }


    private void validarSolicitud(
            ProcesoLiquidacion proceso,
            LiquidarNominaRequestDTO request
    ) {
        if (request.empleadosSeleccionados().isEmpty()) {
            throw new ValidacionNominaException(
                    "empleadosSeleccionados", "Debe incluir al menos un empleado");
        }

        for (Long empId : request.empleadosSeleccionados()) {
            if (request.diasLaborados().get(empId) == null) {
                throw new ValidacionNominaException("diasLaborados", String.format(
                        "El empleado ID %d no tiene días laborados registrados. " +
                                "Abre los desprendibles del proceso y revísalos", empId));
            }
        }
        // Validación 3: fecha de ingreso del empleado no puede ser
        // posterior a la fecha fin del periodo
        List<EmpleadoDTO> empleadosActivos = masterDataClient
                .findEmpleadosActivos(proceso.getFkIdEmpresa());

        Map<Long, EmpleadoDTO> empleadosPorId = empleadosActivos.stream()
                .collect(java.util.stream.Collectors.toMap(
                        EmpleadoDTO::empleadoId, e -> e
                ));

        for (Long empId : request.empleadosSeleccionados()) {
            EmpleadoDTO empleado = empleadosPorId.get(empId);
            if (empleado != null &&
                    empleado.fechaIngresoEmp() != null &&
                    empleado.fechaIngresoEmp().isAfter(proceso.getFechaFinPeriodo())) {
                throw new ValidacionNominaException(
                        "empleadosSeleccionados",
                        String.format(
                                "El empleado %s %s tiene fecha de ingreso %s, " +
                                        "que es posterior al periodo a liquidar (%s). " +
                                        "No puede incluirse en este proceso",
                                empleado.nombresEmp(),
                                empleado.apellidosEmp(),
                                empleado.fechaIngresoEmp(),
                                proceso.getFechaFinPeriodo()
                        )
                );
            }
        }

        // Validación 5: días laborados no deben superar el máximo
        // según tipo de proceso
        boolean esQuincenal = proceso.getTipoProceso() ==
                TipoProceso.NOMINA_QUINCENAL;
        int maxDias = esQuincenal ? 15 : 30;

        for (Map.Entry<Long, Integer> entry :
                request.diasLaborados().entrySet()) {
            Integer dias = entry.getValue();
            if (dias != null && dias > maxDias) {
                EmpleadoDTO empleado = empleadosPorId.get(entry.getKey());
                String nombreEmp = empleado != null
                        ? empleado.nombresEmp() + " " + empleado.apellidosEmp()
                        : "ID " + entry.getKey();
                throw new ValidacionNominaException(
                        "diasLaborados",
                        String.format(
                                "El empleado %s tiene %d días laborados, " +
                                        "que supera el máximo de %d días para %s",
                                nombreEmp,
                                dias,
                                maxDias,
                                esQuincenal ? "nómina quincenal" : "nómina mensual"
                        )
                );
            }
            if (dias != null && dias < 0) {
                throw new ValidacionNominaException(
                        "diasLaborados",
                        String.format(
                                "Los días laborados del empleado ID %d " +
                                        "deben ser un valor mayor a cero",
                                entry.getKey()
                        )
                );
            }
        }
    }
}