package com.vidacruz.asistente.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ApiKeyFilterTest {

    private static final String KEY = "key-solo-para-pruebas";
    private WebTestClient client;

    @BeforeEach
    void setUp() throws Exception {
        client = WebTestClient.bindToController(new ControladorDePrueba())
                .webFilter(new ApiKeyFilter(KEY, new ObjectMapper()))
                .build();
    }

    @Test
    void permiteElAccesoConLaKeyCorrecta() {
        client.get().uri("/privado").header("X-API-Key", KEY).exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/privado", "/actuator/metrics", "/actuator/healthfalso"})
    void devuelve401SinKey(String ruta) {
        client.get().uri(ruta).exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals("WWW-Authenticate", "ApiKey")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").exists();
    }

    @ParameterizedTest
    @ValueSource(strings = {"otra", KEY + "x", ""})
    void devuelve401ConUnaKeyIncorrecta(String key) {
        client.get().uri("/privado").header("X-API-Key", key).exchange()
                .expectStatus().isUnauthorized();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/actuator/health/readiness"})
    void losProbesDeSaludNoNecesitanKey(String ruta) {
        client.get().uri(ruta).exchange().expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "corta"})
    void noArrancaSinUnaKeySegura(String key) {
        assertThrows(IllegalStateException.class, () -> new ApiKeyFilter(key, new ObjectMapper()));
    }

    @RestController
    static class ControladorDePrueba {
        @GetMapping({"/privado", "/actuator/health", "/actuator/health/readiness"})
        String responder() {
            return "ok";
        }
    }
}
