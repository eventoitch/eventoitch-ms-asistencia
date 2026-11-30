package com.eventoitch.asistencia.dto;

import java.util.List;

/** Inscrito a un evento con su avance hacia la constancia. */
public record InscritoDetalleDTO(Long id, Long eventoId, Long estudianteId, String estado,
                                 int diasAsistidos, int diasDelEvento, double porcentaje, int porcentajeMinimo,
                                 boolean cumple, boolean definitivo, List<RegistroDiaDTO> registros) {
}
