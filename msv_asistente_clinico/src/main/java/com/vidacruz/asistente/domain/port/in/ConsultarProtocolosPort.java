package com.vidacruz.asistente.domain.port.in;

import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import reactor.core.publisher.Mono;

public interface ConsultarProtocolosPort {

    Mono<RespuestaConsulta> consultar(String pregunta);
}
