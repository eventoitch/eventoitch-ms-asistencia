package com.eventoitch.asistencia.service.impl;

import com.eventoitch.asistencia.client.EventoClient;
import com.eventoitch.asistencia.client.QrClient;
import com.eventoitch.asistencia.dto.*;
import com.eventoitch.asistencia.entity.Asistencia;
import com.eventoitch.asistencia.entity.MetodoValidacion;
import com.eventoitch.asistencia.mapper.AsistenciaMapper;
import com.eventoitch.asistencia.repository.InscripcionDbRepository;
import com.eventoitch.asistencia.repository.IAsistenciaRepository;
import com.eventoitch.asistencia.service.AsistenciaService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Primary
@Slf4j
@Service
@RequiredArgsConstructor
public class AsistenciaServiceImpl implements AsistenciaService {

    private final IAsistenciaRepository iAsistenciaRepository;
    private final InscripcionDbRepository inscripcionDbRepository;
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
        EventoDTO evento = validarEvento(inscripcion.getEventoId());

        List<Asistencia> previas = iAsistenciaRepository.findByInscripcionId(request.getInscripcionId());
        boolean yaRegistrada = previas.stream()
                .anyMatch(a -> a.getEstatus() == 1 && Boolean.TRUE.equals(a.getAsistio()));
        if (yaRegistrada) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La asistencia de la inscripcion " + request.getInscripcionId() + " ya fue registrada");
        }

        // Se valida el QR al final para no marcarlo como usado si algo anterior falla.
        if (request.getMetodoValidacion() == MetodoValidacion.QR) {
            validarQr(request);
        }

        // Un evento de N dias genera N asistencias: una por cada fecha. Si ya existia el registro de
        // un dia (dado de baja), se reactiva en lugar de duplicarlo.
        LocalDateTime ahora = LocalDateTime.now();
        List<Asistencia> aGuardar = new ArrayList<>();
        for (LocalDate dia : diasDelEvento(evento)) {
            Asistencia asistencia = previas.stream()
                    .filter(p -> dia.equals(p.getFecha()))
                    .findFirst()
                    .orElseGet(Asistencia::new);
            asistencia.setInscripcionId(inscripcion.getId());
            asistencia.setEventoId(inscripcion.getEventoId());
            asistencia.setEstudianteId(inscripcion.getEstudianteId());
            asistencia.setFecha(dia);
            asistencia.setFechaHoraEntrada(ahora);
            asistencia.setMetodoValidacion(request.getMetodoValidacion());
            asistencia.setAsistio(true);
            asistencia.setEstatus(1);
            aGuardar.add(asistencia);
        }
        // La respuesta devuelve el primer dia; los demas se consultan con GET evento/{id}.
        return AsistenciaMapper.mapToAsistenciaResponseDTO(iAsistenciaRepository.saveAll(aGuardar).get(0));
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
        long total = iAsistenciaRepository.contarInscripcionesAsistentes(eventoId);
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
            return inscripcionDbRepository.findById(inscripcionId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Inscripcion no encontrada: " + inscripcionId));
        } catch (DataAccessException e) {
            log.error("Error consultando la BD de Inscripciones: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "La BD de Inscripciones no responde");
        }
    }

    private EventoDTO validarEvento(Long eventoId) {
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
        return evento;
    }

    /**
     * Dias en que se realiza el evento, tomados de sus agendas (fechaInicio..fechaFin).
     * Si Agenda no responde o el evento no tiene programacion, se usa el dia actual.
     */
    private List<LocalDate> diasDelEvento(EventoDTO evento) {
        Set<LocalDate> dias = new TreeSet<>();
        if (evento.getAgendas() != null) {
            for (AgendaDTO agenda : evento.getAgendas()) {
                if (agenda.getFechaInicio() == null) {
                    continue;
                }
                LocalDate fin = agenda.getFechaFin() != null ? agenda.getFechaFin() : agenda.getFechaInicio();
                for (LocalDate dia = agenda.getFechaInicio(); !dia.isAfter(fin); dia = dia.plusDays(1)) {
                    dias.add(dia);
                }
            }
        }
        if (dias.isEmpty()) {
            dias.add(LocalDate.now());
        }
        return new ArrayList<>(dias);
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
