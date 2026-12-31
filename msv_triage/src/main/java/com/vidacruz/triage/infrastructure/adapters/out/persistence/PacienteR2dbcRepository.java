package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import java.util.UUID;

/**
 * Repositorio reactivo de Spring Data R2DBC.
 *
 * Spring genera la implementación en tiempo de arranque.
 * Solo se usa dentro del adaptador de persistencia; el dominio
 * nunca conoce esta interfaz.
 */
public interface PacienteR2dbcRepository extends ReactiveCrudRepository<PacienteEntity, UUID> {
}
