package com.eventoitch.asistencia.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Asistencia de una inscripcion a un dia del evento. Un evento de N dias genera N registros
 * por inscripcion (uno por fecha).
 */
@Entity
@Table(name = "asistencia", uniqueConstraints = @UniqueConstraint(columnNames = {"inscripcionId", "fecha"}))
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

    /** Dia del evento al que corresponde este registro. */
    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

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
