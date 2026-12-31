package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.ObtenerPacientePort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Caso de uso: obtener los datos completos de un paciente por ID.
 * Delega directamente en el repositorio; sin lógica adicional.
 */
@Service
public class ObtenerPacienteUseCase implements ObtenerPacientePort {
    private final PacienteRepositoryPort repositoryPort;

    public ObtenerPacienteUseCase(PacienteRepositoryPort repositoryPort) {
        this.repositoryPort = repositoryPort;
    }

    @Override
    public Mono<Paciente> obtener(UUID pacienteId) {
        return repositoryPort.buscarPorId(pacienteId);
    }
}
