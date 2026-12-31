package com.vidacruz.triage.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro inmutable de auditoría clínica (RN-04).
 *
 * Se crea en cada transición de estado y nunca se borra a través de la API.
 */
public class AuditEntry {

    private final UUID id;
    private final UUID pacienteId;
    private final String estadoAnterior;
    private final String estadoNuevo;
    private final String tipoEvento;
    private final Instant timestamp;

    public AuditEntry(UUID pacienteId, String estadoAnterior, String estadoNuevo, String tipoEvento) {
        this.id            = UUID.randomUUID();
        this.pacienteId    = pacienteId;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo   = estadoNuevo;
        this.tipoEvento    = tipoEvento;
        this.timestamp     = Instant.now();
    }

    public UUID getId()              { return id; }
    public UUID getPacienteId()      { return pacienteId; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public String getEstadoNuevo()   { return estadoNuevo; }
    public String getTipoEvento()    { return tipoEvento; }
    public Instant getTimestamp()    { return timestamp; }
}
