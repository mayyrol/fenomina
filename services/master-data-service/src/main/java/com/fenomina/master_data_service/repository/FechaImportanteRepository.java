package com.fenomina.master_data_service.repository;

import com.fenomina.master_data_service.entity.FechaImportante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FechaImportanteRepository extends JpaRepository<FechaImportante, Long> {

    @Query("SELECT f FROM FechaImportante f WHERE f.deletedAt IS NULL ORDER BY f.fechaImportanteId")
    List<FechaImportante> findAllActive();

    @Query("SELECT f FROM FechaImportante f WHERE f.fechaImportanteId = :id AND f.deletedAt IS NULL")
    Optional<FechaImportante> findByIdActive(@Param("id") Long id);
}