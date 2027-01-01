package com.vidacruz.asistente.infrastructure.adapters.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConsultaRequest(
        @NotBlank(message = "La pregunta es obligatoria")
        @Size(max = 1000, message = "La pregunta no debe superar los 1000 caracteres")
        String pregunta
) {}
