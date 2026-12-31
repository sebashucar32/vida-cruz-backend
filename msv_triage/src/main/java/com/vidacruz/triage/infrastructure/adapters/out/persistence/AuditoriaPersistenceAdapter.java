package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de salida: persiste entradas de auditoría en la tabla auditoria_eventos.
 */
@Component
public class AuditoriaPersistenceAdapter implements AuditoriaRepositoryPort {

    private final AuditoriaR2dbcRepository repository;

    public AuditoriaPersistenceAdapter(AuditoriaR2dbcRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<Void> registrar(AuditEntry entry) {
        AuditoriaEntity entity = toEntity(entry);
        return repository.save(entity).then();
    }

    private AuditoriaEntity toEntity(AuditEntry e) {
        AuditoriaEntity entity = new AuditoriaEntity();
        entity.setId(e.getId());
        entity.setPacienteId(e.getPacienteId());
        entity.setEstadoAnterior(e.getEstadoAnterior());
        entity.setEstadoNuevo(e.getEstadoNuevo());
        entity.setTipoEvento(e.getTipoEvento());
        entity.setTimestamp(e.getTimestamp());
        entity.markAsNew();
        return entity;
    }
}
