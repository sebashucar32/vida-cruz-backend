package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.AuditEntry;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: contrato para registrar entradas de auditoría (RN-04).
 *
 * Solo tiene operación de escritura; la auditoría no se puede borrar por API.
 */
public interface AuditoriaRepositoryPort {

    Mono<Void> registrar(AuditEntry entry);
}
