package com.eventoitch.asistencia.dto;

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
public class QrValidacionRequestDTO {

    private Long inscripcionId;
    private String codigoHash;
}
