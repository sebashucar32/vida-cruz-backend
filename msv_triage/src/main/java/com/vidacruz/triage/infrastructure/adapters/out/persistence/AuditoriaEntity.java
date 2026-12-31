package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Entidad de persistencia para la tabla auditoria_eventos (RN-04).
 * Implementa Persistable para forzar INSERT cuando el ID viene del dominio.
 */
@Table("auditoria_eventos")
public class AuditoriaEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Transient
    private boolean isNew = false;

    @Column("paciente_id")
    private UUID pacienteId;

    @Column("estado_anterior")
    private String estadoAnterior;

    @Column("estado_nuevo")
    private String estadoNuevo;

    @Column("tipo_evento")
    private String tipoEvento;

    private Instant timestamp;

    public AuditoriaEntity() {}

    public UUID getId()               { return id; }
    public void setId(UUID id)        { this.id = id; }

    public UUID getPacienteId()                   { return pacienteId; }
    public void setPacienteId(UUID pacienteId)    { this.pacienteId = pacienteId; }

    public String getEstadoAnterior()                     { return estadoAnterior; }
    public void setEstadoAnterior(String estadoAnterior)  { this.estadoAnterior = estadoAnterior; }

    public String getEstadoNuevo()                  { return estadoNuevo; }
    public void setEstadoNuevo(String estadoNuevo)  { this.estadoNuevo = estadoNuevo; }

    public String getTipoEvento()                   { return tipoEvento; }
    public void setTipoEvento(String tipoEvento)    { this.tipoEvento = tipoEvento; }

    public Instant getTimestamp()               { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    @Override
    public boolean isNew() { return isNew; }

    public void markAsNew() { this.isNew = true; }
}
