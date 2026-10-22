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

    @NotNull(message = "inscripcionId es obligatorio")
    private Long inscripcionId;

    @NotNull(message = "metodoValidacion es obligatorio (QR o MANUAL)")
    private MetodoValidacion metodoValidacion;

    /** Obligatorio cuando el metodo es QR: el hash que viene en el codigo escaneado. */
    private String codigoHash;
}
