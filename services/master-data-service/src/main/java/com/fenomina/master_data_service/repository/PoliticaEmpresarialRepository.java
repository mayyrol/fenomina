package com.fenomina.master_data_service.repository;

import com.fenomina.master_data_service.entity.PoliticaEmpresarial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PoliticaEmpresarialRepository extends JpaRepository<PoliticaEmpresarial, Long> {

    @Query("SELECT p FROM PoliticaEmpresarial p WHERE p.deletedAt IS NULL ORDER BY p.politicaId")
    List<PoliticaEmpresarial> findAllActive();

    @Query("SELECT p FROM PoliticaEmpresarial p WHERE p.politicaId = :id AND p.deletedAt IS NULL")
    Optional<PoliticaEmpresarial> findByIdActive(@Param("id") Long id);
}