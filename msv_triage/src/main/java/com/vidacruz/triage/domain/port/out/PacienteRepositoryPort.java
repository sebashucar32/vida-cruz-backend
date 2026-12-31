package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Puerto de salida: contrato para persistir y consultar pacientes.
 *
 * El dominio lo declara; la infraestructura lo implementa (R2DBC).
 */
public interface PacienteRepositoryPort {

    Mono<Paciente> guardar(Paciente paciente);

    Mono<Paciente> buscarPorId(UUID id);

    Mono<Paciente> actualizarEstado(UUID id, String nuevoEstado, java.time.Instant fechaUltimoEstado);
}
