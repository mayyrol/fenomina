package com.fenomina.master_data_service.repository;

import com.fenomina.master_data_service.entity.CalendarioCumpleanos;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CalendarioCumpleanosRepository extends JpaRepository<CalendarioCumpleanos, Long> {

    Optional<CalendarioCumpleanos> findFirstByOrderByCalendarioIdAsc();
}