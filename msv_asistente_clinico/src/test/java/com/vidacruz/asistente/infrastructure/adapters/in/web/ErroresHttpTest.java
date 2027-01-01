package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.model.AsistenteNoDisponibleException;
import com.vidacruz.asistente.domain.port.in.ConsultarProtocolosPort;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

class ErroresHttpTest {

    private final ConsultarProtocolosPort proveedorCaido =
            pregunta -> Mono.error(new AsistenteNoDisponibleException(new IllegalStateException("timeout")));
    private final WebTestClient client = WebTestClient.bindToController(new ConsultaController(proveedorCaido))
            .controllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void devuelve503ConMensajeClaroSiElLlmNoEstaDisponible() {
        consultar("{\"pregunta\": \"¿Qué hago en sepsis?\"}")
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().exists("Retry-After")
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").value(org.hamcrest.Matchers.containsString("no está disponible"));
    }

    @Test
    void devuelve400SiLaPreguntaEstaVacia() {
        consultar("{\"pregunta\": \" \"}")
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.error").isEqualTo("La pregunta es obligatoria");
    }

    @Test
    void devuelve400SiElJsonEsInvalido() {
        consultar("{ no es json").expectStatus().isBadRequest();
    }

    private WebTestClient.ResponseSpec consultar(String json) {
        return client.post().uri("/asistente/consulta")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(json)
                .exchange();
    }
}
