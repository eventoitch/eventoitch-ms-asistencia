package com.eventoitch.asistencia.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Hora local del plantel: no depende de la zona del servidor o del contenedor (que suele ser UTC). */
@Configuration
public class RelojConfig {

    @Bean
    Clock reloj(@Value("${app.zona-horaria}") String zona) {
        return Clock.system(ZoneId.of(zona));
    }
}
