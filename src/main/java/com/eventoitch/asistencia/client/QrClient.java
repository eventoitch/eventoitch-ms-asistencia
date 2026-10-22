package com.eventoitch.asistencia.client;

import com.eventoitch.asistencia.dto.QrValidacionRequestDTO;
import com.eventoitch.asistencia.dto.QrValidacionResponseDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "codigo-qr", url = "${qr.service.url:}")
public interface QrClient {

    @PostMapping(value = "api/qr/validar")
    QrValidacionResponseDTO validar(@RequestBody QrValidacionRequestDTO request);
}
