package com.eventoitch.asistencia.service.impl;

import com.eventoitch.asistencia.client.EventoClient;
import com.eventoitch.asistencia.client.InscripcionClient;
import com.eventoitch.asistencia.client.QrClient;
import com.eventoitch.asistencia.dto.*;
import com.eventoitch.asistencia.entity.Asistencia;
import com.eventoitch.asistencia.entity.MetodoValidacion;
import com.eventoitch.asistencia.mapper.AsistenciaMapper;
import com.eventoitch.asistencia.repository.IAsistenciaRepository;
import com.eventoitch.asistencia.service.AsistenciaService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Primary
@Slf4j
@Service
@RequiredArgsConstructor
public class AsistenciaServiceImpl implements AsistenciaService {

    private final IAsistenciaRepository iAsistenciaRepository;
    private final InscripcionClient inscripcionClient;
    private final EventoClient eventoClient;
    private final QrClient qrClient;

    // ---------------------------------------------------------------- Escenario 5: registro de asistencia

    @Override
    public AsistenciaResponseDTO registrar(AsistenciaRequestDTO request) {
        log.info("Registrando asistencia de la inscripcion {} ({})", request.getInscripcionId(),
                request.getMetodoValidacion());

        InscripcionDTO inscripcion = getInscripcionOrThrow(request.getInscripcionId());
        if (!"INSCRITO".equalsIgnoreCase(inscripcion.getEstado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La inscripcion " + inscripcion.getId() + " esta " + inscripcion.getEstado()
                            + " y no da derecho a entrar al evento");
        }
        validarEvento(inscripcion.getEventoId());

        Optional<Asistencia> existente = iAsistenciaRepository.findByInscripcionId(request.getInscripcionId());
        if (existente.isPresent() && existente.get().getEstatus() == 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La asistencia de la inscripcion " + request.getInscripcionId() + " ya fue registrada");
        }

        // Se valida el QR al final para no marcarlo como usado si algo anterior falla.
        if (request.getMetodoValidacion() == MetodoValidacion.QR) {
            validarQr(request);
        }

        Asistencia asistencia = existente.orElseGet(Asistencia::new);
        asistencia.setInscripcionId(inscripcion.getId());
        asistencia.setEventoId(inscripcion.getEventoId());
        asistencia.setEstudianteId(inscripcion.getEstudianteId());
        asistencia.setFechaHoraEntrada(LocalDateTime.now());
        asistencia.setMetodoValidacion(request.getMetodoValidacion());
        asistencia.setAsistio(true);
        asistencia.setEstatus(1);
        return AsistenciaMapper.mapToAsistenciaResponseDTO(iAsistenciaRepository.save(asistencia));
    }

    // ---------------------------------------------------------------- consultas

    @Override
    public AsistenciaResponseDTO getById(Long idAsistencia) {
        return AsistenciaMapper.mapToAsistenciaResponseDTO(getAsistenciaOrThrow(idAsistencia));
    }

    @Override
    public List<AsistenciaResponseDTO> getByEvento(Long eventoId) {
        return iAsistenciaRepository.findByEventoIdAndEstatus(eventoId, 1).stream()
                .map(AsistenciaMapper::mapToAsistenciaResponseDTO).toList();
    }

    @Override
    public List<AsistenciaResponseDTO> getByEstudiante(Long estudianteId) {
        return iAsistenciaRepository.findByEstudianteIdAndEstatus(estudianteId, 1).stream()
                .map(AsistenciaMapper::mapToAsistenciaResponseDTO).toList();
    }

    @Override
    public ResumenAsistenciaDTO getResumenEvento(Long eventoId) {
        long total = iAsistenciaRepository.countByEventoIdAndAsistioAndEstatus(eventoId, true, 1);
        return ResumenAsistenciaDTO.builder().eventoId(eventoId).totalAsistentes(total).build();
    }

    // ---------------------------------------------------------------- correccion y baja

    @Override
    public AsistenciaResponseDTO corregirAsistio(Long idAsistencia, boolean asistio) {
        Asistencia asistencia = getAsistenciaOrThrow(idAsistencia);
        asistencia.setAsistio(asistio);
        log.info("Asistencia {} corregida: asistio={}", idAsistencia, asistio);
        return AsistenciaMapper.mapToAsistenciaResponseDTO(iAsistenciaRepository.save(asistencia));
    }

    @Override
    public void delete(Long idAsistencia) {
        Asistencia asistencia = getAsistenciaOrThrow(idAsistencia);
        asistencia.setEstatus(0);
        iAsistenciaRepository.save(asistencia);
        log.info("Asistencia {} dada de baja (estatus 0)", idAsistencia);
    }

    // ---------------------------------------------------------------- helpers

    private Asistencia getAsistenciaOrThrow(Long idAsistencia) {
        return iAsistenciaRepository.findById(idAsistencia)
                .filter(a -> a.getEstatus() == 1)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Asistencia no encontrada: " + idAsistencia));
    }

    private InscripcionDTO getInscripcionOrThrow(Long inscripcionId) {
        try {
            return inscripcionClient.getInscripcionById(inscripcionId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscripcion no encontrada: " + inscripcionId);
        } catch (FeignException e) {
            log.error("Error consultando Inscripciones: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Inscripciones no responde");
        }
    }

    private void validarEvento(Long eventoId) {
        EventoDTO evento;
        try {
            evento = eventoClient.getEventoById(eventoId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado: " + eventoId);
        } catch (FeignException e) {
            log.error("Error consultando Eventos: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Eventos no responde");
        }
        if ("CANCELADO".equals(evento.getEstado()) || "FINALIZADO".equals(evento.getEstado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + eventoId + " esta " + evento.getEstado() + ": no se registra asistencia");
        }
    }

    private void validarQr(AsistenciaRequestDTO request) {
        if (request.getCodigoHash() == null || request.getCodigoHash().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "codigoHash es obligatorio con metodo QR");
        }
        QrValidacionResponseDTO respuesta;
        try {
            respuesta = qrClient.validar(QrValidacionRequestDTO.builder()
                    .inscripcionId(request.getInscripcionId()).codigoHash(request.getCodigoHash()).build());
        } catch (FeignException e) {
            log.error("Error consultando Codigo QR: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Codigo QR no responde");
        }
        if (respuesta == null || !respuesta.isValido()) {
            log.warn("QR rechazado para la inscripcion {}", request.getInscripcionId());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Codigo QR invalido, expirado o ya usado");
        }
    }
}
