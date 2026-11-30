package com.eventoitch.asistencia.controller;

import com.eventoitch.asistencia.dto.AsistenciaRequestDTO;
import com.eventoitch.asistencia.dto.AsistenciaResponseDTO;
import com.eventoitch.asistencia.dto.ResumenAsistenciaDTO;
import com.eventoitch.asistencia.service.AsistenciaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(value = "api/asistencia")
@RequiredArgsConstructor
public class AsistenciaController {

    private final AsistenciaService asistenciaService;

    @PostMapping("registrar")
    public ResponseEntity<AsistenciaResponseDTO> registrar(@Valid @RequestBody AsistenciaRequestDTO request) {
        AsistenciaResponseDTO creada = asistenciaService.registrar(request);
        return ResponseEntity.created(URI.create("/api/asistencia/" + creada.getIdAsistencia())).body(creada);
    }

    @GetMapping("{idAsistencia}")
    public ResponseEntity<AsistenciaResponseDTO> getById(@PathVariable Long idAsistencia) {
        return ResponseEntity.ok(asistenciaService.getById(idAsistencia));
    }

    @GetMapping("evento/{eventoId}")
    public ResponseEntity<List<AsistenciaResponseDTO>> getByEvento(@PathVariable Long eventoId) {
        return ResponseEntity.ok(asistenciaService.getByEvento(eventoId));
    }

    @GetMapping("evento/{eventoId}/resumen")
    public ResponseEntity<ResumenAsistenciaDTO> getResumen(@PathVariable Long eventoId) {
        return ResponseEntity.ok(asistenciaService.getResumenEvento(eventoId));
    }

    @GetMapping("evento/{eventoId}/inscritos")
    public ResponseEntity<List<com.eventoitch.asistencia.dto.InscritoDetalleDTO>> getInscritos(@PathVariable Long eventoId) {
        return ResponseEntity.ok(asistenciaService.getInscritosEvento(eventoId));
    }

    @GetMapping("estudiante/{estudianteId}")
    public ResponseEntity<List<com.eventoitch.asistencia.dto.EventoEstudianteDTO>> getByEstudiante(@PathVariable Long estudianteId) {
        return ResponseEntity.ok(asistenciaService.getByEstudiante(estudianteId));
    }

    @PutMapping("{idAsistencia}")
    public ResponseEntity<AsistenciaResponseDTO> corregir(@PathVariable Long idAsistencia,
                                                          @RequestParam boolean asistio) {
        return ResponseEntity.ok(asistenciaService.corregirAsistio(idAsistencia, asistio));
    }

    @DeleteMapping("{idAsistencia}")
    public ResponseEntity<Void> delete(@PathVariable Long idAsistencia) {
        asistenciaService.delete(idAsistencia);
        return ResponseEntity.noContent().build();
    }
}
