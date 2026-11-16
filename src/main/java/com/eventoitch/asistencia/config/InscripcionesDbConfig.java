package com.eventoitch.asistencia.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Conexion a la base de datos de Inscripciones (de un companero), separada de la nuestra.
 * No es un DataSource bean: asi Spring Boot sigue usando solo nuestra conexion principal.
 */
@Configuration
public class InscripcionesDbConfig {

    @Bean
    public JdbcTemplate inscripcionesJdbcTemplate(
            @Value("${externo.inscripciones.host}") String host,
            @Value("${externo.inscripciones.port}") int port,
            @Value("${externo.inscripciones.user}") String user,
            @Value("${externo.inscripciones.password}") String password,
            @Value("${externo.inscripciones.ssl-mode}") String sslMode) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("inscripciones-db");
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/?sslMode=" + sslMode);
        ds.setUsername(user);
        ds.setPassword(password);
        ds.setMaximumPoolSize(3);
        return new JdbcTemplate(ds);
    }
}
