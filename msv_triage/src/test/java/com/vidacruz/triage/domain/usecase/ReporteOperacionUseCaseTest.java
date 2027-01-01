package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import com.vidacruz.triage.domain.port.out.ReporteOperacionRepositoryPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReporteOperacionUseCaseTest {

    @Test
    void delegaElRangoAlRepositorio() {
        ReporteOperacionRepositoryPort repository = mock(ReporteOperacionRepositoryPort.class);
        Instant desde = Instant.parse("2026-12-31T10:00:00Z");
        Instant hasta = Instant.parse("2026-12-31T12:00:00Z");
        ReporteOperacion reporte = new ReporteOperacion(
                desde,
                2,
                Map.of("CRITICO", 1L, "URGENTE", 1L),
                8.5,
                12.0
        );
        when(repository.obtenerReporte(desde, hasta)).thenReturn(Flux.just(reporte));

        ReporteOperacionUseCase useCase = new ReporteOperacionUseCase(repository);

        StepVerifier.create(useCase.generar(desde, hasta))
                .expectNext(reporte)
                .verifyComplete();
        verify(repository).obtenerReporte(desde, hasta);
    }

    @Test
    void rechazaUnRangoInvertido() {
        ReporteOperacionRepositoryPort repository = mock(ReporteOperacionRepositoryPort.class);
        ReporteOperacionUseCase useCase = new ReporteOperacionUseCase(repository);

        Instant desde = Instant.parse("2026-12-31T12:00:00Z");
        Instant hasta = Instant.parse("2026-12-31T10:00:00Z");

        StepVerifier.create(useCase.generar(desde, hasta))
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException
                                && error.getMessage().contains("posterior"))
                .verify();
    }
}
