package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Respuesta 200 de ms-qr al validar: el codigo ya quedo marcado como usado y dice a que inscripcion pertenece. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class QrValidacionResponseDTO {

    private Long codigoQrId;
    private Long inscripcionId;
    private Long estudianteId;
    private Instant fechaUso;
}
