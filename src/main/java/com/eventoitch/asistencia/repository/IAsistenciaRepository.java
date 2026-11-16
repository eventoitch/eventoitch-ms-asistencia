package com.eventoitch.asistencia.repository;

import com.eventoitch.asistencia.entity.Asistencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IAsistenciaRepository extends JpaRepository<Asistencia, Long> {

    /** Todos los dias de una inscripcion (activos e inactivos). */
    List<Asistencia> findByInscripcionId(Long inscripcionId);

    List<Asistencia> findByEventoIdAndEstatus(Long eventoId, Integer estatus);

    List<Asistencia> findByEstudianteIdAndEstatus(Long estudianteId, Integer estatus);

    /** Personas distintas que asistieron a algun dia del evento (un evento de 3 dias cuenta 1 por persona). */
    @Query("select count(distinct a.inscripcionId) from Asistencia a "
            + "where a.eventoId = :eventoId and a.asistio = true and a.estatus = 1")
    long contarInscripcionesAsistentes(@Param("eventoId") Long eventoId);
}
