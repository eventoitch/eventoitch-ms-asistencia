package com.eventoitch.asistencia.dto;

import java.util.List;

/** Un evento donde el estudiante esta inscrito, dia por dia. */
public record EventoEstudianteDTO(Long inscripcionId, Long eventoId, String titulo, String ciclo, String estadoEvento,
                                  int diasAsistidos, int diasDelEvento, double porcentaje, int porcentajeMinimo,
                                  boolean cumple, boolean definitivo, List<DiaEstudianteDTO> dias) {
}
