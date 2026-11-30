package com.eventoitch.asistencia.service;

import com.eventoitch.asistencia.dto.AsistenciaRequestDTO;
import com.eventoitch.asistencia.dto.AsistenciaResponseDTO;
import com.eventoitch.asistencia.dto.ResumenAsistenciaDTO;

import java.util.List;

public interface AsistenciaService {

    AsistenciaResponseDTO registrar(AsistenciaRequestDTO request);

    AsistenciaResponseDTO getById(Long idAsistencia);

    List<AsistenciaResponseDTO> getByEvento(Long eventoId);

    /** Eventos donde esta inscrito, con su situacion por dia (aunque no tenga ningun registro). */
    List<com.eventoitch.asistencia.dto.EventoEstudianteDTO> getByEstudiante(Long estudianteId);

    ResumenAsistenciaDTO getResumenEvento(Long eventoId);

    /** Inscritos vigentes del evento con su avance hacia la constancia. */
    List<com.eventoitch.asistencia.dto.InscritoDetalleDTO> getInscritosEvento(Long eventoId);

    AsistenciaResponseDTO corregirAsistio(Long idAsistencia, boolean asistio);

    void delete(Long idAsistencia);
}
