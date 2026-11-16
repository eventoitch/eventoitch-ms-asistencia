package com.eventoitch.asistencia.mapper;

import com.eventoitch.asistencia.dto.AsistenciaResponseDTO;
import com.eventoitch.asistencia.entity.Asistencia;

public class AsistenciaMapper {

    private AsistenciaMapper() {
    }

    public static AsistenciaResponseDTO mapToAsistenciaResponseDTO(Asistencia asistencia) {
        return AsistenciaResponseDTO.builder()
                .idAsistencia(asistencia.getIdAsistencia())
                .inscripcionId(asistencia.getInscripcionId())
                .eventoId(asistencia.getEventoId())
                .estudianteId(asistencia.getEstudianteId())
                .fecha(asistencia.getFecha())
                .fechaHoraEntrada(asistencia.getFechaHoraEntrada())
                .metodoValidacion(asistencia.getMetodoValidacion())
                .asistio(asistencia.getAsistio())
                .estatus(asistencia.getEstatus())
                .build();
    }
}
