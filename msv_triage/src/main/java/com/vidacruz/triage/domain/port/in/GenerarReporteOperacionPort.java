package com.vidacruz.triage.domain.port.in;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import reactor.core.publisher.Flux;

import java.time.Instant;

public interface GenerarReporteOperacionPort {
    Flux<ReporteOperacion> generar(Instant desde, Instant hasta);
}
