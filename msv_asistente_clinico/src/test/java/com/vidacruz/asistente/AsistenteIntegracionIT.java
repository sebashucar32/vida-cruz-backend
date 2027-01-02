package com.vidacruz.asistente;

import com.vidacruz.asistente.infrastructure.adapters.out.ia.EmbeddingModelDePrueba;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.ConfluentKafkaContainer;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

/**
 * Servicio completo contra Kafka, Redis y PostgreSQL reales. Solo se simula el proveedor de IA.
 * Necesita Docker; se ejecuta con "mvn verify".
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "API_KEY=" + AsistenteIntegracionIT.API_KEY,
        "spring.ai.model.chat=none",            // sin Gemini: se usan los modelos de prueba de abajo
        "spring.ai.model.embedding.text=none",
        "app.rag.similitud-minima=0.2",         // escala propia de los embeddings de prueba
        "app.rag.max-resultados=2",
        "app.llm.timeout=60s"                   // margen para la primera carga de las librerías de IA
})
class AsistenteIntegracionIT {

    static final String API_KEY = "key-para-tests-de-integracion";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final ConfluentKafkaContainer KAFKA = new ConfluentKafkaContainer("confluentinc/cp-kafka:7.6.1");

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @TestConfiguration
    static class ModelosDePrueba {
        @Bean
        ChatModel chatModel() {
            return mock(ChatModel.class);
        }

        @Bean
        EmbeddingModel embeddingModel() {
            return new EmbeddingModelDePrueba();
        }
    }

    @LocalServerPort
    private int puerto;

    @Autowired
    private ChatModel chatModel;

    private WebTestClient api;

    @DynamicPropertySource
    static void conexiones(DynamicPropertyRegistry registry) {
        registry.add("spring.r2dbc.url", () -> "r2dbc:postgresql://" + POSTGRES.getHost() + ":"
                + POSTGRES.getFirstMappedPort() + "/" + POSTGRES.getDatabaseName());
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("DB_USERNAME", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", REDIS::getFirstMappedPort);
    }

    @BeforeEach
    void setUp() {
        reset(chatModel);
        api = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + puerto)
                .defaultHeader("X-API-Key", API_KEY)
                .responseTimeout(Duration.ofSeconds(90))
                .build();
    }

    @Test
    @DisplayName("RF-04 B: la vista se reconstruye desde Kafka y tolera duplicados y mensajes inválidos")
    void estadoDeUrgenciasDesdeKafka() {
        publicar("p-1", evento("paciente_registrado", "p-1", "CRITICO", "REGISTRADO"));
        publicar("p-1", evento("paciente_registrado", "p-1", "CRITICO", "REGISTRADO"));   // repetido
        publicar("p-x", "esto no es json");
        publicar("p-2", evento("paciente_registrado", "p-2", "URGENTE", "REGISTRADO"));
        publicar("p-2", evento("paciente_en_consulta", "p-2", "URGENTE", "EN_CONSULTA"));   // sigue activo
        publicar("p-3", evento("paciente_registrado", "p-3", "CRITICO", "REGISTRADO"));

        esperarEstado(Map.of("CRITICO", 2, "URGENTE", 1, "URGENTE_2", 0, "NO_URGENTE", 0, "NO_URGENTE_2", 0));

        publicar("p-1", evento("paciente_alta", "p-1", "CRITICO", "ALTA"));

        esperarEstado(Map.of("CRITICO", 1, "URGENTE", 1, "URGENTE_2", 0, "NO_URGENTE", 0, "NO_URGENTE_2", 0));
    }

    @Test
    @DisplayName("RF-04 A: responde con el protocolo y su cita")
    void consultaConCita() {
        doReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("""
                {"hayProtocolo": true, "respuesta": "En la primera hora.", "secciones": [1]}""")))))
                .when(chatModel).call(any(Prompt.class));

        consultar("¿Cuándo se administra el primer antibiótico en sepsis?")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.respuesta").isEqualTo("En la primera hora.")
                .jsonPath("$.fuentes[0].protocolo").isEqualTo("PROTO-002")
                .jsonPath("$.fuentes[0].seccion").isEqualTo("Acciones iniciales");
    }

    @Test
    @DisplayName("RN-05: sin protocolo relevante responde solo el aviso y no llama al LLM")
    void consultaSinProtocolo() {
        consultar("¿Cuál es el tratamiento de primera línea para la diabetes tipo 2?")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.respuesta").isEqualTo("No existe un protocolo disponible para la pregunta.")
                .jsonPath("$.fuentes").isEmpty();

        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    @DisplayName("Modo degradado: si cae el LLM responde 503 y el estado de urgencias sigue disponible")
    void modoDegradado() {
        doThrow(new IllegalStateException("429 cuota agotada")).when(chatModel).call(any(Prompt.class));

        consultar("¿Cuándo se administra el primer antibiótico en sepsis?")
                .expectStatus().isEqualTo(503)
                .expectHeader().exists("Retry-After");
        api.get().uri("/asistente/estado-urgencias").exchange().expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec consultar(String pregunta) {
        return api.post().uri("/asistente/consulta")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("pregunta", pregunta))
                .exchange();
    }

    private void esperarEstado(Map<String, Integer> esperado) {
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500)).untilAsserted(() ->
                assertThat(api.get().uri("/asistente/estado-urgencias").exchange()
                        .expectStatus().isOk()
                        .expectBody(Map.class).returnResult().getResponseBody())
                        .isEqualTo(esperado));
    }

    private String evento(String tipo, String id, String nivel, String estado) {
        return """
                {"evento": "%s", "id": "%s", "nivelTriage": "%s", "estado": "%s"}""".formatted(tipo, id, nivel, estado);
    }

    private void publicar(String clave, String valor) {
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(
                Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()),
                new StringSerializer(), new StringSerializer())) {
            producer.send(new ProducerRecord<>("triaje.eventos", clave, valor)).get();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo publicar el evento de prueba", exception);
        }
    }
}
