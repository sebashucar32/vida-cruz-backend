package com.vidacruz.triage.domain.port.in;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Puerto de entrada: contrato para consultar un paciente por ID.
 * El controlador invoca este puerto; la implementación vive en ObtenerPacienteUseCase.
 */
public interface ObtenerPacientePort {

    Mono<Paciente> obtener(UUID pacienteId);
}
