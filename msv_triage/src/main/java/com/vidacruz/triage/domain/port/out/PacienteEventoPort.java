package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.Paciente;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: contrato para publicar eventos de paciente en Kafka.
 *
 * El dominio lo declara; la infraestructura lo implementa (Kafka).
 */
public interface PacienteEventoPort {

    Mono<Void> publicarPacienteRegistrado(Paciente paciente);

    Mono<Void> publicarPacienteEnConsulta(Paciente paciente);

    Mono<Void> publicarPacienteAlta(Paciente paciente);

    /** Publica el evento de escalamiento automático por SLA vencido (RN-02 / RN-03). */
    Mono<Void> publicarPacienteEscalado(Paciente paciente);
}
