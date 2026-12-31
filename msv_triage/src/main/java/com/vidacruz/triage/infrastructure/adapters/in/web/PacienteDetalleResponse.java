package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.Paciente;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Respuesta del GET /triage/pacientes/{id}.
 *
 * Incluye datos completos del paciente, estado actual, flag de escalado
 * y tiempo transcurrido en el estado actual (en segundos).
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
        boolean escalado = "CRITICO".equals(p.getNivelTriage().name())
                        || "URGENTE".equals(p.getNivelTriage().name());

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
                escalado,
                Math.max(0, segundos),
                p.getFechaRegistro(),
                p.getFechaUltimoEstado()
        );
    }
}
