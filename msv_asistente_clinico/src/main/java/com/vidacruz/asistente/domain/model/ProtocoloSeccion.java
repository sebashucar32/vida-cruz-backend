package com.vidacruz.asistente.domain.model;

import java.util.List;

public record ProtocoloSeccion(
        String protocolo,
        String titulo,
        String seccion,
        String contenido,
        List<String> palabrasClave
) {}
