package com.eventoitch.asistencia.dto;

import com.eventoitch.asistencia.entity.MetodoValidacion;

import java.time.LocalDate;
import java.time.LocalTime;

/** Un dia en el que si hubo asistencia. */
public record RegistroDiaDTO(LocalDate fecha, LocalTime horaEntrada, MetodoValidacion metodo) {
}
