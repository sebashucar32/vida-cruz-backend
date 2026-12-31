package com.vidacruz.triage.infrastructure.adapters.in.web;

import jakarta.validation.constraints.*;

/**
 * Body del POST /triage/pacientes.
 *
 * Las anotaciones de Bean Validation rechazan con 400 cualquier campo
 * fuera de rango antes de que el caso de uso entre en acción.
 *
 * Record: inmutable y sin boilerplate, ideal para un DTO de entrada.
 */
public record RegistrarPacienteRequest(

        @NotBlank(message = "El nombre no puede estar vacío")
        @Size(min = 3, max = 100, message = "El nombre debe tener entre 3 y 100 caracteres")
        String nombreCompleto,

        @Min(value = 0,   message = "La edad mínima es 0 años")
        @Max(value = 120, message = "La edad máxima es 120 años")
        int edad,

        @Min(value = 20,  message = "La frecuencia cardíaca mínima es 20 bpm")
        @Max(value = 250, message = "La frecuencia cardíaca máxima es 250 bpm")
        int frecuenciaCardiaca,

        @Min(value = 60,  message = "La presión sistólica mínima es 60 mmHg")
        @Max(value = 260, message = "La presión sistólica máxima es 260 mmHg")
        int presionSistolica,

        @Min(value = 30,  message = "La presión diastólica mínima es 30 mmHg")
        @Max(value = 160, message = "La presión diastólica máxima es 160 mmHg")
        int presionDiastolica,

        @Min(value = 70,  message = "El SpO2 mínimo es 70%")
        @Max(value = 100, message = "El SpO2 máximo es 100%")
        int spO2,

        @DecimalMin(value = "34.0", message = "La temperatura mínima es 34.0 °C")
        @DecimalMax(value = "42.0", message = "La temperatura máxima es 42.0 °C")
        double temperatura,

        @Min(value = 0,  message = "El dolor mínimo es 0")
        @Max(value = 10, message = "El dolor máximo es 10")
        int dolor,

        @Min(value = 3,  message = "El GCS mínimo es 3")
        @Max(value = 15, message = "El GCS máximo es 15")
        int gcs,

        // Texto libre, puede ser nulo o vacío
        String quejaPrincipal
) {}
