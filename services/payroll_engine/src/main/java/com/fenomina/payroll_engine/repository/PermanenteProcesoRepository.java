package com.fenomina.payroll_engine.repository;

import com.fenomina.payroll_engine.entity.PermanenteProceso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PermanenteProcesoRepository extends JpaRepository<PermanenteProceso, Long> {

    List<PermanenteProceso> findByFkProcesoLiquiIdAndFkEmpleadoId(
            Long fkProcesoLiquiId, Long fkEmpleadoId);

    Optional<PermanenteProceso> findByFkProcesoLiquiIdAndFkEmpleadoIdAndFkContratoConcepId(
            Long fkProcesoLiquiId, Long fkEmpleadoId, Long fkContratoConcepId);
}