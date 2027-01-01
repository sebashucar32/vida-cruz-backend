package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.TransicionEstadoInvalidaException;
import com.vidacruz.triage.domain.port.in.ActualizarEstadoPort;
import com.vidacruz.triage.domain.port.in.GenerarReporteOperacionPort;
import com.vidacruz.triage.domain.port.in.ObtenerPacientePort;
import com.vidacruz.triage.domain.port.in.RegistrarPacientePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** El código HTTP real debe coincidir con el "status" del cuerpo. */
class ErroresHttpTest {

    private static final String PACIENTE_VALIDO = """
            {"nombreCompleto":"Ana Ruiz","edad":30,"frecuenciaCardiaca":80,"presionSistolica":120,
             "presionDiastolica":70,"spO2":97,"temperatura":37.0,"dolor":3,"gcs":15,"quejaPrincipal":"tos"}""";

    private final RegistrarPacientePort registrar = mock(RegistrarPacientePort.class);
    private final ActualizarEstadoPort actualizar = mock(ActualizarEstadoPort.class);
    private final ObtenerPacientePort obtener = mock(ObtenerPacientePort.class);
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToController(
                        new PacienteController(registrar, actualizar, obtener),
                        new ReporteOperacionController(mock(GenerarReporteOperacionPort.class)))
                .controllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void pacienteInexistenteDevuelve404() {
        when(obtener.obtener(any())).thenReturn(Mono.error(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente no encontrado")));

        client.get().uri("/triage/pacientes/{id}", UUID.randomUUID()).exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.error").isEqualTo("Paciente no encontrado");
    }

    @Test
    void transicionInvalidaDevuelve409() {
        when(actualizar.actualizarEstado(any(), any())).thenReturn(Mono.error(
                new TransicionEstadoInvalidaException("ALTA", "EN_CONSULTA")));

        client.patch().uri("/triage/pacientes/{id}/estado", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"estado\":\"EN_CONSULTA\"}")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void uuidMalFormadoDevuelve400() {
        client.get().uri("/triage/pacientes/no-es-uuid").exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.error").isEqualTo("Parámetro faltante o con formato inválido: id");
    }

    @Test
    void fechaMalFormadaDevuelve400() {
        client.get().uri("/triage/reportes/operacion?desde=ayer&hasta=2026-12-31T12:00:00Z").exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.error").isEqualTo("Parámetro faltante o con formato inválido: desde");
    }

    @Test
    void jsonMalFormadoDevuelve400() {
        registrarPaciente("{ esto no es json").expectStatus().isBadRequest();
    }

    @ParameterizedTest
    @ValueSource(strings = {"edad", "frecuenciaCardiaca", "presionSistolica", "presionDiastolica",
                            "spO2", "temperatura", "dolor", "gcs"})
    void campoNumericoAusenteDevuelve400YLoIndica(String campo) {
        String sinCampo = PACIENTE_VALIDO.replaceAll("\"" + campo + "\":[0-9.]+,", "");

        registrarPaciente(sinCampo)
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.campos." + campo).exists();
        verifyNoInteractions(registrar);
    }

    private WebTestClient.ResponseSpec registrarPaciente(String json) {
        return client.post().uri("/triage/pacientes")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(json)
                .exchange();
    }
}
