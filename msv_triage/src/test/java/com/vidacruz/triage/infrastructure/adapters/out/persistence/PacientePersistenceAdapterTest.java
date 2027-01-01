package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import com.vidacruz.triage.domain.model.Paciente;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PacientePersistenceAdapterTest {

    @Mock
    private PacienteR2dbcRepository repository;

    @Test
    void devuelve404CuandoNoExisteElPaciente() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Mono.empty());

        PacientePersistenceAdapter adapter = new PacientePersistenceAdapter(repository);

        StepVerifier.create(adapter.buscarPorId(id))
                .expectError(ResponseStatusException.class)
                .verify();
    }

    @Test
    void actualizaEstadoYRehidrataElPaciente() {
        UUID id = UUID.randomUUID();
        Instant fecha = Instant.now();
        PacienteEntity entity = entity(id);
        entity.setEstado("EN_CONSULTA");

        when(repository.cambiarEstado(id, "REGISTRADO", "EN_CONSULTA", fecha)).thenReturn(Mono.just(1));
        when(repository.findById(id)).thenReturn(Mono.just(entity));

        PacientePersistenceAdapter adapter = new PacientePersistenceAdapter(repository);

        StepVerifier.create(adapter.actualizarEstado(id, "REGISTRADO", "EN_CONSULTA", fecha))
                .assertNext(paciente -> org.assertj.core.api.Assertions
                        .assertThat(paciente.getEstado()).isEqualTo("EN_CONSULTA"))
                .verifyComplete();
    }

    @Test
    void devuelveVacioSiElEstadoYaCambio() {
        UUID id = UUID.randomUUID();
        Instant fecha = Instant.now();
        when(repository.cambiarEstado(id, "REGISTRADO", "ALTA", fecha)).thenReturn(Mono.just(0));

        StepVerifier.create(new PacientePersistenceAdapter(repository)
                        .actualizarEstado(id, "REGISTRADO", "ALTA", fecha))
                .verifyComplete();
    }

    @Test
    void informaSiElPacienteFueEscaladoEnEstaLlamada() {
        UUID id = UUID.randomUUID();
        when(repository.escalarSiCorresponde(id)).thenReturn(Mono.just(1), Mono.just(0));
        PacientePersistenceAdapter adapter = new PacientePersistenceAdapter(repository);

        StepVerifier.create(adapter.marcarComoEscalado(id)).expectNext(true).verifyComplete();
        StepVerifier.create(adapter.marcarComoEscalado(id)).expectNext(false).verifyComplete();
    }

    private PacienteEntity entity(UUID id) {
        PacienteEntity entity = new PacienteEntity();
        entity.setId(id);
        entity.setNombreCompleto("Paciente de prueba");
        entity.setEdad(40);
        entity.setFrecuenciaCardiaca(80);
        entity.setPresionSistolica(120);
        entity.setPresionDiastolica(70);
        entity.setSpO2(97);
        entity.setTemperatura(37.0);
        entity.setDolor(3);
        entity.setGcs(15);
        entity.setQuejaPrincipal("dolor leve");
        entity.setNivelTriage("URGENTE");
        entity.setEstado("REGISTRADO");
        entity.setEscalado(false);
        entity.setFechaRegistro(Instant.now().minusSeconds(20 * 60));
        entity.setFechaUltimoEstado(Instant.now().minusSeconds(20 * 60));
        return entity;
    }
}
