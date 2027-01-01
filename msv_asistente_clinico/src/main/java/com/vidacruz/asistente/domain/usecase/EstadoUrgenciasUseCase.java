package com.vidacruz.asistente.domain.usecase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidacruz.asistente.domain.model.EstadoUrgencias;
import com.vidacruz.asistente.domain.port.in.ConsultarEstadoUrgenciasPort;
import com.vidacruz.asistente.domain.port.in.ProcesarEventoTriagePort;
import com.vidacruz.asistente.domain.port.out.EstadoUrgenciasRepositoryPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class EstadoUrgenciasUseCase implements ConsultarEstadoUrgenciasPort, ProcesarEventoTriagePort {

    private final EstadoUrgenciasRepositoryPort repository;
    private final ObjectMapper objectMapper;

    public EstadoUrgenciasUseCase(EstadoUrgenciasRepositoryPort repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<EstadoUrgencias> consultar() {
        return repository.obtener();
    }

    @Override
    public Mono<Void> procesar(String payload) {
        return Mono.fromCallable(() -> objectMapper.readTree(payload))
                .flatMap(this::procesarEvento);
    }

    private Mono<Void> procesarEvento(JsonNode evento) {
        JsonNode idNode = evento.get("id");
        JsonNode estadoNode = evento.get("estado");
        JsonNode nivelNode = evento.get("nivelTriage");

        if (idNode == null || estadoNode == null) {
            return Mono.error(new IllegalArgumentException("El evento de triage debe incluir id y estado"));
        }

        String id = idNode.asText();
        String estado = estadoNode.asText();
        String nivel = nivelNode == null ? null : nivelNode.asText();

        if (id.isBlank()) {
            return Mono.error(new IllegalArgumentException("El id del paciente no puede estar vacío"));
        }

        return repository.actualizarPaciente(id, nivel, estado);
    }
}
