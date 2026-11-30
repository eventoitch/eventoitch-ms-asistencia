package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/** DTO espejo de Eventos. agendas puede venir null si Agenda no responde. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoDTO {

    private Long idEvento;
    private String titulo;
    private String estado;
    private Integer estatus;
    private List<AgendaDTO> agendas;
    /** Null = automatico segun la duracion. */
    private Integer porcentajeAsistenciaMinimo;
    private String ciclo;
}
