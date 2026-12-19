package com.fenomina.payroll_engine.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "proceso_empleado", schema = "payroll")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcesoEmpleado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "proceso_empleado_id")
    private Long procesoEmpleadoId;

    @Column(name = "fk_proceso_liqui_id", nullable = false)
    private Long fkProcesoLiquiId;

    @Column(name = "fk_empleado_id", nullable = false)
    private Long fkEmpleadoId;

    @Column(name = "dias_laborados")
    private Integer diasLaborados;
}