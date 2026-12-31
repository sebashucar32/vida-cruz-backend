package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.Paciente;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Respuesta del PATCH /triage/pacientes/{id}/estado y GET /triage/pacientes/{id}.
 *
 * El flag {@code escalado} refleja el valor persistente en base de datos (RN-03),
 * no una inferencia del nivel de triage.
 */
public record PacienteDetalleResponse(
        UUID id,
        String nombreCompleto,
        int edad,
        int frecuenciaCardiaca,
        int presionSistolica,
        int presionDiastolica,
        int spO2,
        double temperatura,
        int dolor,
        int gcs,
        String quejaPrincipal,
        String nivelTriage,
        int slaMinutos,
        String estado,
        boolean escalado,
        long segundosEnEstadoActual,
        Instant fechaRegistro,
        Instant fechaUltimoEstado
) {
    public static PacienteDetalleResponse from(Paciente p) {
        long segundos = Duration.between(p.getFechaUltimoEstado(), Instant.now()).getSeconds();

        return new PacienteDetalleResponse(
                p.getId(),
                p.getNombreCompleto(),
                p.getEdad(),
                p.getFrecuenciaCardiaca(),
                p.getPresionSistolica(),
                p.getPresionDiastolica(),
                p.getSpO2(),
                p.getTemperatura(),
                p.getDolor(),
                p.getGcs(),
                p.getQuejaPrincipal(),
                p.getNivelTriage().name(),
                p.getNivelTriage().getSlaMinutos(),
                p.getEstado(),
                p.isEscalado(),           // flag persistente, no inferido del nivel
                Math.max(0, segundos),
                p.getFechaRegistro(),
                p.getFechaUltimoEstado()
        );
    }
}
