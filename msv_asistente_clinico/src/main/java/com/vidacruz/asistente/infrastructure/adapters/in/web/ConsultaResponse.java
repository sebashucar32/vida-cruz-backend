package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.model.RespuestaConsulta;

import java.util.List;

public record ConsultaResponse(String respuesta, List<FuenteResponse> fuentes) {

    public static ConsultaResponse from(RespuestaConsulta resultado) {
        List<FuenteResponse> fuentes = resultado.fuentes().stream()
                .map(fuente -> new FuenteResponse(fuente.protocolo(), fuente.seccion()))
                .toList();
        return new ConsultaResponse(resultado.respuesta(), fuentes);
    }
}
