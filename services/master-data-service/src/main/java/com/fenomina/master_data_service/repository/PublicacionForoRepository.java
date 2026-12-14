package com.fenomina.master_data_service.repository;

import com.fenomina.master_data_service.entity.PublicacionForo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface PublicacionForoRepository extends JpaRepository<PublicacionForo, Long> {

    @Query("""
            SELECT p FROM PublicacionForo p
            WHERE p.deletedAt IS NULL AND p.createdAt >= :desde AND p.createdAt < :hasta
            ORDER BY p.createdAt DESC, p.publicacionId DESC
            """)
    Page<PublicacionForo> findActiveBetween(@Param("desde") LocalDateTime desde,
                                            @Param("hasta") LocalDateTime hasta,
                                            Pageable pageable);

    @Query("SELECT p FROM PublicacionForo p WHERE p.publicacionId = :id AND p.deletedAt IS NULL")
    Optional<PublicacionForo> findByIdActive(@Param("id") Long id);
}