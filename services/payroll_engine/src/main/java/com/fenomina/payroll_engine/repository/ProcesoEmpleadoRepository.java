package com.fenomina.payroll_engine.repository;

import com.fenomina.payroll_engine.entity.ProcesoEmpleado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProcesoEmpleadoRepository extends JpaRepository<ProcesoEmpleado, Long> {

    List<ProcesoEmpleado> findByFkProcesoLiquiIdOrderByFkEmpleadoId(Long fkProcesoLiquiId);

    // Borrado masivo: se ejecuta de inmediato, antes de los inserts que reemplazan la lista
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProcesoEmpleado pe WHERE pe.fkProcesoLiquiId = :procesoId")
    void eliminarPorProceso(@Param("procesoId") Long procesoId);
}