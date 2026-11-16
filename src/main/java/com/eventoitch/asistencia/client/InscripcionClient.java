package com.eventoitch.asistencia.client;

import com.eventoitch.asistencia.dto.InscripcionDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "inscripciones", url = "${inscripciones.service.url:}")
public interface InscripcionClient {

    @GetMapping(value = "api/inscripciones/{id}")
    InscripcionDTO getInscripcionById(@PathVariable("id") Long id);
}
