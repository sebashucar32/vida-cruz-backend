package com.vidacruz.triage.domain.port.in;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Puerto de entrada: contrato para actualizar el estado de un paciente.
 * El controlador invoca este puerto; la implementación vive en ActualizarEstadoUseCase.
 */
public interface ActualizarEstadoPort {

    Mono<Paciente> actualizarEstado(UUID pacienteId, String nuevoEstado);
}
