package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.model.TransicionEstadoInvalidaException;
import com.vidacruz.triage.domain.port.in.ActualizarEstadoPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Caso de uso: actualizar el estado clínico de un paciente.
 *
 * Pasos:
 *  1. Busca el paciente; 404 si no existe.
 *  2. Valida que la transición sea permitida; 409 si no lo es.
 *  3. Persiste el nuevo estado.
 *  4. Registra la entrada de auditoría (RN-04).
 *  5. Publica el evento Kafka correspondiente.
 */
@Service
public class ActualizarEstadoUseCase implements ActualizarEstadoPort {
    // Transiciones permitidas: estado actual → estados a los que puede pasar
    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
        "REGISTRADO",  Set.of("EN_CONSULTA", "ALTA"),
        "EN_CONSULTA", Set.of("ALTA")
    );

    private final PacienteRepositoryPort repositoryPort;
    private final AuditoriaRepositoryPort auditoriaPort;
    private final PacienteEventoPort eventoPort;

    public ActualizarEstadoUseCase(PacienteRepositoryPort repositoryPort,
                                   AuditoriaRepositoryPort auditoriaPort,
                                   PacienteEventoPort eventoPort) {
        this.repositoryPort = repositoryPort;
        this.auditoriaPort  = auditoriaPort;
        this.eventoPort     = eventoPort;
    }

    @Override
    public Mono<Paciente> actualizarEstado(UUID pacienteId, String nuevoEstado) {
        return repositoryPort.buscarPorId(pacienteId)
            .flatMap(paciente -> {
                String estadoActual = paciente.getEstado();
                validarTransicion(estadoActual, nuevoEstado);

                // setEstado actualiza fechaUltimoEstado a Instant.now() internamente
                paciente.setEstado(nuevoEstado);
                java.time.Instant nuevaFecha = paciente.getFechaUltimoEstado();

                return repositoryPort.actualizarEstado(pacienteId, nuevoEstado, nuevaFecha)
                    .flatMap(actualizado -> {
                        AuditEntry entry = new AuditEntry(
                            pacienteId,
                            estadoActual,
                            nuevoEstado,
                            resolverTipoEvento(nuevoEstado)
                        );
                        return auditoriaPort.registrar(entry)
                            .then(publicarEvento(actualizado, nuevoEstado))
                            .thenReturn(actualizado);
                    });
            });
    }

    private void validarTransicion(String estadoActual, String nuevoEstado) {
        Set<String> permitidos = TRANSICIONES.getOrDefault(estadoActual, Set.of());
        if (!permitidos.contains(nuevoEstado)) {
            throw new TransicionEstadoInvalidaException(estadoActual, nuevoEstado);
        }
    }

    private Mono<Void> publicarEvento(Paciente paciente, String nuevoEstado) {
        return switch (nuevoEstado) {
            case "EN_CONSULTA" -> eventoPort.publicarPacienteEnConsulta(paciente);
            case "ALTA"        -> eventoPort.publicarPacienteAlta(paciente);
            default            -> Mono.empty();
        };
    }

    private String resolverTipoEvento(String nuevoEstado) {
        return switch (nuevoEstado) {
            case "EN_CONSULTA" -> "paciente_en_consulta";
            case "ALTA"        -> "paciente_alta";
            default            -> "cambio_estado";
        };
    }
}
