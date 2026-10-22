package com.eventoitch.asistencia.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Metrica por evento; la consume Reportes. */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ResumenAsistenciaDTO {

    private Long eventoId;
    private long totalAsistentes;
}
