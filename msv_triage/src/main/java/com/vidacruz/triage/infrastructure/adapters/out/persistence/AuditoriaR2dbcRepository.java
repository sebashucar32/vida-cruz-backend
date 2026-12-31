package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import java.util.UUID;

/**
 * Repositorio reactivo para la tabla auditoria_eventos.
 * Solo se usa dentro del adaptador de auditoría; el dominio nunca lo conoce.
 */
public interface AuditoriaR2dbcRepository extends ReactiveCrudRepository<AuditoriaEntity, UUID> {
}
