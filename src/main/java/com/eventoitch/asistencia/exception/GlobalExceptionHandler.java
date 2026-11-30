package com.eventoitch.asistencia.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

/**
 * Responde los errores de seguridad con el formato común. Los 401 y 403 de los filtros llegan aquí
 * por {@code ManejadorErroresSeguridad}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> noAutenticado(AuthenticationException e, HttpServletRequest request) {
        return responder(HttpStatus.UNAUTHORIZED, "Se requiere un access token válido", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException e, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, "No tiene permisos para realizar esta operación", request);
    }

    private ResponseEntity<ErrorResponse> responder(HttpStatus estado, String mensaje, HttpServletRequest request) {
        return ResponseEntity.status(estado).body(new ErrorResponse(
                Instant.now(), estado.value(), estado.getReasonPhrase(), mensaje, request.getRequestURI(), List.of()));
    }
}
