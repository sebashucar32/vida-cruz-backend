package com.vidacruz.asistente.domain.port.out;

import com.vidacruz.asistente.domain.model.EstadoUrgencias;
import reactor.core.publisher.Mono;

public interface EstadoUrgenciasRepositoryPort {
    Mono<Void> actualizarPaciente(String pacienteId, String nivelTriage, String estado);

    Mono<EstadoUrgencias> obtener();
}
