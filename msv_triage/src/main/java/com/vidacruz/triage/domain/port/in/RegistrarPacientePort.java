package com.vidacruz.triage.domain.port.in;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Mono;

/**
 * Puerto de entrada: define el contrato que el controlador HTTP invoca.
 *
 * El adaptador web llama a este puerto; la implementación vive en el usecase.
 */
public interface RegistrarPacientePort {

    /**
     * Registra un paciente, lo clasifica y publica el evento Kafka.
     *
     * @param paciente objeto de dominio ya construido desde el request
     * @return el mismo paciente con nivelTriage asignado
     */
    Mono<Paciente> registrar(Paciente paciente);
}
