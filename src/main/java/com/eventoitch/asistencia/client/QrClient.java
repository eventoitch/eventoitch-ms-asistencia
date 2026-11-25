package com.eventoitch.asistencia.client;

import com.eventoitch.asistencia.dto.QrValidacionRequestDTO;
import com.eventoitch.asistencia.dto.QrValidacionResponseDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

// Sin url se resuelve por nombre en Eureka (MS-QR). QR_URL solo se usa para forzar una URL fija.
@FeignClient(name = "ms-qr", url = "${qr.service.url:}")
public interface QrClient {

    @PostMapping(value = "api/v1/codigos-qr/validaciones")
    QrValidacionResponseDTO validar(@RequestBody QrValidacionRequestDTO request);
}
