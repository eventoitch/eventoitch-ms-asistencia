package com.eventoitch.asistencia.service;

import com.eventoitch.asistencia.dto.AsistenciaRequestDTO;
import com.eventoitch.asistencia.dto.AsistenciaResponseDTO;
import com.eventoitch.asistencia.dto.ResumenAsistenciaDTO;

import java.util.List;

public interface AsistenciaService {

    AsistenciaResponseDTO registrar(AsistenciaRequestDTO request);

    AsistenciaResponseDTO getById(Long idAsistencia);

    List<AsistenciaResponseDTO> getByEvento(Long eventoId);

    List<AsistenciaResponseDTO> getByEstudiante(Long estudianteId);

    ResumenAsistenciaDTO getResumenEvento(Long eventoId);

    /** Inscripciones vigentes del evento: los unicos que pueden registrar asistencia. */
    List<com.eventoitch.asistencia.dto.InscripcionDTO> getInscritosEvento(Long eventoId);

    AsistenciaResponseDTO corregirAsistio(Long idAsistencia, boolean asistio);

    void delete(Long idAsistencia);
}
