package com.vidacruz.asistente.domain.port.in;

import reactor.core.publisher.Mono;

public interface ProcesarEventoTriagePort {
    Mono<Void> procesar(String payload);
}
