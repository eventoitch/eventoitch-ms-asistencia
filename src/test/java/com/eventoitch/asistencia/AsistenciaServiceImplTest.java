package com.eventoitch.asistencia;

import com.eventoitch.asistencia.client.EventoClient;
import com.eventoitch.asistencia.client.InscripcionClient;
import com.eventoitch.asistencia.client.QrClient;
import com.eventoitch.asistencia.dto.*;
import com.eventoitch.asistencia.entity.Asistencia;
import com.eventoitch.asistencia.entity.MetodoValidacion;
import com.eventoitch.asistencia.repository.IAsistenciaRepository;
import com.eventoitch.asistencia.service.impl.AsistenciaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AsistenciaServiceImplTest {

    @Mock
    private IAsistenciaRepository repository;
    @Mock
    private InscripcionClient inscripcionClient;
    @Mock
    private EventoClient eventoClient;
    @Mock
    private QrClient qrClient;

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final LocalDate HOY = LocalDate.of(2026, 11, 16);

    private AsistenciaServiceImpl service;

    @BeforeEach
    void setUp() {
        servicioALas("10:00:00");
    }

    /** El evento de prueba va de 10:00 a 12:00. */
    private void servicioALas(String hora) {
        Clock reloj = Clock.fixed(HOY.atTime(LocalTime.parse(hora)).atZone(ZONA).toInstant(), ZONA);
        service = new AsistenciaServiceImpl(repository, inscripcionClient, eventoClient, qrClient, reloj);
    }

    private static AgendaDTO agenda(LocalDate inicio, LocalDate fin) {
        return new AgendaDTO(1L, inicio, fin, LocalTime.of(10, 0), LocalTime.of(12, 0));
    }

    private AsistenciaRequestDTO qr(String hash) {
        return AsistenciaRequestDTO.builder().inscripcionId(1L).metodoValidacion(MetodoValidacion.QR).codigoHash(hash).build();
    }

    private AsistenciaRequestDTO manual() {
        return AsistenciaRequestDTO.builder().inscripcionId(1L).metodoValidacion(MetodoValidacion.MANUAL).build();
    }

    /** Evento con una agenda de un solo dia (fechaFin null). */
    private EventoDTO eventoDeUnDia() {
        return new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(agenda(HOY, null)), null, null);
    }

    private void inscripcionYEventoValidos(EventoDTO evento) {
        when(inscripcionClient.getInscripcionById(1L)).thenReturn(new InscripcionDTO(1L, 5L, 9L, "INSCRITO"));
        when(eventoClient.getEventoById(5L)).thenReturn(evento);
    }

    @Test
    void registrarConQrValidoGuardaAsistencia() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(7L, 1L, 9L, java.time.Instant.now()));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertTrue(response.getAsistio());
        assertEquals(5L, response.getEventoId());
        assertEquals(9L, response.getEstudianteId());
        assertEquals(HOY, response.getFecha());
        assertNotNull(response.getFechaHoraEntrada());
    }

    @Test
    void eventoDeTresDiasRegistraSoloElDiaEnCurso() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(agenda(HOY.minusDays(1), HOY.plusDays(1))), null, null));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        service.registrar(manual());

        ArgumentCaptor<Asistencia> captor = ArgumentCaptor.forClass(Asistencia.class);
        verify(repository, times(1)).save(captor.capture());
        assertEquals(HOY, captor.getValue().getFecha());
        assertEquals(HOY.atTime(10, 0), captor.getValue().getFechaHoraEntrada());
    }

    @ParameterizedTest
    @ValueSource(strings = {"09:30:00", "11:00:00", "12:00:00"})
    void manualDentroDeLaVentanaSeAcepta(String hora) {
        servicioALas(hora);
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        assertTrue(service.registrar(manual()).getAsistio());
    }

    @ParameterizedTest
    @ValueSource(strings = {"09:29:59", "12:00:01"})
    void manualFueraDeLaVentanaResponde409(String hora) {
        servicioALas(hora);
        inscripcionYEventoValidos(eventoDeUnDia());

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(manual()));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void qrNoUsaLaVentanaManual() {
        servicioALas("08:00:00");
        inscripcionYEventoValidos(eventoDeUnDia());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(7L, 1L, 9L, java.time.Instant.now()));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        assertTrue(service.registrar(qr("abc")).getAsistio());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 1})
    void fechaDistintaDeHoyResponde400(int diferencia) {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(agenda(HOY.minusDays(1), HOY.plusDays(1))), null, null));
        AsistenciaRequestDTO req = manual();
        req.setFecha(HOY.plusDays(diferencia));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(req));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void hoyFueraDelEventoResponde400() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(agenda(HOY.plusDays(1), HOY.plusDays(3))), null, null));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(manual()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void otroDiaDelMismoEventoSePuedeRegistrar() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(agenda(HOY.minusDays(1), HOY.plusDays(1))), null, null));
        Asistencia ayer = new Asistencia();
        ayer.setEstatus(1);
        ayer.setAsistio(true);
        ayer.setFecha(HOY.minusDays(1));
        when(repository.findByInscripcionId(1L)).thenReturn(List.of(ayer));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(HOY, service.registrar(manual()).getFecha());
    }

    @Test
    void sinRespuestaDeAgendaResponde503YNoConsumeElQr() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1, null, null, null));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        verifyNoInteractions(qrClient);
        verify(repository, never()).save(any());
    }

    @Test
    void eventoSinAgendaResponde409() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1, List.of(), null, null));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(manual()));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void registrarConQrInvalidoResponde400YNoGuarda() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenThrow(feignError(404, "El codigo QR no es valido"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    private static feign.FeignException feignError(int status, String mensaje) {
        feign.Request req = feign.Request.create(feign.Request.HttpMethod.POST, "http://ms-qr/x", java.util.Map.of(),
                null, java.nio.charset.StandardCharsets.UTF_8, null);
        return feign.FeignException.errorStatus("validar", feign.Response.builder().status(status).request(req)
                .body("{\"mensaje\":\"" + mensaje + "\"}", java.nio.charset.StandardCharsets.UTF_8).build());
    }

    @Test
    void registrarConQrYaUsadoResponde409YNoGuarda() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenThrow(feignError(409, "El codigo QR ya fue utilizado"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().contains("ya fue utilizado"));
        verify(repository, never()).save(any());
    }

    @Test
    void registrarConQrDeOtraInscripcionResponde409() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(7L, 2L, 9L, java.time.Instant.now()));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void registrarQrSinHashResponde400() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr(null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarManualNoConsultaQr() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        service.registrar(manual());

        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarConInscripcionCanceladaResponde409() {
        when(inscripcionClient.getInscripcionById(1L)).thenReturn(new InscripcionDTO(1L, 5L, 9L, "CANCELADO"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void registrarEnEventoCanceladoResponde409() {
        when(inscripcionClient.getInscripcionById(1L)).thenReturn(new InscripcionDTO(1L, 5L, 9L, "INSCRITO"));
        when(eventoClient.getEventoById(5L)).thenReturn(new EventoDTO(5L, "Torneo", "CANCELADO", 1, null, null, null));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void registrarDosVecesResponde409() {
        inscripcionYEventoValidos(eventoDeUnDia());
        Asistencia previa = new Asistencia();
        previa.setEstatus(1);
        previa.setAsistio(true);
        previa.setFecha(HOY);
        when(repository.findByInscripcionId(1L)).thenReturn(List.of(previa));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarReactivaAsistenciaDadaDeBaja() {
        inscripcionYEventoValidos(eventoDeUnDia());
        Asistencia baja = new Asistencia();
        baja.setIdAsistencia(3L);
        baja.setEstatus(0);
        baja.setFecha(HOY);
        when(repository.findByInscripcionId(1L)).thenReturn(List.of(baja));
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(7L, 1L, 9L, java.time.Instant.now()));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertEquals(3L, response.getIdAsistencia());
        assertEquals(1, response.getEstatus());
    }

    @Test
    void porEventoYEstudiantePrefiereLaInscripcionVigente() {
        when(inscripcionClient.getByEstudiante(9L)).thenReturn(List.of(
                new InscripcionDTO(1L, 5L, 9L, "INSCRITO"), new InscripcionDTO(2L, 5L, 9L, "CANCELADO"),
                new InscripcionDTO(3L, 6L, 9L, "INSCRITO")));
        when(eventoClient.getEventoById(5L)).thenReturn(eventoDeUnDia());
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(AsistenciaRequestDTO.builder().eventoId(5L).estudianteId(9L)
                .metodoValidacion(MetodoValidacion.MANUAL).build());

        assertEquals(1L, response.getInscripcionId());
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 404, 500})
    void erroresDeInscripcionesSeTraducen(int codigo) {
        when(inscripcionClient.getInscripcionById(1L)).thenThrow(feignError(codigo, "x"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(manual()));

        assertEquals(codigo == 500 ? 503 : codigo, ex.getStatusCode().value());
        verify(repository, never()).save(any());
    }
}
