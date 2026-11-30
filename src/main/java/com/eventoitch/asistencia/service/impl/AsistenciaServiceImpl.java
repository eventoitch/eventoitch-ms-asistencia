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
import com.eventoitch.asistencia.service.AvanceAsistencia;
import com.eventoitch.asistencia.service.AvanceAsistencia.Avance;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Primary
@Slf4j
@Service
@RequiredArgsConstructor
public class AsistenciaServiceImpl implements AsistenciaService {

    private final IAsistenciaRepository iAsistenciaRepository;
    private final InscripcionClient inscripcionClient;
    private final EventoClient eventoClient;
    private final QrClient qrClient;
    private final Clock reloj;

    /** La asistencia manual abre este tiempo antes del inicio y cierra a la hora de fin de cada dia. */
    private static final Duration ANTICIPACION_MANUAL = Duration.ofMinutes(30);

    // ---------------------------------------------------------------- Escenario 5: registro de asistencia

    @Override
    public AsistenciaResponseDTO registrar(AsistenciaRequestDTO request) {
        InscripcionDTO inscripcion = resolverInscripcion(request);
        // A partir de aqui el request siempre lleva la inscripcion ya resuelta.
        request.setInscripcionId(inscripcion.getId());
        log.info("Registrando asistencia de la inscripcion {} ({})", inscripcion.getId(),
                request.getMetodoValidacion());
        if (!"INSCRITO".equalsIgnoreCase(inscripcion.getEstado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La inscripcion " + inscripcion.getId() + " esta " + inscripcion.getEstado()
                            + " y no da derecho a entrar al evento");
        }
        EventoDTO evento = validarEvento(inscripcion.getEventoId());

        // Un registro por dia, y solo del dia en curso.
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate dia = ahora.toLocalDate();
        if (request.getFecha() != null && !request.getFecha().equals(dia)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Solo se registra la asistencia del dia en curso (" + dia + "), no la del " + request.getFecha());
        }
        List<AgendaDTO> agendasDelDia = agendasDelDia(evento, dia);
        if (request.getMetodoValidacion() == MetodoValidacion.MANUAL) {
            validarVentanaManual(agendasDelDia, ahora);
        }

        List<Asistencia> previas = iAsistenciaRepository.findByInscripcionId(request.getInscripcionId());
        boolean yaRegistrada = previas.stream()
                .anyMatch(a -> dia.equals(a.getFecha()) && a.getEstatus() == 1 && Boolean.TRUE.equals(a.getAsistio()));
        if (yaRegistrada) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La asistencia de la inscripcion " + request.getInscripcionId() + " del dia " + dia
                            + " ya fue registrada");
        }

        // Se valida el QR al final para no marcarlo como usado si algo anterior falla.
        if (request.getMetodoValidacion() == MetodoValidacion.QR) {
            validarQr(request);
        }

        // Solo se guarda el dia indicado. Si ya existia el registro de ese dia (dado de baja o
        // corregido), se reutiliza en lugar de duplicarlo.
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
    public List<EventoEstudianteDTO> getByEstudiante(Long estudianteId) {
        List<InscripcionDTO> inscripciones = soloInscritas(consultarInscripciones(
                () -> inscripcionClient.getByEstudiante(estudianteId)));
        if (inscripciones.isEmpty()) {
            return List.of();
        }
        Map<Long, EventoDTO> eventos;
        try {
            eventos = eventoClient.buscar().stream()
                    .collect(Collectors.toMap(EventoDTO::getIdEvento, Function.identity()));
        } catch (FeignException e) {
            log.error("Error consultando Eventos: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Eventos no responde");
        }
        Map<Long, List<Asistencia>> porInscripcion = iAsistenciaRepository.findByEstudianteIdAndEstatus(estudianteId, 1)
                .stream().collect(Collectors.groupingBy(Asistencia::getInscripcionId));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        // Los eventos dados de baja no vienen en la lista de Eventos y se omiten.
        return inscripciones.stream()
                .filter(ins -> eventos.containsKey(ins.getEventoId()))
                .map(ins -> {
                    EventoDTO evento = eventos.get(ins.getEventoId());
                    exigirAgendaConsultada(evento);
                    Avance v = AvanceAsistencia.calcular(evento,
                            porInscripcion.getOrDefault(ins.getId(), List.of()), ahora);
                    return new EventoEstudianteDTO(ins.getId(), evento.getIdEvento(), evento.getTitulo(),
                            evento.getCiclo(), evento.getEstado(), v.diasAsistidos(), v.diasDelEvento(),
                            v.porcentaje(), v.porcentajeMinimo(), v.cumple(), v.definitivo(), v.dias());
                })
                .toList();
    }

    @Override
    public ResumenAsistenciaDTO getResumenEvento(Long eventoId) {
        long total = iAsistenciaRepository.contarInscripcionesAsistentes(eventoId);
        return ResumenAsistenciaDTO.builder().eventoId(eventoId).totalAsistentes(total).build();
    }

    @Override
    public List<InscritoDetalleDTO> getInscritosEvento(Long eventoId) {
        EventoDTO evento = obtenerEvento(eventoId);
        exigirAgendaConsultada(evento);
        List<InscripcionDTO> inscritos = soloInscritas(consultarInscripciones(
                () -> inscripcionClient.getByEvento(eventoId)));
        // Una sola consulta para todo el evento (no una por alumno).
        Map<Long, List<Asistencia>> porInscripcion = iAsistenciaRepository.findByEventoIdAndEstatus(eventoId, 1)
                .stream().collect(Collectors.groupingBy(Asistencia::getInscripcionId));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return inscritos.stream().map(ins -> {
            Avance v = AvanceAsistencia.calcular(evento,
                    porInscripcion.getOrDefault(ins.getId(), List.of()), ahora);
            return new InscritoDetalleDTO(ins.getId(), ins.getEventoId(), ins.getEstudianteId(), ins.getEstado(),
                    v.diasAsistidos(), v.diasDelEvento(), v.porcentaje(), v.porcentajeMinimo(), v.cumple(),
                    v.definitivo(), v.registros());
        }).toList();
    }

    /** Llama a la API de Inscripciones; un 403 se conserva porque lo decide ese servicio segun el rol. */
    private <T> T consultarInscripciones(Supplier<T> consulta) {
        try {
            return consulta.get();
        } catch (FeignException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inscripciones no permite esta consulta a tu usuario");
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inscripcion no encontrada o cancelada");
        } catch (FeignException e) {
            log.error("Error consultando Inscripciones: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Inscripciones no responde");
        }
    }

    private List<InscripcionDTO> soloInscritas(List<InscripcionDTO> inscripciones) {
        return inscripciones.stream().filter(i -> "INSCRITO".equalsIgnoreCase(i.getEstado()))
                .sorted(Comparator.comparing(InscripcionDTO::getId)).toList();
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

    /** Por inscripcionId, o por eventoId + estudianteId (la inscripcion se busca entre las del estudiante). */
    private InscripcionDTO resolverInscripcion(AsistenciaRequestDTO request) {
        if (request.getInscripcionId() != null) {
            return consultarInscripciones(() -> inscripcionClient.getInscripcionById(request.getInscripcionId()));
        }
        if (request.getEventoId() == null || request.getEstudianteId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Manda inscripcionId, o bien eventoId y estudianteId");
        }
        // Si hay varias del mismo evento se prefiere la INSCRITO y despues la mas reciente.
        Comparator<InscripcionDTO> preferencia = Comparator
                .comparing((InscripcionDTO i) -> "INSCRITO".equalsIgnoreCase(i.getEstado()))
                .thenComparing(InscripcionDTO::getId);
        return consultarInscripciones(() -> inscripcionClient.getByEstudiante(request.getEstudianteId())).stream()
                .filter(i -> request.getEventoId().equals(i.getEventoId()))
                .max(preferencia)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "El estudiante " + request.getEstudianteId() + " no tiene inscripcion en el evento "
                                + request.getEventoId()));
    }

    private EventoDTO obtenerEvento(Long eventoId) {
        try {
            return eventoClient.getEventoById(eventoId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado: " + eventoId);
        } catch (FeignException e) {
            log.error("Error consultando Eventos: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Eventos no responde");
        }
    }

    /** agendas null significa que Eventos no pudo consultar Agenda: no se calcula nada con datos incompletos. */
    private void exigirAgendaConsultada(EventoDTO evento) {
        if (evento.getAgendas() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo consultar la agenda del evento " + evento.getIdEvento());
        }
    }

    private EventoDTO validarEvento(Long eventoId) {
        EventoDTO evento = obtenerEvento(eventoId);
        if ("CANCELADO".equals(evento.getEstado()) || "FINALIZADO".equals(evento.getEstado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + eventoId + " esta " + evento.getEstado() + ": no se registra asistencia");
        }
        return evento;
    }

    /**
     * Programaciones del evento que incluyen el dia. Sin la agenda no se puede validar, asi que se rechaza:
     * agendas null significa que Eventos no pudo consultar Agenda.
     */
    private List<AgendaDTO> agendasDelDia(EventoDTO evento, LocalDate dia) {
        exigirAgendaConsultada(evento);
        if (evento.getAgendas().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El evento " + evento.getIdEvento() + " no tiene agenda: no se registra asistencia");
        }
        List<AgendaDTO> delDia = evento.getAgendas().stream()
                .filter(a -> a.getFechaInicio() != null && !dia.isBefore(a.getFechaInicio())
                        && !dia.isAfter(a.getFechaFin() != null ? a.getFechaFin() : a.getFechaInicio()))
                .toList();
        if (delDia.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha " + dia + " no es un dia del evento " + evento.getIdEvento());
        }
        return delDia;
    }

    /** Abierta si la hora actual cae en [inicio - 30 min, fin] de alguna programacion del dia. */
    private void validarVentanaManual(List<AgendaDTO> agendasDelDia, LocalDateTime ahora) {
        LocalDate dia = ahora.toLocalDate();
        boolean abierta = agendasDelDia.stream()
                .filter(a -> a.getHoraInicio() != null && a.getHoraFin() != null)
                .anyMatch(a -> !ahora.isBefore(dia.atTime(a.getHoraInicio()).minus(ANTICIPACION_MANUAL))
                        && !ahora.isAfter(dia.atTime(a.getHoraFin())));
        if (!abierta) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La asistencia manual solo esta abierta desde " + ANTICIPACION_MANUAL.toMinutes()
                            + " minutos antes del inicio hasta el fin del evento");
        }
    }

    /**
     * Valida el codigo en ms-qr (POST api/v1/codigos-qr/validaciones). ms-qr lo marca como usado y responde
     * a que inscripcion pertenece; aqui se comprueba que sea la que se esta registrando.
     * Errores de ms-qr: 404 codigo inexistente -> 400; 409 usado/expirado/fuera de horario -> 409 con su mensaje.
     */
    private void validarQr(AsistenciaRequestDTO request) {
        if (request.getCodigoHash() == null || request.getCodigoHash().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "codigoHash es obligatorio con metodo QR");
        }
        QrValidacionResponseDTO respuesta;
        try {
            respuesta = qrClient.validar(QrValidacionRequestDTO.builder().codigo(request.getCodigoHash().trim()).build());
        } catch (FeignException.NotFound e) {
            log.warn("QR rechazado (no existe) para la inscripcion {}", request.getInscripcionId());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Codigo QR invalido: " + mensajeQr(e));
        } catch (FeignException.Conflict e) {
            log.warn("QR rechazado para la inscripcion {}: {}", request.getInscripcionId(), mensajeQr(e));
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensajeQr(e));
        } catch (FeignException.BadRequest e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Codigo QR invalido: " + mensajeQr(e));
        } catch (FeignException e) {
            log.error("Error consultando Codigo QR: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servicio de Codigo QR no responde");
        }
        if (respuesta == null || !request.getInscripcionId().equals(respuesta.getInscripcionId())) {
            log.warn("El QR pertenece a la inscripcion {}, no a la {}",
                    respuesta == null ? null : respuesta.getInscripcionId(), request.getInscripcionId());
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El codigo QR no corresponde a la inscripcion " + request.getInscripcionId());
        }
    }

    /** Campo "mensaje" del error de ms-qr; si no se puede leer, el texto generico. */
    private String mensajeQr(FeignException e) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readTree(e.contentUTF8()).path("mensaje")
                    .asText(e.getMessage());
        } catch (Exception ex) {
            return e.getMessage();
        }
    }
}
