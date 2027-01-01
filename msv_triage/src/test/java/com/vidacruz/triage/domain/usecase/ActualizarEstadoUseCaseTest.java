package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.model.TransicionEstadoInvalidaException;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActualizarEstadoUseCaseTest {

    @Mock
    private PacienteRepositoryPort pacientes;

    @Mock
    private AuditoriaRepositoryPort auditoria;

    @Mock
    private PacienteEventoPort eventos;

    private ActualizarEstadoUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ActualizarEstadoUseCase(pacientes, auditoria, eventos);
    }

    @Test
    void registraAuditoriaYPublicaEventoAlPasarAConsulta() {
        UUID id = UUID.randomUUID();
        Paciente paciente = paciente(id, "REGISTRADO");
        when(pacientes.buscarPorId(id)).thenReturn(Mono.just(paciente));
        when(pacientes.actualizarEstado(eq(id), eq("EN_CONSULTA"), any(Instant.class)))
                .thenAnswer(invocation -> {
                    Paciente actualizado = paciente(id, "EN_CONSULTA");
                    return Mono.just(actualizado);
                });
        when(auditoria.registrar(any())).thenReturn(Mono.empty());
        when(eventos.publicarPacienteEnConsulta(any(Paciente.class))).thenReturn(Mono.empty());

        StepVerifier.create(useCase.actualizarEstado(id, "EN_CONSULTA"))
                .assertNext(actualizado -> org.assertj.core.api.Assertions
                        .assertThat(actualizado.getEstado()).isEqualTo("EN_CONSULTA"))
                .verifyComplete();

        verify(auditoria).registrar(any());
        verify(eventos).publicarPacienteEnConsulta(any(Paciente.class));
    }

    @Test
    void rechazaUnaTransicionInvalida() {
        UUID id = UUID.randomUUID();
        Paciente paciente = paciente(id, "ALTA");
        when(pacientes.buscarPorId(id)).thenReturn(Mono.just(paciente));

        StepVerifier.create(useCase.actualizarEstado(id, "EN_CONSULTA"))
                .expectError(TransicionEstadoInvalidaException.class)
                .verify();
    }

    private Paciente paciente(UUID id, String estado) {
        return new Paciente(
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
                estado,
                false,
                Instant.now().minusSeconds(20 * 60),
                Instant.now().minusSeconds(5 * 60)
        );
    }
}
