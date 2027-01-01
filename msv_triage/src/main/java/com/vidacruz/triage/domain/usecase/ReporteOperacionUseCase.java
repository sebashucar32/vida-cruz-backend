package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.ReporteOperacion;
import com.vidacruz.triage.domain.port.in.GenerarReporteOperacionPort;
import com.vidacruz.triage.domain.port.out.ReporteOperacionRepositoryPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Instant;

@Service
public class ReporteOperacionUseCase implements GenerarReporteOperacionPort {

    private final ReporteOperacionRepositoryPort repositoryPort;

    public ReporteOperacionUseCase(ReporteOperacionRepositoryPort repositoryPort) {
        this.repositoryPort = repositoryPort;
    }

    @Override
    public Flux<ReporteOperacion> generar(Instant desde, Instant hasta) {
        if (desde == null || hasta == null) {
            return Flux.error(new IllegalArgumentException("Los parámetros desde y hasta son obligatorios"));
        }
        if (hasta.isBefore(desde) || hasta.equals(desde)) {
            return Flux.error(new IllegalArgumentException(
                    "El parámetro hasta debe ser posterior al parámetro desde"));
        }
        return repositoryPort.obtenerReporte(desde, hasta);
    }
}
