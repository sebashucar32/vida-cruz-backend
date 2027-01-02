package com.vidacruz.asistente.infrastructure.adapters.out.ia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.FuenteProtocolo;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.domain.usecase.ConsultarProtocolosUseCase;
import com.vidacruz.asistente.infrastructure.adapters.out.retrieval.ProtocoloVectorStoreAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Flujo RAG completo con el corpus y el vector store reales; solo se simulan el LLM y los embeddings. */
class RagConsultaTest {

    private final ChatModel chatModel = mock(ChatModel.class);
    private ConsultarProtocolosUseCase useCase;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        // Margen amplio: la primera llamada carga las librerías de IA y en un equipo lento tarda varios segundos
        EjecutorProveedorIa ejecutor = new EjecutorProveedorIa(
                CircuitBreaker.ofDefaults("test"), new SimpleMeterRegistry(), Duration.ofSeconds(60));
        useCase = new ConsultarProtocolosUseCase(
                new ProtocoloVectorStoreAdapter(objectMapper, new EmbeddingModelDePrueba(), ejecutor, 2, 0.2),
                new GeminiRespuestaAdapter(chatModel, ejecutor, objectMapper));
    }

    @Test
    void crisisHipertensivaSeRespondeConProto001() {
        elLlmResponde("""
                ```json
                {"hayProtocolo": true, "respuesta": "Reconfirme la presión tras 5 minutos de reposo.",
                 "secciones": [1]}
                ```""");

        RespuestaConsulta respuesta = useCase
                .consultar("¿Cuáles son las medidas iniciales ante una crisis hipertensiva?").block();

        assertEquals("Reconfirme la presión tras 5 minutos de reposo.", respuesta.respuesta());
        assertEquals(List.of(new FuenteProtocolo("PROTO-001", "Medidas iniciales")), respuesta.fuentes());
        String prompt = promptEnviado();
        assertTrue(prompt.contains("No reducir la presión más de un 25% en la primera hora."));
        assertTrue(prompt.contains("Sección 1. Crisis Hipertensiva, manejo inicial - Medidas iniciales:"));
        assertFalse(prompt.contains("Deshidratación"));
    }

    @Test
    void antibioticoEnSepsisSeRespondeConProto002() {
        elLlmResponde("""
                {"hayProtocolo": true, "respuesta": "En la primera hora, tras lactato y hemocultivos.",
                 "secciones": [1]}""");

        RespuestaConsulta respuesta = useCase
                .consultar("¿Cuándo se administra el primer antibiótico en sepsis?").block();

        assertEquals(List.of(new FuenteProtocolo("PROTO-002", "Acciones iniciales")), respuesta.fuentes());
        assertTrue(promptEnviado().contains("Antibiótico de amplio espectro en la primera hora."));
    }

    @Test
    void descartaLaRespuestaSiCitaUnaSeccionQueNoSeLeEntrego() {
        elLlmResponde("""
                {"hayProtocolo": true, "respuesta": "Reconfirme la presión.", "secciones": [1, 9]}""");

        RespuestaConsulta respuesta = useCase
                .consultar("¿Cuáles son las medidas iniciales ante una crisis hipertensiva?").block();

        assertEquals(ConsultarProtocolosUseCase.SIN_PROTOCOLO, respuesta.respuesta());
        assertEquals(List.of(), respuesta.fuentes());
    }

    @Test
    void diabetesNoTieneProtocoloYNoSeLlamaAlLlm() {
        RespuestaConsulta respuesta = useCase
                .consultar("¿Cuál es el tratamiento de primera línea para la diabetes tipo 2?").block();

        assertEquals(ConsultarProtocolosUseCase.SIN_PROTOCOLO, respuesta.respuesta());
        assertEquals(List.of(), respuesta.fuentes());
        verify(chatModel, never()).call(any(Prompt.class));
    }

    private void elLlmResponde(String texto) {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(texto)))));
    }

    private String promptEnviado() {
        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(prompt.capture());
        return prompt.getValue().getContents();
    }
}
