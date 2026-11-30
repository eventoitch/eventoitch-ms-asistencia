package com.eventoitch.asistencia.dto;

import com.eventoitch.asistencia.entity.MetodoValidacion;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AsistenciaRequestDTO {

    /** Opcional si se manda eventoId + estudianteId (la inscripcion se busca sola). */
    private Long inscripcionId;

    /** Alternativa a inscripcionId: junto con estudianteId identifica la inscripcion. */
    private Long eventoId;

    private Long estudianteId;

    @NotNull(message = "metodoValidacion es obligatorio (QR o MANUAL)")
    private MetodoValidacion metodoValidacion;

    /** Obligatorio cuando el metodo es QR: el hash que viene en el codigo escaneado. */
    private String codigoHash;

    /** Opcional. Solo se registra el dia en curso: si se manda otra fecha se rechaza. */
    private java.time.LocalDate fecha;
}
