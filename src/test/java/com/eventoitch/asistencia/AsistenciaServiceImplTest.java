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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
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

    private AsistenciaServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AsistenciaServiceImpl(repository, inscripcionClient, eventoClient, qrClient);
    }

    private AsistenciaRequestDTO qr(String hash) {
        return AsistenciaRequestDTO.builder().inscripcionId(1L).metodoValidacion(MetodoValidacion.QR).codigoHash(hash).build();
    }

    private void inscripcionYEventoValidos() {
        when(inscripcionClient.getInscripcionById(1L)).thenReturn(new InscripcionDTO(1L, 5L, 9L, "INSCRITO"));
        when(eventoClient.getEventoById(5L)).thenReturn(new EventoDTO(5L, "Torneo", "PROGRAMADO", 1));
    }

    @Test
    void registrarConQrValidoGuardaAsistencia() {
        inscripcionYEventoValidos();
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.empty());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(true, "ok"));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertTrue(response.getAsistio());
        assertEquals(5L, response.getEventoId());
        assertEquals(9L, response.getEstudianteId());
        assertNotNull(response.getFechaHoraEntrada());
    }

    @Test
    void registrarConQrInvalidoResponde400YNoGuarda() {
        inscripcionYEventoValidos();
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.empty());
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(false, "usado"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void registrarQrSinHashResponde400() {
        inscripcionYEventoValidos();
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.empty());

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr(null)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarManualNoConsultaQr() {
        inscripcionYEventoValidos();
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.empty());
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        service.registrar(AsistenciaRequestDTO.builder().inscripcionId(1L).metodoValidacion(MetodoValidacion.MANUAL).build());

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
        when(eventoClient.getEventoById(5L)).thenReturn(new EventoDTO(5L, "Torneo", "CANCELADO", 1));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void registrarDosVecesResponde409() {
        inscripcionYEventoValidos();
        Asistencia previa = new Asistencia();
        previa.setEstatus(1);
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.of(previa));

        var ex = assertThrows(ResponseStatusException.class, () -> service.registrar(qr("abc")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verifyNoInteractions(qrClient);
    }

    @Test
    void registrarReactivaAsistenciaDadaDeBaja() {
        inscripcionYEventoValidos();
        Asistencia baja = new Asistencia();
        baja.setIdAsistencia(3L);
        baja.setEstatus(0);
        when(repository.findByInscripcionId(1L)).thenReturn(Optional.of(baja));
        when(qrClient.validar(any())).thenReturn(new QrValidacionResponseDTO(true, "ok"));
        when(repository.save(any(Asistencia.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.registrar(qr("abc"));

        assertEquals(3L, response.getIdAsistencia());
        assertEquals(1, response.getEstatus());
    }
}
