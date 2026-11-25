package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body de ms-qr POST /api/v1/codigos-qr/validaciones: el texto leido del QR. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class QrValidacionRequestDTO {

    private String codigo;
}
