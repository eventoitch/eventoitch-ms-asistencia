package com.eventoitch.asistencia.repository;

import com.eventoitch.asistencia.dto.InscripcionDTO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Lee la tabla inscripciones de la BD de Inscripciones (solo lectura, consulta parametrizada). */
@Repository
public class InscripcionDbRepository {

    private final JdbcTemplate jdbc;
    private final String sql;
    private final String sqlPorEventoEstudiante;
    private final String sqlInscritosPorEvento;
    private final String sqlInscritasPorEstudiante;

    public InscripcionDbRepository(@Qualifier("inscripcionesJdbcTemplate") JdbcTemplate jdbc,
                                   @Value("${externo.inscripciones.schema}") String schema) {
        // El schema sale de configuracion, no del usuario; se valida para que no pueda inyectar SQL.
        if (!schema.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Nombre de schema invalido para Inscripciones: " + schema);
        }
        this.jdbc = jdbc;
        this.sqlPorEventoEstudiante = "SELECT id, evento_id AS eventoId, estudiante_id AS estudianteId, estado FROM `"
                + schema + "`.inscripciones WHERE evento_id = ? AND estudiante_id = ? "
                + "ORDER BY (estado = 'INSCRITO') DESC, id DESC";
        this.sqlInscritosPorEvento = "SELECT id, evento_id AS eventoId, estudiante_id AS estudianteId, estado FROM `"
                + schema + "`.inscripciones WHERE evento_id = ? AND estado = 'INSCRITO' ORDER BY id";
        this.sqlInscritasPorEstudiante = "SELECT id, evento_id AS eventoId, estudiante_id AS estudianteId, estado FROM `"
                + schema + "`.inscripciones WHERE estudiante_id = ? AND estado = 'INSCRITO' ORDER BY id";
        this.sql = "SELECT id, evento_id AS eventoId, estudiante_id AS estudianteId, estado FROM `"
                + schema + "`.inscripciones WHERE id = ?";
    }

    public Optional<InscripcionDTO> findById(Long id) {
        return jdbc.query(sql,
                (rs, rowNum) -> new InscripcionDTO(rs.getLong("id"), rs.getLong("eventoId"),
                        rs.getLong("estudianteId"), rs.getString("estado")),
                id).stream().findFirst();
    }

    /** Inscripciones vigentes (INSCRITO) de un evento. */
    public List<InscripcionDTO> findInscritosByEvento(Long eventoId) {
        return jdbc.query(sqlInscritosPorEvento,
                (rs, rowNum) -> new InscripcionDTO(rs.getLong("id"), rs.getLong("eventoId"),
                        rs.getLong("estudianteId"), rs.getString("estado")),
                eventoId);
    }

    /** Inscripciones vigentes (INSCRITO) de un estudiante. */
    public List<InscripcionDTO> findInscritasByEstudiante(Long estudianteId) {
        return jdbc.query(sqlInscritasPorEstudiante,
                (rs, rowNum) -> new InscripcionDTO(rs.getLong("id"), rs.getLong("eventoId"),
                        rs.getLong("estudianteId"), rs.getString("estado")),
                estudianteId);
    }

    /** Inscripcion de un estudiante a un evento; si hay varias, prefiere la INSCRITO. */
    public Optional<InscripcionDTO> findByEventoAndEstudiante(Long eventoId, Long estudianteId) {
        return jdbc.query(sqlPorEventoEstudiante,
                (rs, rowNum) -> new InscripcionDTO(rs.getLong("id"), rs.getLong("eventoId"),
                        rs.getLong("estudianteId"), rs.getString("estado")),
                eventoId, estudianteId).stream().findFirst();
    }
}
