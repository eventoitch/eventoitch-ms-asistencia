package com.eventoitch.asistencia.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

/** Controlador solo para las pruebas de SeguridadJwtTest. */
@RestController
class RecursoPruebaController {

    @GetMapping("/api/v1/prueba")
    String recurso(@AuthenticationPrincipal Jwt jwt) {
        return jwt.<Number>getClaim("usuarioId").toString();
    }

    @PostMapping("/api/v1/prueba")
    @PreAuthorize("hasRole('ORGANIZADOR')")
    String crear() {
        return "ok";
    }

    @GetMapping("/api/v1/interno/prueba")
    String interno() {
        return "ok";
    }
}
