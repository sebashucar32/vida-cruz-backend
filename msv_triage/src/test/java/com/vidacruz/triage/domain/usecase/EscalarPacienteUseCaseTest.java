package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.AlertaEscalamientoPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import com.vidacruz.triage.domain.port.out.TransaccionPort;
import com.vidacruz.triage.domain.port.out.MetricasTriagePort;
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

    /** Transacción transparente: ejecuta la operación tal cual. */
    private static final TransaccionPort SIN_TRANSACCION = new TransaccionPort() {
        @Override
        public <T> Mono<T> ejecutar(Mono<T> operacion) {
            return operacion;
        }
    };

    @Mock
    private PacienteRepositoryPort pacientes;

    @Mock
    private AuditoriaRepositoryPort auditoria;

    @Mock
    private PacienteEventoPort eventos;

    @Mock
    private AlertaEscalamientoPort alertas;

    @Mock
    private MetricasTriagePort metricas;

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
        when(pacientes.marcarComoEscalado(paciente.getId())).thenReturn(Mono.just(true));
        when(auditoria.registrar(any())).thenReturn(Mono.empty());
        when(eventos.publicarPacienteEscalado(paciente)).thenReturn(Mono.empty());
        when(alertas.publicar(any())).thenReturn(Mono.empty());

        EscalarPacienteUseCase useCase = new EscalarPacienteUseCase(
                pacientes,
                auditoria,
                eventos,
                alertas,
                SIN_TRANSACCION,
                metricas,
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
                SIN_TRANSACCION,
                metricas,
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

    @Test
    void escalaACadaNivelSegunSuPropioSla() {
        // 6 minutos de espera: vence CRITICO (5 min) pero no URGENTE (10 min)
        Paciente critico = esperando(NivelTriage.CRITICO, 6);
        Paciente urgente = esperando(NivelTriage.URGENTE, 6);
        repositorioFiltraPorLimite(critico, urgente);
        when(pacientes.marcarComoEscalado(critico.getId())).thenReturn(Mono.just(true));
        when(auditoria.registrar(any())).thenReturn(Mono.empty());
        when(eventos.publicarPacienteEscalado(critico)).thenReturn(Mono.empty());
        when(alertas.publicar(any())).thenReturn(Mono.empty());

        StepVerifier.create(casoDeUso().evaluarSlaVencidos()).verifyComplete();

        verify(eventos).publicarPacienteEscalado(critico);
        verify(metricas).pacienteEscalado(NivelTriage.CRITICO);
        verify(pacientes, never()).marcarComoEscalado(urgente.getId());
    }

    @Test
    void noAuditaNiPublicaSiElPacienteYaNoCorrespondeEscalarlo() {
        // Entró a consulta, o lo escaló otra réplica, después de la consulta de candidatos
        Paciente paciente = esperando(NivelTriage.CRITICO, 6);
        repositorioFiltraPorLimite(paciente);
        when(pacientes.marcarComoEscalado(paciente.getId())).thenReturn(Mono.just(false));

        StepVerifier.create(casoDeUso().evaluarSlaVencidos()).verifyComplete();

        org.mockito.Mockito.verifyNoInteractions(auditoria, eventos, alertas, metricas);
    }

    @Test
    void elFalloDeUnPacienteNoDetieneLaRonda() {
        Paciente conFallo = esperando(NivelTriage.CRITICO, 6);
        Paciente siguiente = esperando(NivelTriage.CRITICO, 6);
        repositorioFiltraPorLimite(conFallo, siguiente);
        when(pacientes.marcarComoEscalado(conFallo.getId()))
                .thenReturn(Mono.error(new IllegalStateException("BD no disponible")));
        when(pacientes.marcarComoEscalado(siguiente.getId())).thenReturn(Mono.just(true));
        when(auditoria.registrar(any())).thenReturn(Mono.empty());
        when(eventos.publicarPacienteEscalado(siguiente)).thenReturn(Mono.empty());
        when(alertas.publicar(any())).thenReturn(Mono.empty());

        StepVerifier.create(casoDeUso().evaluarSlaVencidos()).verifyComplete();

        verify(eventos).publicarPacienteEscalado(siguiente);
    }

    /** Imita la consulta real: solo devuelve pacientes registrados antes del límite recibido. */
    private void repositorioFiltraPorLimite(Paciente... registrados) {
        when(pacientes.buscarRegistradosSinEscalarAntesde(any(Instant.class))).thenAnswer(invocacion -> {
            Instant limite = invocacion.getArgument(0);
            return Flux.just(registrados).filter(p -> p.getFechaRegistro().isBefore(limite));
        });
    }

    private EscalarPacienteUseCase casoDeUso() {
        return new EscalarPacienteUseCase(
                pacientes, auditoria, eventos, alertas, SIN_TRANSACCION, metricas, 300, 600, 1800, 3600, 7200);
    }

    private Paciente esperando(NivelTriage nivel, long minutos) {
        Instant registro = Instant.now().minusSeconds(minutos * 60);
        return new Paciente(UUID.randomUUID(), "Paciente de prueba", 40, 80, 120, 70, 97, 37.0, 3, 15,
                "dolor leve", nivel, "REGISTRADO", false, registro, registro);
    }
}
