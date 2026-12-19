package com.fenomina.payroll_engine.controller;

import com.fenomina.payroll_engine.dto.request.ProcesoEmpleadosRequestDTO;
import com.fenomina.payroll_engine.dto.response.ProcesoEmpleadoResponseDTO;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.security.SecurityUtils;
import com.fenomina.payroll_engine.service.proceso.ProcesoEmpleadoService;
import com.fenomina.payroll_engine.service.proceso.ProcesoLiquidacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payroll/procesos/{procesoId}/empleados")
@RequiredArgsConstructor
@Slf4j
public class ProcesoEmpleadoController {

    private final ProcesoEmpleadoService procesoEmpleadoService;
    private final ProcesoLiquidacionService procesoService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH', 'CLIENTE_EMPRESA', 'AUDITOR')")
    public ResponseEntity<List<ProcesoEmpleadoResponseDTO>> consultar(
            @PathVariable("procesoId") Long procesoId
    ) {
        ProcesoLiquidacion proceso = procesoService.findById(procesoId);

        if ("CLIENTE_EMPRESA".equals(SecurityUtils.getCurrentUserRole())) {
            Long empresaIdUsuario = SecurityUtils.getCurrentUserEmpresaId();
            if (empresaIdUsuario == null || !proceso.getFkIdEmpresa().equals(empresaIdUsuario)) {
                throw new AccessDeniedException("No tiene acceso a este proceso");
            }
        }

        return ResponseEntity.ok(procesoEmpleadoService.consultar(procesoId));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'RRHH')")
    public ResponseEntity<List<ProcesoEmpleadoResponseDTO>> reemplazar(
            @PathVariable("procesoId") Long procesoId,
            @Valid @RequestBody ProcesoEmpleadosRequestDTO request
    ) {
        log.info("Guardando empleados del proceso: {}", procesoId);
        return ResponseEntity.ok(
                procesoEmpleadoService.reemplazar(procesoId, request.empleados()));
    }
}