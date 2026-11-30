package com.eventoitch.asistencia.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Reenvía el header Authorization del usuario en las llamadas Feign a otros microservicios
 * (ESTANDARES.md, sección 7). Sin petición activa (p. ej. tareas programadas) no añade nada.
 */
@Configuration
public class FeignConfig {

    @Bean
    public RequestInterceptor reenviarAuthorization() {
        return template -> {
            RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
            if (atributos instanceof ServletRequestAttributes servlet) {
                String authorization = servlet.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                if (authorization != null) {
                    template.header(HttpHeaders.AUTHORIZATION, authorization);
                }
            }
        };
    }
}
