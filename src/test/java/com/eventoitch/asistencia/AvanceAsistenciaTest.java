package com.eventoitch.asistencia;

import com.eventoitch.asistencia.dto.AgendaDTO;
import com.eventoitch.asistencia.dto.DiaEstudianteDTO.Situacion;
import com.eventoitch.asistencia.dto.EventoDTO;
import com.eventoitch.asistencia.entity.Asistencia;
import com.eventoitch.asistencia.entity.MetodoValidacion;
import com.eventoitch.asistencia.service.AvanceAsistencia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class AvanceAsistenciaTest {

    private static final LocalDate DIA1 = LocalDate.of(2027, 3, 1);

    private static EventoDTO evento(int dias, Integer porcentaje, String estado) {
        return new EventoDTO(5L, "Torneo", estado, 1, List.of(new AgendaDTO(1L, DIA1, DIA1.plusDays(dias - 1),
                LocalTime.of(10, 0), LocalTime.of(12, 0))), porcentaje, "2027-1");
    }

    private static Asistencia registro(int dia) {
        return new Asistencia((long) dia, 1L, 5L, 9L, DIA1.plusDays(dia), DIA1.plusDays(dia).atTime(10, 0),
                MetodoValidacion.MANUAL, true, 1);
    }

    private static List<Asistencia> primeros(int n) {
        return IntStream.range(0, n).mapToObj(AvanceAsistenciaTest::registro).toList();
    }

    private static LocalDateTime despues() {
        return DIA1.plusDays(30).atStartOfDay();
    }

    @ParameterizedTest(name = "{0} dias: minimo {1}%, se necesitan {2}")
    @CsvSource({"1,70,1", "2,70,2", "3,66,2", "4,75,3", "5,70,4", "10,70,7"})
    void porcentajeAutomaticoSegunDuracion(int dias, int minimo, int necesarios) {
        var justo = AvanceAsistencia.calcular(evento(dias, null, "FINALIZADO"), primeros(necesarios), despues());
        var uno = AvanceAsistencia.calcular(evento(dias, null, "FINALIZADO"), primeros(necesarios - 1), despues());

        assertEquals(minimo, justo.porcentajeMinimo());
        assertTrue(justo.cumple());
        assertFalse(uno.cumple());
    }

    @Test
    void elPorcentajeCapturadoSeRespeta() {
        var avance = AvanceAsistencia.calcular(evento(3, 80, "FINALIZADO"), primeros(2), despues());

        assertEquals(80, avance.porcentajeMinimo());
        assertEquals(66.6, avance.porcentaje());
        assertFalse(avance.cumple());
    }

    @Test
    void marcaPresenteFaltaYPendiente() {
        var avance = AvanceAsistencia.calcular(evento(3, null, "PROGRAMADO"), primeros(1), DIA1.plusDays(1).atTime(12, 1));

        assertEquals(List.of(Situacion.PRESENTE, Situacion.FALTA, Situacion.PENDIENTE),
                avance.dias().stream().map(d -> d.situacion()).toList());
        assertFalse(avance.definitivo());
    }

    @Test
    void elDiaEnCursoSigueePendienteHastaLaHoraDeFin() {
        var avance = AvanceAsistencia.calcular(evento(1, null, "PROGRAMADO"), List.of(), DIA1.atTime(12, 0));

        assertEquals(Situacion.PENDIENTE, avance.dias().get(0).situacion());
        assertFalse(avance.definitivo());
    }

    @Test
    void noCuentanFechasFuturasNiBajasNiDiasAjenos() {
        Asistencia baja = registro(0);
        baja.setEstatus(0);
        var avance = AvanceAsistencia.calcular(evento(3, null, "PROGRAMADO"),
                List.of(baja, registro(2), registro(20)), DIA1.atTime(11, 0));

        assertEquals(0, avance.diasAsistidos());
        assertTrue(avance.registros().isEmpty());
    }

    @Test
    void eventoCanceladoOSinAgendaNoCumple() {
        assertFalse(AvanceAsistencia.calcular(evento(1, null, "CANCELADO"), primeros(1), despues()).cumple());
        var sinDias = AvanceAsistencia.calcular(new EventoDTO(5L, "T", "PROGRAMADO", 1, List.of(), null, null),
                List.of(), despues());
        assertFalse(sinDias.cumple());
        assertFalse(sinDias.definitivo());
    }
}
