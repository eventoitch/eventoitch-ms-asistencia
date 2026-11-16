package com.eventoitch.asistencia;

import com.eventoitch.asistencia.client.EventoClient;
import com.eventoitch.asistencia.repository.InscripcionDbRepository;
import com.eventoitch.asistencia.client.QrClient;
import com.eventoitch.asistencia.dto.*;
import com.eventoitch.asistencia.entity.Asistencia;
import com.eventoitch.asistencia.entity.MetodoValidacion;
import com.eventoitch.asistencia.repository.IAsistenciaRepository;
import com.eventoitch.asistencia.service.impl.AsistenciaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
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
    private InscripcionDbRepository inscripcionDbRepository;
    @Mock
    private EventoClient eventoClient;
    @Mock
    private QrClient qrClient;

    private AsistenciaServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AsistenciaServiceImpl(repository, inscripcionDbRepository, eventoClient, qrClient);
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
                List.of(new AgendaDTO(1L, LocalDate.now(), null)));
    }

    private void inscripcionYEventoValidos(EventoDTO evento) {
        when(inscripcionDbRepository.findById(1L)).thenReturn(java.util.Optional.of(new InscripcionDTO(1L, 5L, 9L, "INSCRITO")));
        when(eventoClient.getEventoById(5L)).thenReturn(evento);
    }

    @Test
    void registrarConQrValidoGuardaAsistencia() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(true, "ok"));
        when(repository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertTrue(response.getAsistio());
        assertEquals(5L, response.getEventoId());
        assertEquals(9L, response.getEstudianteId());
        assertEquals(LocalDate.now(), response.getFecha());
        assertNotNull(response.getFechaHoraEntrada());
    }

    @Test
    void eventoDeTresDiasGeneraTresAsistencias() {
        LocalDate inicio = LocalDate.of(2026, 11, 16);
        EventoDTO evento = new EventoDTO(5L, "Torneo", "PROGRAMADO", 1,
                List.of(new AgendaDTO(1L, inicio, inicio.plusDays(2))));
        inscripcionYEventoValidos(evento);
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(repository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        service.registrar(manual());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Asistencia>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        List<Asistencia> guardadas = captor.getValue();
        assertEquals(3, guardadas.size());
        assertEquals(List.of(inicio, inicio.plusDays(1), inicio.plusDays(2)),
                guardadas.stream().map(Asistencia::getFecha).toList());
        assertTrue(guardadas.stream().allMatch(a -> Boolean.TRUE.equals(a.getAsistio()) && a.getEstatus() == 1));
    }

    @Test
    void eventoSinAgendaUsaElDiaActual() {
        inscripcionYEventoValidos(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1, null));
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(repository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        service.registrar(manual());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Asistencia>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(List.of(LocalDate.now()), captor.getValue().stream().map(Asistencia::getFecha).toList());
    }

    @Test
    void registrarConQrInvalidoResponde400YNoGuarda() {
        inscripcionYEventoValidos(eventoDeUnDia());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(false, "usado"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).saveAll(anyList());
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
        when(repository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        service.registrar(manual());

        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarConInscripcionCanceladaResponde409() {
        when(inscripcionDbRepository.findById(1L)).thenReturn(java.util.Optional.of(new InscripcionDTO(1L, 5L, 9L, "CANCELADO")));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void registrarEnEventoCanceladoResponde409() {
        when(inscripcionDbRepository.findById(1L)).thenReturn(java.util.Optional.of(new InscripcionDTO(1L, 5L, 9L, "INSCRITO")));
        when(eventoClient.getEventoById(5L)).thenReturn(new EventoDTO(5L, "Torneo", "CANCELADO", 1, null));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void registrarDosVecesResponde409() {
        inscripcionYEventoValidos(eventoDeUnDia());
        Asistencia previa = new Asistencia();
        previa.setEstatus(1);
        previa.setAsistio(true);
        previa.setFecha(LocalDate.now());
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
        baja.setFecha(LocalDate.now());
        when(repository.findByInscripcionId(1L)).thenReturn(List.of(baja));
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(true, "ok"));
        when(repository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertEquals(3L, response.getIdAsistencia());
        assertEquals(1, response.getEstatus());
    }
}
