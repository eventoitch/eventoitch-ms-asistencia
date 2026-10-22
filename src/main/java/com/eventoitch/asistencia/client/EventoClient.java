package com.eventoitch.asistencia.client;

import com.eventoitch.asistencia.dto.EventoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "eventos", url = "${eventos.service.url:}")
public interface EventoClient {

    @GetMapping(value = "api/evento/{idEvento}")
    EventoDTO getEventoById(@PathVariable("idEvento") Long idEvento);
}
