package com.vidacruz.triage.infrastructure.adapters.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Body del PATCH /triage/pacientes/{id}/estado.
 */
public record ActualizarEstadoRequest(

        @NotBlank(message = "El estado no puede estar vacío")
        @Pattern(regexp = "REGISTRADO|EN_CONSULTA|ALTA",
                 message = "Estado inválido. Valores permitidos: REGISTRADO, EN_CONSULTA, ALTA")
        String estado
) {}
