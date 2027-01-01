package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.model.FuenteProtocolo;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.domain.port.in.ConsultarProtocolosPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class ConsultaControllerTest {

    @Test
    void exposesConsultationResponseWithProtocolSources() {
        ConsultarProtocolosPort useCase = mock(ConsultarProtocolosPort.class);
        when(useCase.consultar("consulta clínica")).thenReturn(Mono.just(
                new RespuestaConsulta(
                        "Contenido del protocolo.",
                        List.of(new FuenteProtocolo("PROTO-001", "Medidas iniciales")))));
        WebTestClient client = WebTestClient.bindToController(new ConsultaController(useCase)).build();

        client.post()
                .uri("/asistente/consulta")
                .bodyValue(new ConsultaRequest("consulta clínica"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.respuesta").isEqualTo("Contenido del protocolo.")
                .jsonPath("$.fuentes[0].protocolo").isEqualTo("PROTO-001")
                .jsonPath("$.fuentes[0].seccion").isEqualTo("Medidas iniciales");
    }
}
