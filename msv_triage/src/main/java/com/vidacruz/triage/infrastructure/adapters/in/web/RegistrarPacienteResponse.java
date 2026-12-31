package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.Paciente;

import java.time.Instant;
import java.util.UUID;

/**
 * Respuesta del POST /triage/pacientes.
 *
 * Contiene exactamente los campos requeridos por la especificación:
 * id, nivelTriage, slaMinutos, estado y fechaRegistro.
 *
 * Record: inmutable, construido desde el modelo de dominio.
 */
public record RegistrarPacienteResponse(
        UUID id,
        String nivelTriage,
        int slaMinutos,
        String estado,
        Instant fechaRegistro
) {
    /** Mapea el dominio Paciente al DTO de respuesta. */
    public static RegistrarPacienteResponse from(Paciente paciente) {
        return new RegistrarPacienteResponse(
                paciente.getId(),
                paciente.getNivelTriage().name(),
                paciente.getNivelTriage().getSlaMinutos(),
                paciente.getEstado(),
                paciente.getFechaRegistro()
        );
    }
}
