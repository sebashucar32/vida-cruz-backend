package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.AlertaEscalamientoPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EscalarPacienteUseCaseTest {

    @Mock
    private PacienteRepositoryPort pacientes;

    @Mock
    private AuditoriaRepositoryPort auditoria;

    @Mock
    private PacienteEventoPort eventos;

    @Mock
    private AlertaEscalamientoPort alertas;

    @Test
    void publicaLaAlertaCuandoEscalaUnPaciente() {
        Paciente paciente = new Paciente(
                UUID.randomUUID(),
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
                Instant.now().minusSeconds(700),
                Instant.now().minusSeconds(700)
        );

        when(pacientes.buscarRegistradosSinEscalarAntesde(any(Instant.class)))
                .thenReturn(Flux.just(paciente));
        when(pacientes.marcarComoEscalado(paciente.getId())).thenReturn(Mono.empty());
        when(auditoria.registrar(any())).thenReturn(Mono.empty());
        when(eventos.publicarPacienteEscalado(paciente)).thenReturn(Mono.empty());
        when(alertas.publicar(any())).thenReturn(Mono.empty());

        EscalarPacienteUseCase useCase = new EscalarPacienteUseCase(
                pacientes,
                auditoria,
                eventos,
                alertas,
                300,
                600,
                1800,
                3600,
                7200
        );

        StepVerifier.create(useCase.evaluarSlaVencidos()).verifyComplete();

        verify(pacientes).marcarComoEscalado(paciente.getId());
        verify(alertas).publicar(any());
    }

    @Test
    void noDuplicaElEscalamientoCuandoElPacienteYaEstaEscalado() {
        Paciente paciente = new Paciente(
                UUID.randomUUID(),
                "Paciente ya escalado",
                40,
                80,
                120,
                70,
                97,
                37.0,
                3,
                15,
                "dolor leve",
                NivelTriage.CRITICO,
                "REGISTRADO",
                true,
                Instant.now().minusSeconds(20 * 60),
                Instant.now().minusSeconds(20 * 60)
        );
        when(pacientes.buscarRegistradosSinEscalarAntesde(any(Instant.class)))
                .thenReturn(Flux.just(paciente));

        EscalarPacienteUseCase useCase = new EscalarPacienteUseCase(
                pacientes,
                auditoria,
                eventos,
                alertas,
                300,
                600,
                1800,
                3600,
                7200
        );

        StepVerifier.create(useCase.evaluarSlaVencidos()).verifyComplete();

        verify(pacientes, never()).marcarComoEscalado(any());
        verify(auditoria, never()).registrar(any());
        verify(eventos, never()).publicarPacienteEscalado(any());
        verify(alertas, never()).publicar(any());
    }
}
