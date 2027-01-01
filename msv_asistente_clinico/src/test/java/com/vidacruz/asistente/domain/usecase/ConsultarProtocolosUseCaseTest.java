package com.vidacruz.asistente.domain.usecase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.infrastructure.adapters.out.retrieval.ProtocoloCorpusAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsultarProtocolosUseCaseTest {

    private ConsultarProtocolosUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ConsultarProtocolosUseCase(
                new ProtocoloCorpusAdapter(new ObjectMapper()));
    }

    @Test
    void returnsInitialMeasuresAndCitationForHypertensiveCrisis() {
        StepVerifier.create(useCase.consultar(
                        "¿Cuáles son las medidas iniciales ante una crisis hipertensiva?"))
                .assertNext(result -> {
                    assertTrue(result.respuesta().contains(
                            "No reducir la presión más de un 25% en la primera hora."));
                    assertEquals(1, result.fuentes().size());
                    assertEquals("PROTO-001", result.fuentes().get(0).protocolo());
                    assertEquals("Medidas iniciales", result.fuentes().get(0).seccion());
                })
                .verifyComplete();
    }

    @Test
    void returnsFirstHourAntibioticGuidanceAndCitationForSepsis() {
        StepVerifier.create(useCase.consultar(
                        "¿Cuándo se administra el primer antibiótico en sepsis?"))
                .assertNext(result -> {
                    assertTrue(result.respuesta().contains(
                            "Antibiótico de amplio espectro en la primera hora."));
                    assertTrue(result.fuentes().stream().anyMatch(fuente ->
                            fuente.protocolo().equals("PROTO-002")
                                    && fuente.seccion().equals("Acciones iniciales")));
                })
                .verifyComplete();
    }

    @Test
    void returnsOnlyUnavailableNoticeWhenCorpusHasNoRelevantProtocol() {
        StepVerifier.create(useCase.consultar(
                        "¿Cuál es el tratamiento de primera línea para la diabetes tipo 2?"))
                .assertNext(result -> {
                    assertEquals(ConsultarProtocolosUseCase.SIN_PROTOCOLO, result.respuesta());
                    assertTrue(result.fuentes().isEmpty());
                })
                .verifyComplete();
    }
}
