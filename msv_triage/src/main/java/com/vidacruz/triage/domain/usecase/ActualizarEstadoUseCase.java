package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.model.TransicionEstadoInvalidaException;
import com.vidacruz.triage.domain.port.in.ActualizarEstadoPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import com.vidacruz.triage.domain.port.out.TransaccionPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Caso de uso: actualizar el estado clínico de un paciente.
 *
 * Pasos:
 *  1. Busca el paciente; 404 si no existe.
 *  2. Valida que la transición sea permitida; 409 si no lo es.
 *  3. Persiste el nuevo estado solo si nadie lo cambió entretanto; 409 si cambió.
 *  4. Registra la entrada de auditoría (RN-04) en la misma transacción.
 *  5. Tras confirmar la transacción, publica el evento Kafka correspondiente.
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
    private final TransaccionPort transaccionPort;

    public ActualizarEstadoUseCase(PacienteRepositoryPort repositoryPort,
                                   AuditoriaRepositoryPort auditoriaPort,
                                   PacienteEventoPort eventoPort,
                                   TransaccionPort transaccionPort) {
        this.repositoryPort = repositoryPort;
        this.auditoriaPort  = auditoriaPort;
        this.eventoPort     = eventoPort;
        this.transaccionPort = transaccionPort;
    }

    @Override
    public Mono<Paciente> actualizarEstado(UUID pacienteId, String nuevoEstado) {
        return repositoryPort.buscarPorId(pacienteId)
            .flatMap(paciente -> {
                String estadoActual = paciente.getEstado();
                validarTransicion(estadoActual, nuevoEstado);

                AuditEntry entry = new AuditEntry(
                    pacienteId,
                    estadoActual,
                    nuevoEstado,
                    resolverTipoEvento(nuevoEstado)
                );

                Mono<Paciente> cambioConAuditoria = repositoryPort
                    .actualizarEstado(pacienteId, estadoActual, nuevoEstado, Instant.now())
                    .switchIfEmpty(Mono.defer(() -> errorPorCambioConcurrente(pacienteId, nuevoEstado)))
                    .flatMap(actualizado -> auditoriaPort.registrar(entry).thenReturn(actualizado));

                return transaccionPort.ejecutar(cambioConAuditoria)
                    .flatMap(actualizado -> publicarEvento(actualizado, nuevoEstado)
                        .thenReturn(actualizado));
            });
    }

    /** Otra petición cambió el estado entre la lectura y el UPDATE: se responde 409 con el estado real. */
    private Mono<Paciente> errorPorCambioConcurrente(UUID pacienteId, String nuevoEstado) {
        return repositoryPort.buscarPorId(pacienteId)
            .flatMap(actual -> Mono.error(
                new TransicionEstadoInvalidaException(actual.getEstado(), nuevoEstado)));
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
