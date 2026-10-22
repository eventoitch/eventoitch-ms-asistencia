package com.eventoitch.asistencia.repository;

import com.eventoitch.asistencia.entity.Asistencia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IAsistenciaRepository extends JpaRepository<Asistencia, Long> {

    Optional<Asistencia> findByInscripcionId(Long inscripcionId);

    List<Asistencia> findByEventoIdAndEstatus(Long eventoId, Integer estatus);

    List<Asistencia> findByEstudianteIdAndEstatus(Long estudianteId, Integer estatus);

    long countByEventoIdAndAsistioAndEstatus(Long eventoId, Boolean asistio, Integer estatus);
}
