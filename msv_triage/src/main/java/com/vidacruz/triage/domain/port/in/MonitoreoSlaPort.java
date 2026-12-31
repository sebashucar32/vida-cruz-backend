package com.vidacruz.triage.domain.port.in;

import reactor.core.publisher.Mono;

/**
 * Puerto de entrada: contrato para ejecutar una ronda de monitoreo SLA.
 *
 * El scheduler de infraestructura invoca este puerto; la implementación
 * vive en EscalarPacienteUseCase.
 */
public interface MonitoreoSlaPort {

    /**
     * Evalúa todos los pacientes en estado REGISTRADO que superaron su SLA
     * sin haber entrado a consulta y los escala si corresponde (RN-02 / RN-03).
     *
     * @return Mono<Void> que completa cuando termina la ronda de evaluación
     */
    Mono<Void> evaluarSlaVencidos();
}
