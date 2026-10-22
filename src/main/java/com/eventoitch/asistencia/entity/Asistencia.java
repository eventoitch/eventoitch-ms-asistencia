package com.eventoitch.asistencia.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "asistencia", uniqueConstraints = @UniqueConstraint(columnNames = "inscripcionId"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Asistencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idAsistencia;

    /** Referencia debil al microservicio Inscripciones. */
    @Column(name = "inscripcionId", nullable = false)
    private Long inscripcionId;

    @Column(name = "eventoId", nullable = false)
    private Long eventoId;

    @Column(name = "estudianteId", nullable = false)
    private Long estudianteId;

    @Column(name = "fechaHoraEntrada", nullable = false)
    private LocalDateTime fechaHoraEntrada;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodoValidacion", nullable = false)
    private MetodoValidacion metodoValidacion;

    @Column(name = "asistio", nullable = false)
    private Boolean asistio;

    /** 1 = activo, 0 = inactivo (borrado logico). */
    @Column(name = "estatus", nullable = false)
    private Integer estatus;
}
