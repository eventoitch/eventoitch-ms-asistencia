package com.eventoitch.asistencia.exception;

import java.time.Instant;
import java.util.List;

/**
 * Formato de error común (ESTANDARES.md, sección 6).
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String mensaje,
        String ruta,
        List<Object> detalles) {
}
