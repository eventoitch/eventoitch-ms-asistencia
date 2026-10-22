package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DTO espejo de Inscripciones. estado: INSCRITO, CANCELADO o EN_LISTA_ESPERA. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class InscripcionDTO {

    private Long id;
    private Long eventoId;
    private Long estudianteId;
    private String estado;
}
