package com.vidacruz.asistente.infrastructure.correlacion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;

import java.time.Duration;

class CorrelacionFilterTest {

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        new CorrelacionConfig();
        Hooks.enableAutomaticContextPropagation();   // equivale a spring.reactor.context-propagation=auto
        client = WebTestClient.bindToController(new ControladorDePrueba())
                .webFilter(new CorrelacionFilter())
                .build();
    }

    @AfterEach
    void tearDown() {
        Hooks.disableAutomaticContextPropagation();
    }

    @Test
    void conservaElIdRecibidoYLoLlevaAlMdcAunqueCambieElHilo() {
        client.get().uri("/mdc").header("X-Correlation-Id", "abc-123").exchange()
                .expectHeader().valueEquals("X-Correlation-Id", "abc-123")
                .expectBody(String.class).isEqualTo("abc-123");
    }

    @Test
    void generaUnIdSiNoLlegaNinguno() {
        client.get().uri("/mdc").exchange()
                .expectHeader().valueMatches("X-Correlation-Id", "[0-9a-f-]{36}");
    }

    @Test
    void reemplazaUnIdQuePodriaFalsearLosLogs() {
        client.get().uri("/mdc").header("X-Correlation-Id", "id con espacios y \"comillas\"").exchange()
                .expectHeader().valueMatches("X-Correlation-Id", "[0-9a-f-]{36}");
    }

    @RestController
    static class ControladorDePrueba {
        @GetMapping("/mdc")
        Mono<String> mdc() {
            return Mono.delay(Duration.ofMillis(5))   // salta a otro hilo
                    .map(tick -> String.valueOf(MDC.get(Correlacion.CLAVE)));
        }
    }
}
