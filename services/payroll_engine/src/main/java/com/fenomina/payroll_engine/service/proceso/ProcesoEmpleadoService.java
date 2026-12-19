package com.fenomina.payroll_engine.service.proceso;

import com.fenomina.payroll_engine.client.MasterDataClientWrapper;
import com.fenomina.payroll_engine.client.dto.EmpleadoDTO;
import com.fenomina.payroll_engine.dto.request.ProcesoEmpleadoRequestDTO;
import com.fenomina.payroll_engine.dto.response.ProcesoEmpleadoResponseDTO;
import com.fenomina.payroll_engine.entity.ProcesoEmpleado;
import com.fenomina.payroll_engine.entity.ProcesoLiquidacion;
import com.fenomina.payroll_engine.enums.EstadoProceso;
import com.fenomina.payroll_engine.enums.TipoProceso;
import com.fenomina.payroll_engine.exception.ProcesoYaCerradoException;
import com.fenomina.payroll_engine.exception.ValidacionNominaException;
import com.fenomina.payroll_engine.repository.ProcesoEmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProcesoEmpleadoService {

    private final ProcesoEmpleadoRepository procesoEmpleadoRepository;
    private final ProcesoLiquidacionService procesoService;
    private final MasterDataClientWrapper masterDataClient;

    @Transactional(readOnly = true)
    public List<ProcesoEmpleadoResponseDTO> consultar(Long procesoId) {
        return procesoEmpleadoRepository
                .findByFkProcesoLiquiIdOrderByFkEmpleadoId(procesoId)
                .stream()
                .map(pe -> new ProcesoEmpleadoResponseDTO(
                        pe.getFkEmpleadoId(), pe.getDiasLaborados()))
                .toList();
    }

    @Transactional
    public List<ProcesoEmpleadoResponseDTO> reemplazar(
            Long procesoId, List<ProcesoEmpleadoRequestDTO> empleados) {

        ProcesoLiquidacion proceso = procesoService.findById(procesoId);
        validarProceso(proceso);
        validarEmpleados(proceso, empleados);

        procesoEmpleadoRepository.eliminarPorProceso(procesoId);
        procesoEmpleadoRepository.saveAll(empleados.stream()
                .map(e -> ProcesoEmpleado.builder()
                        .fkProcesoLiquiId(procesoId)
                        .fkEmpleadoId(e.empleadoId())
                        .diasLaborados(e.diasLaborados())
                        .build())
                .toList());

        return consultar(procesoId);
    }

    private void validarProceso(ProcesoLiquidacion proceso) {
        if (proceso.getTipoProceso() != TipoProceso.NOMINA_MENSUAL
                && proceso.getTipoProceso() != TipoProceso.NOMINA_QUINCENAL) {
            throw new ValidacionNominaException("procesoId",
                    "La selección de empleados solo aplica a nómina mensual y quincenal");
        }
        if (proceso.getEstadoProcNomina() != EstadoProceso.BORRADOR) {
            throw new ProcesoYaCerradoException(String.format(
                    "No se pueden modificar los empleados de un proceso en estado %s. " +
                            "El proceso debe estar en BORRADOR", proceso.getEstadoProcNomina()));
        }
    }

    private void validarEmpleados(
            ProcesoLiquidacion proceso, List<ProcesoEmpleadoRequestDTO> empleados) {

        // Se aceptan los empleados activos de la empresa y los que ya estaban en el proceso
        Set<Long> permitidos = masterDataClient
                .findEmpleadosActivos(proceso.getFkIdEmpresa())
                .stream()
                .map(EmpleadoDTO::empleadoId)
                .collect(Collectors.toCollection(HashSet::new));
        procesoEmpleadoRepository
                .findByFkProcesoLiquiIdOrderByFkEmpleadoId(proceso.getProcesoLiquiId())
                .forEach(pe -> permitidos.add(pe.getFkEmpleadoId()));

        Set<Long> vistos = new HashSet<>();
        for (ProcesoEmpleadoRequestDTO e : empleados) {
            if (!permitidos.contains(e.empleadoId())) {
                throw new ValidacionNominaException("empleados", String.format(
                        "El empleado %d no existe o no pertenece a la empresa del proceso",
                        e.empleadoId()));
            }
            if (!vistos.add(e.empleadoId())) {
                throw new ValidacionNominaException("empleados", String.format(
                        "El empleado %d está repetido", e.empleadoId()));
            }
        }
    }
}