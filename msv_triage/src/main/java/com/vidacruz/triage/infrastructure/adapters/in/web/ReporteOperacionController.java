package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.port.in.GenerarReporteOperacionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.Instant;

@RestController
@RequestMapping("/triage/reportes")
public class ReporteOperacionController {

    private final GenerarReporteOperacionPort generarReporteOperacionPort;

    public ReporteOperacionController(GenerarReporteOperacionPort generarReporteOperacionPort) {
        this.generarReporteOperacionPort = generarReporteOperacionPort;
    }

    @GetMapping("/operacion")
    public Flux<ReporteOperacionResponse> operar(
            @RequestParam("desde") Instant desde,
            @RequestParam("hasta") Instant hasta) {
        return generarReporteOperacionPort.generar(desde, hasta)
                .map(ReporteOperacionResponse::from);
    }
}
