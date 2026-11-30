package com.eventoitch.asistencia.service;

import com.eventoitch.asistencia.dto.AgendaDTO;
import com.eventoitch.asistencia.dto.DiaEstudianteDTO;
import com.eventoitch.asistencia.dto.DiaEstudianteDTO.Situacion;
import com.eventoitch.asistencia.dto.EventoDTO;
import com.eventoitch.asistencia.dto.RegistroDiaDTO;
import com.eventoitch.asistencia.entity.Asistencia;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Regla unica del avance hacia la constancia: la usan el detalle de inscritos y la vista del estudiante. */
public final class AvanceAsistencia {

    public record Avance(int diasAsistidos, int diasDelEvento, double porcentaje, int porcentajeMinimo,
                         boolean cumple, boolean definitivo, List<DiaEstudianteDTO> dias,
                         List<RegistroDiaDTO> registros) {
    }

    private AvanceAsistencia() {
    }

    /** El % que capturo el organizador; si no capturo: 3 dias 66, 4 dias 75, cualquier otra duracion 70. */
    public static int porcentajeMinimo(Integer capturado, int diasDelEvento) {
        if (capturado != null) {
            return capturado;
        }
        return switch (diasDelEvento) {
            case 3 -> 66;
            case 4 -> 75;
            default -> 70;
        };
    }

    /**
     * @param evento    con sus agendas (no null)
     * @param registros asistencias de UNA inscripcion
     */
    public static Avance calcular(EventoDTO evento, List<Asistencia> registros, LocalDateTime ahora) {
        NavigableMap<LocalDate, LocalTime> dias = diasConHoraDeCierre(evento.getAgendas());
        // Solo cuentan registros activos de dias del evento que ya llegaron (hay datos viejos con fechas futuras).
        List<RegistroDiaDTO> validos = registros.stream()
                .filter(a -> a.getEstatus() == 1 && Boolean.TRUE.equals(a.getAsistio()))
                .filter(a -> dias.containsKey(a.getFecha()) && !a.getFecha().isAfter(ahora.toLocalDate()))
                .sorted(java.util.Comparator.comparing(Asistencia::getFecha))
                .map(a -> new RegistroDiaDTO(a.getFecha(), a.getFechaHoraEntrada().toLocalTime(), a.getMetodoValidacion()))
                .toList();
        List<LocalDate> presentes = validos.stream().map(RegistroDiaDTO::fecha).distinct().toList();

        List<DiaEstudianteDTO> detalle = dias.entrySet().stream()
                .map(d -> new DiaEstudianteDTO(d.getKey(), presentes.contains(d.getKey()) ? Situacion.PRESENTE
                        : ahora.isAfter(d.getKey().atTime(d.getValue())) ? Situacion.FALTA : Situacion.PENDIENTE))
                .toList();

        int total = dias.size();
        int asistidos = presentes.size();
        int minimo = porcentajeMinimo(evento.getPorcentajeAsistenciaMinimo(), total);
        // Se compara con enteros y el % mostrado se trunca: nunca aparenta cumplir sin cumplir.
        boolean cumple = total > 0 && !"CANCELADO".equals(evento.getEstado()) && asistidos * 100 >= minimo * total;
        double porcentaje = total == 0 ? 0 : (asistidos * 1000 / total) / 10.0;
        boolean definitivo = total > 0 && ahora.isAfter(dias.lastKey().atTime(dias.lastEntry().getValue()));
        return new Avance(asistidos, total, porcentaje, minimo, cumple, definitivo, detalle, validos);
    }

    /** Cada dia de las programaciones con la hora a la que termina el ultimo bloque de ese dia. */
    private static NavigableMap<LocalDate, LocalTime> diasConHoraDeCierre(List<AgendaDTO> agendas) {
        NavigableMap<LocalDate, LocalTime> dias = new TreeMap<>();
        for (AgendaDTO a : agendas) {
            if (a.getFechaInicio() == null) {
                continue;
            }
            LocalDate fin = a.getFechaFin() != null ? a.getFechaFin() : a.getFechaInicio();
            LocalTime cierre = a.getHoraFin() != null ? a.getHoraFin() : LocalTime.MAX;
            for (LocalDate d = a.getFechaInicio(); !d.isAfter(fin); d = d.plusDays(1)) {
                dias.merge(d, cierre, (x, y) -> x.isAfter(y) ? x : y);
            }
        }
        return dias;
    }
}
