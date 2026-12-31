package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * Adaptador de salida: traduce entre el modelo de dominio Paciente
 * y la entidad de persistencia PacienteEntity.
 *
 * Implementa PacienteRepositoryPort para que el dominio solo vea la interfaz.
 */
@Component
public class PacientePersistenceAdapter implements PacienteRepositoryPort {

    private final PacienteR2dbcRepository repository;

    public PacientePersistenceAdapter(PacienteR2dbcRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<Paciente> guardar(Paciente paciente) {
        PacienteEntity entity = toEntity(paciente);
        return repository.save(entity)
                .map(saved -> paciente);
    }

    @Override
    public Mono<Paciente> buscarPorId(UUID id) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Paciente no encontrado: " + id)))
                .map(this::toDomain);
    }

    @Override
    public Mono<Paciente> actualizarEstado(UUID id, String nuevoEstado, Instant fechaUltimoEstado) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Paciente no encontrado: " + id)))
                .flatMap(entity -> {
                    entity.setEstado(nuevoEstado);
                    entity.setFechaUltimoEstado(fechaUltimoEstado);
                    return repository.save(entity);
                })
                .map(this::toDomain);
    }

    @Override
    public Flux<Paciente> buscarRegistradosSinEscalarAntesde(Instant limite) {
        return repository.findRegistradosSinEscalarAntesDe(limite)
                .map(this::toDomain);
    }

    @Override
    public Mono<Void> marcarComoEscalado(UUID id) {
        return repository.updateEscaladoById(id).then();
    }

    // ----------------------------------------------------------------
    // Mapeos dominio ↔ entidad
    // ----------------------------------------------------------------

    /** Dominio → Entidad (solo para INSERT de nuevo paciente). */
    private PacienteEntity toEntity(Paciente p) {
        PacienteEntity e = new PacienteEntity();
        e.setId(p.getId());
        e.setNombreCompleto(p.getNombreCompleto());
        e.setEdad(p.getEdad());
        e.setFrecuenciaCardiaca(p.getFrecuenciaCardiaca());
        e.setPresionSistolica(p.getPresionSistolica());
        e.setPresionDiastolica(p.getPresionDiastolica());
        e.setSpO2(p.getSpO2());
        e.setTemperatura(p.getTemperatura());
        e.setDolor(p.getDolor());
        e.setGcs(p.getGcs());
        e.setQuejaPrincipal(p.getQuejaPrincipal());
        e.setNivelTriage(p.getNivelTriage().name());
        e.setEstado(p.getEstado());
        e.setEscalado(p.isEscalado());
        e.setFechaRegistro(p.getFechaRegistro());
        e.setFechaUltimoEstado(p.getFechaUltimoEstado());
        e.markAsNew();
        return e;
    }

    /** Entidad → Dominio (rehidratación). */
    private Paciente toDomain(PacienteEntity e) {
        return new Paciente(
                e.getId(),
                e.getNombreCompleto(),
                e.getEdad(),
                e.getFrecuenciaCardiaca(),
                e.getPresionSistolica(),
                e.getPresionDiastolica(),
                e.getSpO2(),
                e.getTemperatura(),
                e.getDolor(),
                e.getGcs(),
                e.getQuejaPrincipal(),
                NivelTriage.valueOf(e.getNivelTriage()),
                e.getEstado(),
                e.isEscalado(),
                e.getFechaRegistro(),
                e.getFechaUltimoEstado()
        );
    }
}
