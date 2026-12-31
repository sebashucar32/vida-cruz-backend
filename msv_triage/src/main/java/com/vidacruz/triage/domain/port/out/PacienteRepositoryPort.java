package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * Puerto de salida: contrato para persistir y consultar pacientes.
 *
 * El dominio lo declara; la infraestructura lo implementa (R2DBC).
 */
public interface PacienteRepositoryPort {

    Mono<Paciente> guardar(Paciente paciente);

    Mono<Paciente> buscarPorId(UUID id);

    Mono<Paciente> actualizarEstado(UUID id, String nuevoEstado, Instant fechaUltimoEstado);

    /**
     * Devuelve todos los pacientes en estado REGISTRADO cuya fechaRegistro
     * es anterior al instante límite proporcionado y que aún no han sido escalados.
     * Lo usa el scheduler de monitoreo SLA (RN-02 / RN-03).
     *
     * @param limite instante antes del cual el paciente debió haber entrado a consulta
     */
    Flux<Paciente> buscarRegistradosSinEscalarAntesde(Instant limite);

    /**
     * Marca el flag {@code escalado = true} para el paciente indicado.
     * Operación atómica: solo actualiza la columna escalado.
     */
    Mono<Void> marcarComoEscalado(UUID id);
}
