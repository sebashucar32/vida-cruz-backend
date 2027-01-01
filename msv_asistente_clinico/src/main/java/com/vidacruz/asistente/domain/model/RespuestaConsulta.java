package com.vidacruz.asistente.domain.model;

import java.util.List;

public record RespuestaConsulta(String respuesta, List<FuenteProtocolo> fuentes) {}
