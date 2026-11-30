package com.eventoitch.asistencia.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** DTO espejo de Agenda: solo los campos necesarios para saber en que dias y horas se realiza el evento. */
@JsonIgnoreProperties(ignoreUnknown = true)
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AgendaDTO {

    private Long idAgenda;
    private LocalDate fechaInicio;
    /** Puede venir null si la programacion dura un solo dia. */
    private LocalDate fechaFin;
    private LocalTime horaInicio;
    private LocalTime horaFin;
}
