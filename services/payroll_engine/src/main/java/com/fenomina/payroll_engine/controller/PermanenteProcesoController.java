package com.fenomina.payroll_engine.controller;

import com.fenomina.payroll_engine.dto.request.PermanenteProcesoRequestDTO;
import com.fenomina.payroll_engine.dto.response.PermanenteProcesoResponseDTO;
import com.fenomina.payroll_engine.dto.response.PermanentesEmpleadoResponseDTO;
import com.fenomina.payroll_engine.security.SecurityUtils;
import com.fenomina.payroll_engine.service.permanente.PermanenteProcesoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payroll/procesos/{procesoId}/empleados/{empleadoId}/permanentes")
@RequiredArgsConstructor
@Slf4j
public class PermanenteProcesoController {

    private final PermanenteProcesoService permanenteProcesoService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<PermanentesEmpleadoResponseDTO> consultar(
            @PathVariable("procesoId") Long procesoId,
            @PathVariable("empleadoId") Long empleadoId
    ) {
        log.debug("Consultando permanentes - proceso: {}, empleado: {}", procesoId, empleadoId);
        return ResponseEntity.ok(permanenteProcesoService.consultar(procesoId, empleadoId));
    }

    @PutMapping("/{contratoConceptId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<PermanenteProcesoResponseDTO> actualizar(
            @PathVariable("procesoId") Long procesoId,
            @PathVariable("empleadoId") Long empleadoId,
            @PathVariable("contratoConceptId") Long contratoConceptId,
            @Valid @RequestBody PermanenteProcesoRequestDTO request
    ) {
        Long usuarioId = SecurityUtils.getCurrentUserId();
        log.info("Ajustando permanente - proceso: {}, empleado: {}, concepto: {}",
                procesoId, empleadoId, contratoConceptId);
        return ResponseEntity.ok(permanenteProcesoService.actualizar(
                procesoId, empleadoId, contratoConceptId, request, usuarioId));
    }
}