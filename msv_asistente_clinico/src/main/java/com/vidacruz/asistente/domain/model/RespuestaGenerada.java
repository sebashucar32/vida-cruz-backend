package com.vidacruz.asistente.domain.model;

import java.util.List;

/**
 * Salida del LLM sin validar. Nunca se devuelve al médico directamente:
 * antes pasa por las comprobaciones de RN-05 en ConsultarProtocolosUseCase.
 */
public record RespuestaGenerada(boolean hayProtocolo, String respuesta, List<FuenteProtocolo> fuentes) {

    public RespuestaGenerada {
        fuentes = fuentes == null ? List.of() : List.copyOf(fuentes);
    }
}
