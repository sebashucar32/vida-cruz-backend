package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.ActualizarEstadoPort;
import com.vidacruz.triage.domain.port.in.ObtenerPacientePort;
import com.vidacruz.triage.domain.port.in.RegistrarPacientePort;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PacienteControllerTest {

    @Test
    void registraUnPaciente() {
        RegistrarPacientePort registrar = mock(RegistrarPacientePort.class);
        ActualizarEstadoPort actualizar = mock(ActualizarEstadoPort.class);
        ObtenerPacientePort obtener = mock(ObtenerPacientePort.class);

        Paciente paciente = pacienteNuevo();
        when(registrar.registrar(any(Paciente.class))).thenReturn(Mono.just(paciente));

        WebTestClient client = WebTestClient.bindToController(
                new PacienteController(registrar, actualizar, obtener)).build();

        client.post()
                .uri("/triage/pacientes")
                .bodyValue(validRequest())
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isEqualTo(paciente.getId().toString())
                .jsonPath("$.nivelTriage").isEqualTo("URGENTE")
                .jsonPath("$.estado").isEqualTo("REGISTRADO");
    }

    @Test
    void rechazaPresionDiastolicaMayorQueLaSistolica() {
        RegistrarPacientePort registrar = mock(RegistrarPacientePort.class);
        ActualizarEstadoPort actualizar = mock(ActualizarEstadoPort.class);
        ObtenerPacientePort obtener = mock(ObtenerPacientePort.class);

        WebTestClient client = WebTestClient.bindToController(
                new PacienteController(registrar, actualizar, obtener),
                new GlobalExceptionHandler()).build();

        RegistrarPacienteRequest invalida = new RegistrarPacienteRequest(
                "Paciente de prueba",
                40,
                80,
                100,
                110,
                97,
                37.0,
                3,
                15,
                "dolor leve"
        );

        client.post()
                .uri("/triage/pacientes")
                .bodyValue(invalida)
                .exchange()
                .expectStatus().isBadRequest();
    }

    private Paciente pacienteNuevo() {
        Paciente paciente = new Paciente(
                "Paciente de prueba",
                40,
                80,
                120,
                70,
                97,
                37.0,
                3,
                15,
                "dolor leve"
        );
        paciente.setNivelTriage(NivelTriage.URGENTE);
        return paciente;
    }

    private RegistrarPacienteRequest validRequest() {
        return new RegistrarPacienteRequest(
                "Paciente de prueba",
                40,
                80,
                120,
                70,
                97,
                37.0,
                3,
                15,
                "dolor leve"
        );
    }
}
