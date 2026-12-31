package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias para PacienteUseCase.
 *
 * Verifica la clasificación RN-01 y la orquestación de registro:
 * guardar en repositorio + publicar evento Kafka.
 */
@ExtendWith(MockitoExtension.class)
class PacienteUseCaseTest {

    @Mock
    private PacienteRepositoryPort repositoryPort;

    @Mock
    private PacienteEventoPort eventoPort;

    private PacienteUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new PacienteUseCase(repositoryPort, eventoPort);
    }

    // ----------------------------------------------------------------
    // Clasificación RN-01
    // ----------------------------------------------------------------

    @Test
    @DisplayName("FC > 120 → CRITICO (nivel 1)")
    void clasificaCriticoPorFrecuenciaCardiaca() {
        Paciente p = pacienteBase();
        p = new Paciente("Test", 30, 130, 120, 70, 95, 37.0, 3, 15, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.CRITICO))
            .verifyComplete();
    }

    @Test
    @DisplayName("FC < 40 → CRITICO (nivel 1)")
    void clasificaCriticoPorFrecuenciaCardiaca_baja() {
        Paciente p = new Paciente("Test", 30, 35, 120, 70, 95, 37.0, 3, 15, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.CRITICO))
            .verifyComplete();
    }

    @Test
    @DisplayName("SpO2 < 90 → CRITICO (nivel 1)")
    void clasificaCriticoPorSpO2() {
        Paciente p = new Paciente("Test", 30, 80, 120, 70, 85, 37.0, 3, 15, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.CRITICO))
            .verifyComplete();
    }

    @Test
    @DisplayName("GCS ≤ 8 → CRITICO (nivel 1)")
    void clasificaCriticoPorGCS() {
        Paciente p = new Paciente("Test", 30, 80, 120, 70, 95, 37.0, 3, 8, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.CRITICO))
            .verifyComplete();
    }

    @Test
    @DisplayName("SpO2 en [90-93] → URGENTE (nivel 2)")
    void clasificaUrgentePorSpO2() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 92, 37.0, 3, 14, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.URGENTE))
            .verifyComplete();
    }

    @Test
    @DisplayName("Temperatura ≥ 38.5 → URGENTE (nivel 2)")
    void clasificaUrgentePorTemperatura() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 38.5, 3, 14, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.URGENTE))
            .verifyComplete();
    }

    @Test
    @DisplayName("GCS en [9-13] → URGENTE (nivel 2)")
    void clasificaUrgentePorGCS() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 10, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.URGENTE))
            .verifyComplete();
    }

    @Test
    @DisplayName("Dolor ≥ 7 → URGENTE_2 (nivel 3)")
    void clasificaUrgente2PorDolor() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 7, 14, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.URGENTE_2))
            .verifyComplete();
    }

    @Test
    @DisplayName("Temperatura en [38.0-38.4] → URGENTE_2 (nivel 3)")
    void clasificaUrgente2PorTemperaturaLeve() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 38.2, 3, 14, "dolor");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.URGENTE_2))
            .verifyComplete();
    }

    @Test
    @DisplayName("Queja administrativa → NO_URGENTE_2 (nivel 5)")
    void clasificaNoUrgente2PorQuejaAdministrativa() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 14,
                                  "certificado medico");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.NO_URGENTE_2))
            .verifyComplete();
    }

    @Test
    @DisplayName("Sin condición especial → NO_URGENTE (nivel 4)")
    void clasificaNoUrgenteByDefault() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 14, "dolor leve");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage()).isEqualTo(NivelTriage.NO_URGENTE))
            .verifyComplete();
    }

    @Test
    @DisplayName("Registro publica evento Kafka y llama a guardar")
    void registrarOrchestratesGuardarYEvento() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 14, "dolor leve");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> {
                assertThat(r.getEstado()).isEqualTo("REGISTRADO");
                assertThat(r.isEscalado()).isFalse();
                assertThat(r.getFechaRegistro()).isNotNull();
            })
            .verifyComplete();

        verify(repositoryPort, times(1)).guardar(any());
        verify(eventoPort, times(1)).publicarPacienteRegistrado(any());
    }

    @Test
    @DisplayName("SLA de NO_URGENTE_2 es 120 minutos")
    void slaDeNoUrgente2Es120Minutos() {
        Paciente p = new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 14,
                                  "renovacion de receta");
        stubGuardarYPublicar(p);

        StepVerifier.create(useCase.registrar(p))
            .assertNext(r -> assertThat(r.getNivelTriage().getSlaMinutos()).isEqualTo(120))
            .verifyComplete();
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private Paciente pacienteBase() {
        return new Paciente("Test", 30, 80, 110, 70, 95, 37.0, 3, 14, "dolor leve");
    }

    private void stubGuardarYPublicar(Paciente p) {
        when(repositoryPort.guardar(any())).thenReturn(Mono.just(p));
        when(eventoPort.publicarPacienteRegistrado(any())).thenReturn(Mono.empty());
    }
}
