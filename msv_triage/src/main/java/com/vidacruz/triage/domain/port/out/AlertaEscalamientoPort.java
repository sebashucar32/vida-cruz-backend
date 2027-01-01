package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.AlertaEscalamiento;
import reactor.core.publisher.Mono;

public interface AlertaEscalamientoPort {
    Mono<Void> publicar(AlertaEscalamiento alerta);
}
