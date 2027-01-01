package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import reactor.core.publisher.Flux;

import java.time.Instant;

public interface ReporteOperacionRepositoryPort {
    Flux<ReporteOperacion> obtenerReporte(Instant desde, Instant hasta);
}
