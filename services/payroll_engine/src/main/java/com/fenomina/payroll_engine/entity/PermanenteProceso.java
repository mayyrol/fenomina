package com.fenomina.payroll_engine.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "permanente_proceso", schema = "payroll")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermanenteProceso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "permanente_proceso_id")
    private Long permanenteProcesoId;

    @Column(name = "fk_proceso_liqui_id", nullable = false)
    private Long fkProcesoLiquiId;

    @Column(name = "fk_empleado_id", nullable = false)
    private Long fkEmpleadoId;

    @Column(name = "fk_contrato_concep_id", nullable = false)
    private Long fkContratoConcepId;

    @Column(name = "omitido", nullable = false)
    @Builder.Default
    private Boolean omitido = false;

    @Column(name = "porcentaje", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal porcentaje = new BigDecimal("100.00");

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by")
    private Long updatedBy;

    @PrePersist
    protected void onCreate() { this.createdAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { this.updatedAt = LocalDateTime.now(); }
}