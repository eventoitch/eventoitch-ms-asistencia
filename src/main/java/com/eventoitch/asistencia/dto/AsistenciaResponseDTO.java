package com.eventoitch.asistencia.dto;

import com.eventoitch.asistencia.entity.MetodoValidacion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AsistenciaResponseDTO {

    private Long idAsistencia;
    private Long inscripcionId;
    private Long eventoId;
    private Long estudianteId;
    private LocalDateTime fechaHoraEntrada;
    private MetodoValidacion metodoValidacion;
    private Boolean asistio;
    private Integer estatus;
}
