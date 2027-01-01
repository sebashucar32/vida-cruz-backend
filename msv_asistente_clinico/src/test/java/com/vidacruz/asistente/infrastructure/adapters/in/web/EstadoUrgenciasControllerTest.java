package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.model.EstadoUrgencias;
import com.vidacruz.asistente.domain.port.in.ConsultarEstadoUrgenciasPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EstadoUrgenciasControllerTest {

    @Test
    void exponeLosConteosPorNivel() {
        ConsultarEstadoUrgenciasPort useCase = mock(ConsultarEstadoUrgenciasPort.class);
        Map<String, Long> conteos = new LinkedHashMap<>();
        conteos.put("CRITICO", 2L);
        conteos.put("URGENTE", 1L);
        when(useCase.consultar()).thenReturn(Mono.just(new EstadoUrgencias(conteos)));

        WebTestClient client = WebTestClient.bindToController(
                new EstadoUrgenciasController(useCase)).build();

        client.get()
                .uri("/asistente/estado-urgencias")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.CRITICO").isEqualTo(2)
                .jsonPath("$.URGENTE").isEqualTo(1);
    }
}
