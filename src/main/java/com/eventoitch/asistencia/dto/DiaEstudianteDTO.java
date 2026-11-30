package com.eventoitch.asistencia.dto;

import java.time.LocalDate;

/** Situacion del estudiante en un dia del evento. */
public record DiaEstudianteDTO(LocalDate fecha, Situacion situacion) {

    public enum Situacion { PRESENTE, FALTA, PENDIENTE }
}
