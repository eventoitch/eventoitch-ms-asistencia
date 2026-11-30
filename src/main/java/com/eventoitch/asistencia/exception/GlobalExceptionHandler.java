package com.eventoitch.asistencia.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

/**
 * Responde todos los errores con el formato comun (ESTANDARES.md, seccion 6). La clase base cubre los de Spring MVC
 * y los {@code ResponseStatusException} del negocio; los 401 y 403 de los filtros llegan por
 * {@code ManejadorErroresSeguridad}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /** Un error de validacion de un campo del cuerpo. */
    public record Detalle(String campo, String mensaje) {
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode codigo, WebRequest request) {
        HttpStatus estado = HttpStatus.valueOf(codigo.value());
        String mensaje = "La petición no se pudo procesar: " + estado.getReasonPhrase();
        List<Object> detalles = List.of();
        if (e instanceof ResponseStatusException negocio && negocio.getReason() != null) {
            mensaje = negocio.getReason();
        } else if (e instanceof MethodArgumentNotValidException invalido) {
            mensaje = "La petición tiene datos inválidos";
            detalles = invalido.getBindingResult().getFieldErrors().stream()
                    .<Object>map(c -> new Detalle(c.getField(), c.getDefaultMessage())).toList();
        } else if (estado == HttpStatus.BAD_REQUEST) {
            mensaje = "La petición está mal formada o tiene valores no válidos";
        }
        String ruta = ((ServletWebRequest) request).getRequest().getRequestURI();
        return ResponseEntity.status(estado).headers(headers).body(cuerpo(estado, mensaje, ruta, detalles));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> noAutenticado(AuthenticationException e, HttpServletRequest request) {
        return responder(HttpStatus.UNAUTHORIZED, "Se requiere un access token válido", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException e, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, "No tiene permisos para realizar esta operación", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> conflictoDeDatos(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("Conflicto de datos en {}: {}", request.getRequestURI(), e.getMessage());
        return responder(HttpStatus.CONFLICT, "Los datos entran en conflicto con otro registro", request);
    }

    /** El detalle solo va al log: no se exponen trazas ni errores internos. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> inesperado(Exception e, HttpServletRequest request) {
        log.error("Error no controlado en {}", request.getRequestURI(), e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error interno en el servidor", request);
    }

    private ResponseEntity<ErrorResponse> responder(HttpStatus estado, String mensaje, HttpServletRequest request) {
        return ResponseEntity.status(estado).body(cuerpo(estado, mensaje, request.getRequestURI(), List.of()));
    }

    private ErrorResponse cuerpo(HttpStatus estado, String mensaje, String ruta, List<Object> detalles) {
        return new ErrorResponse(Instant.now(), estado.value(), estado.getReasonPhrase(), mensaje, ruta, detalles);
    }
}
