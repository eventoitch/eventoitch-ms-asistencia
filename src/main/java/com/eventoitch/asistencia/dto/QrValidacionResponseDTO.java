package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Respuesta de Codigo QR: valido = existe, no expiro y no se habia usado (lo marca como usado). */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class QrValidacionResponseDTO {

    private boolean valido;
    private String mensaje;
}
