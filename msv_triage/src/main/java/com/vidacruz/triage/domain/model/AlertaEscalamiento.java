package com.vidacruz.triage.domain.model;

import java.time.Instant;
import java.util.UUID;

public record AlertaEscalamiento(
        UUID pacienteId,
        String nombreNivel,
        int slaMinutos,
        String estado,
        Instant fechaRegistro,
        Instant generadoEn
) {
}
