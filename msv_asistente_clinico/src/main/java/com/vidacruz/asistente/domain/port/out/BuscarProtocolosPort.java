package com.vidacruz.asistente.domain.port.out;

import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import reactor.core.publisher.Flux;

public interface BuscarProtocolosPort {

    Flux<ProtocoloSeccion> buscarPorPregunta(String pregunta);
}
