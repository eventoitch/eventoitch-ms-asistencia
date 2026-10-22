package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DTO espejo de Eventos. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class EventoDTO {

    private Long idEvento;
    private String titulo;
    private String estado;
    private Integer estatus;
}
