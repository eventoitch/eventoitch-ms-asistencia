package com.eventoitch.asistencia.repository;

import com.eventoitch.asistencia.dto.InscripcionDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Lee la tabla inscripciones de la BD de Inscripciones (solo lectura, consulta parametrizada). */
@Repository
public class InscripcionDbRepository {

    private final JdbcTemplate jdbc;
    private final String sql;

    public InscripcionDbRepository(@Qualifier("inscripcionesJdbcTemplate") JdbcTemplate jdbc,
                                   @Value("${externo.inscripciones.schema}") String schema) {
        // El schema sale de configuracion, no del usuario; se valida para que no pueda inyectar SQL.
        if (!schema.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Nombre de schema invalido para Inscripciones: " + schema);
        }
        this.jdbc = jdbc;
        this.sql = "SELECT id, evento_id AS eventoId, estudiante_id AS estudianteId, estado FROM `"
                + schema + "`.inscripciones WHERE id = ?";
    }

    public Optional<InscripcionDTO> findById(Long id) {
        return jdbc.query(sql,
                (rs, rowNum) -> new InscripcionDTO(rs.getLong("id"), rs.getLong("eventoId"),
                        rs.getLong("estudianteId"), rs.getString("estado")),
                id).stream().findFirst();
    }
}
