package com.vidacruz.asistente.domain.usecase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.EstadoUrgencias;
import com.vidacruz.asistente.domain.port.out.EstadoUrgenciasRepositoryPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EstadoUrgenciasUseCaseTest {

    @Test
    void delegaElCambioDeEstadoDelPacienteAlRepositorio() {
        EstadoUrgenciasRepositoryPort repository = mock(EstadoUrgenciasRepositoryPort.class);
        when(repository.actualizarPaciente("p-1", "URGENTE", "ALTA")).thenReturn(Mono.empty());

        EstadoUrgenciasUseCase useCase = new EstadoUrgenciasUseCase(repository, new ObjectMapper());

        StepVerifier.create(useCase.procesar(
                        "{\"id\":\"p-1\",\"nivelTriage\":\"URGENTE\",\"estado\":\"ALTA\"}"))
                .verifyComplete();

        verify(repository).actualizarPaciente("p-1", "URGENTE", "ALTA");
    }

    @Test
    void consultaElEstadoPersistido() {
        EstadoUrgenciasRepositoryPort repository = mock(EstadoUrgenciasRepositoryPort.class);
        EstadoUrgencias estado = new EstadoUrgencias(Map.of("CRITICO", 2L));
        when(repository.obtener()).thenReturn(Mono.just(estado));

        EstadoUrgenciasUseCase useCase = new EstadoUrgenciasUseCase(repository, new ObjectMapper());

        StepVerifier.create(useCase.consultar())
                .expectNext(estado)
                .verifyComplete();
    }
}
