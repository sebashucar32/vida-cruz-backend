package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import com.vidacruz.triage.domain.port.in.GenerarReporteOperacionPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReporteOperacionControllerTest {

    @Test
    void exponeElReporteAgrupadoPorHora() {
        GenerarReporteOperacionPort useCase = mock(GenerarReporteOperacionPort.class);
        Instant desde = Instant.parse("2026-12-31T10:00:00Z");
        Instant hasta = Instant.parse("2026-12-31T12:00:00Z");
        ReporteOperacion reporte = new ReporteOperacion(
                desde,
                3,
                Map.of("CRITICO", 1L, "URGENTE", 2L),
                7.25,
                10.5
        );
        when(useCase.generar(desde, hasta)).thenReturn(Flux.just(reporte));

        WebTestClient client = WebTestClient.bindToController(
                new ReporteOperacionController(useCase)).build();

        client.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/triage/reportes/operacion")
                        .queryParam("desde", "2026-12-31T10:00:00Z")
                        .queryParam("hasta", "2026-12-31T12:00:00Z")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].totalPacientes").isEqualTo(3)
                .jsonPath("$[0].conteoPorNivel.CRITICO").isEqualTo(1)
                .jsonPath("$[0].tiempoPromedioEsperaMinutos").isEqualTo(7.25)
                .jsonPath("$[0].p95EsperaMinutos").isEqualTo(10.5);
    }
}
