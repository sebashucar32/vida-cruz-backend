package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * Repositorio reactivo de Spring Data R2DBC.
 *
 * Spring genera la implementación en tiempo de arranque.
 * Solo se usa dentro del adaptador de persistencia; el dominio
 * nunca conoce esta interfaz.
 */
public interface PacienteR2dbcRepository extends ReactiveCrudRepository<PacienteEntity, UUID> {

    /**
     * Pacientes en estado REGISTRADO, no escalados aún y cuya fecha de registro
     * es anterior al límite dado (SLA vencido).
     * Usado por el scheduler de monitoreo SLA.
     */
    @Query("SELECT * FROM pacientes " +
           "WHERE estado = 'REGISTRADO' " +
           "AND escalado = false " +
           "AND fecha_registro < :limite")
    Flux<PacienteEntity> findRegistradosSinEscalarAntesDe(Instant limite);

    /**
     * Escala al paciente solo si sigue REGISTRADO y sin escalar (RN-03).
     * Devuelve las filas afectadas: 1 si lo escaló, 0 si no correspondía.
     */
    @Modifying
    @Query("UPDATE pacientes SET escalado = true " +
           "WHERE id = :id AND estado = 'REGISTRADO' AND escalado = false")
    Mono<Integer> escalarSiCorresponde(UUID id);

    /**
     * Cambia el estado solo si el actual es el esperado. No toca las demás columnas,
     * para no pisar un escalamiento simultáneo.
     */
    @Modifying
    @Query("UPDATE pacientes SET estado = :nuevoEstado, fecha_ultimo_estado = :fecha " +
           "WHERE id = :id AND estado = :estadoEsperado")
    Mono<Integer> cambiarEstado(UUID id, String estadoEsperado, String nuevoEstado, Instant fecha);
}
