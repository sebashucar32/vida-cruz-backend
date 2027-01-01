package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ObtenerPacienteUseCaseTest {

    @Mock
    private PacienteRepositoryPort pacientes;

    @Test
    void devuelveElPacienteDelRepositorio() {
        UUID id = UUID.randomUUID();
        Paciente paciente = new Paciente(
                id,
                "Paciente de prueba",
                40,
                80,
                120,
                70,
                97,
                37.0,
                3,
                15,
                "dolor leve",
                NivelTriage.URGENTE,
                "REGISTRADO",
                false,
                Instant.now(),
                Instant.now()
        );
        when(pacientes.buscarPorId(id)).thenReturn(Mono.just(paciente));

        ObtenerPacienteUseCase useCase = new ObtenerPacienteUseCase(pacientes);

        StepVerifier.create(useCase.obtener(id))
                .expectNext(paciente)
                .verifyComplete();
        verify(pacientes).buscarPorId(id);
    }
}
