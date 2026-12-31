package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.ActualizarEstadoPort;
import com.vidacruz.triage.domain.port.in.ObtenerPacientePort;
import com.vidacruz.triage.domain.port.in.RegistrarPacientePort;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Adaptador de entrada HTTP.
 *
 * Expone tres operaciones:
 *  - POST   /triage/pacientes            → registrar paciente
 *  - PATCH  /triage/pacientes/{id}/estado → actualizar estado clínico
 *  - GET    /triage/pacientes/{id}        → consultar datos completos
 */
@RestController
@RequestMapping("/triage/pacientes")
public class PacienteController {

    private final RegistrarPacientePort registrarPacientePort;
    private final ActualizarEstadoPort  actualizarEstadoPort;
    private final ObtenerPacientePort   obtenerPacientePort;

    public PacienteController(RegistrarPacientePort registrarPacientePort,
                               ActualizarEstadoPort actualizarEstadoPort,
                               ObtenerPacientePort obtenerPacientePort) {
        this.registrarPacientePort = registrarPacientePort;
        this.actualizarEstadoPort  = actualizarEstadoPort;
        this.obtenerPacientePort   = obtenerPacientePort;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<RegistrarPacienteResponse> registrar(@Valid @RequestBody RegistrarPacienteRequest request) {
        if (request.presionDiastolica() >= request.presionSistolica()) {
            return Mono.error(new IllegalArgumentException(
                "La presión diastólica debe ser menor que la sistólica"));
        }

        Paciente paciente = new Paciente(
            request.nombreCompleto(),
            request.edad(),
            request.frecuenciaCardiaca(),
            request.presionSistolica(),
            request.presionDiastolica(),
            request.spO2(),
            request.temperatura(),
            request.dolor(),
            request.gcs(),
            request.quejaPrincipal()
        );

        return registrarPacientePort.registrar(paciente)
            .map(RegistrarPacienteResponse::from);
    }

    @PatchMapping("/{id}/estado")
    public Mono<PacienteDetalleResponse> actualizarEstado(
            @PathVariable UUID id,
            @Valid @RequestBody ActualizarEstadoRequest request) {

        return actualizarEstadoPort.actualizarEstado(id, request.estado())
                .map(PacienteDetalleResponse::from);
    }

    @GetMapping("/{id}")
    public Mono<PacienteDetalleResponse> obtener(@PathVariable UUID id) {
        return obtenerPacientePort.obtener(id)
                .map(PacienteDetalleResponse::from);
    }
}
