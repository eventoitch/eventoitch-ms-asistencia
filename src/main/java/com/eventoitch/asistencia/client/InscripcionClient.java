package com.eventoitch.asistencia.client;

import com.eventoitch.asistencia.dto.InscripcionDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "inscripciones", url = "${inscripciones.service.url:}")
public interface InscripcionClient {

    @GetMapping(value = "api/inscripciones/{id}")
    InscripcionDTO getInscripcionById(@PathVariable("id") Long id);

    /** Inscripciones del evento en cualquier estado. Inscripciones solo lo permite a ORGANIZADOR y ADMINISTRADOR. */
    @GetMapping(value = "api/inscripciones/evento/{eventoId}")
    List<InscripcionDTO> getByEvento(@PathVariable("eventoId") Long eventoId);

    /** Inscripciones del estudiante en cualquier estado. Lo permite al propio estudiante y al personal. */
    @GetMapping(value = "api/inscripciones/estudiante/{estudianteId}")
    List<InscripcionDTO> getByEstudiante(@PathVariable("estudianteId") Long estudianteId);
}
