package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.MonitoreoSlaPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.model.AlertaEscalamiento;
import com.vidacruz.triage.domain.port.out.AlertaEscalamientoPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Caso de uso: escalamiento automático de pacientes que superaron su SLA (RN-02).
 *
 * Pasos por cada paciente candidato:
 *  1. Verificar idempotencia: si ya está escalado, ignorar (RN-03).
 *  2. Marcar como escalado en base de datos.
 *  3. Registrar auditoría con tipo_evento "paciente_escalado".
 *  4. Publicar evento "paciente_escalado" en Kafka.
 *
 * La consulta de candidatos ya filtra por estado=REGISTRADO y escalado=false,
 * pero la verificación en dominio añade una segunda capa de protección (RN-03).
 *
 * Los SLA son configurables por propiedad para permitir pruebas rápidas
 * sin esperar los minutos reales (ver application.yml, app.sla.*).
 */
@Service
public class EscalarPacienteUseCase implements MonitoreoSlaPort {

    private static final Logger log = LoggerFactory.getLogger(EscalarPacienteUseCase.class);

    private final PacienteRepositoryPort repositoryPort;
    private final AuditoriaRepositoryPort auditoriaPort;
    private final PacienteEventoPort eventoPort;
    private final AlertaEscalamientoPort alertaEscalamientoPort;

    // SLA configurables en segundos (permiten pruebas sin esperar minutos reales)
    private final Map<NivelTriage, Long> slaSegundos;

    public EscalarPacienteUseCase(
            PacienteRepositoryPort repositoryPort,
            AuditoriaRepositoryPort auditoriaPort,
            PacienteEventoPort eventoPort,
            AlertaEscalamientoPort alertaEscalamientoPort,
            @Value("${app.sla.critico-segundos:300}")    long slaCritico,
            @Value("${app.sla.urgente-segundos:600}")    long slaUrgente,
            @Value("${app.sla.urgente2-segundos:1800}")  long slaUrgente2,
            @Value("${app.sla.no-urgente-segundos:3600}")      long slaNoUrgente,
            @Value("${app.sla.no-urgente2-segundos:7200}")     long slaNoUrgente2) {

        this.repositoryPort = repositoryPort;
        this.auditoriaPort  = auditoriaPort;
        this.eventoPort     = eventoPort;
        this.alertaEscalamientoPort = alertaEscalamientoPort;
        this.slaSegundos = Map.of(
            NivelTriage.CRITICO,      slaCritico,
            NivelTriage.URGENTE,      slaUrgente,
            NivelTriage.URGENTE_2,    slaUrgente2,
            NivelTriage.NO_URGENTE,   slaNoUrgente,
            NivelTriage.NO_URGENTE_2, slaNoUrgente2
        );
    }

    /**
     * Evalúa todos los pacientes en estado REGISTRADO cuyo SLA venció.
     *
     * Para cada nivel de triage busca los pacientes registrados hace más
     * de {@code slaSegundos[nivel]} segundos y aún sin escalar.
     * Usa el tiempo más permisivo (NO_URGENTE_2) como límite de búsqueda inicial
     * para traer todos los candidatos en una sola consulta y luego filtra por nivel.
     */
    @Override
    public Mono<Void> evaluarSlaVencidos() {
        // Límite más antiguo posible: el SLA máximo (NO_URGENTE_2)
        long maxSlaSegundos = slaSegundos.values().stream().mapToLong(Long::longValue).max().orElse(7200);
        Instant limiteMaximo = Instant.now().minusSeconds(maxSlaSegundos);

        return repositoryPort.buscarRegistradosSinEscalarAntesde(limiteMaximo)
            .filter(this::slaVencido)
            .flatMap(this::escalarPaciente)
            .then();
    }

    // ----------------------------------------------------------------
    // Lógica interna
    // ----------------------------------------------------------------

    /**
     * Verifica si el SLA del paciente ha vencido según su nivel de triage
     * y la fecha de registro.
     */
    private boolean slaVencido(Paciente paciente) {
        long segundosSlaConfig = slaSegundos.getOrDefault(
            paciente.getNivelTriage(),
            (long) paciente.getNivelTriage().getSlaMinutos() * 60
        );
        Instant limiteParaNivel = Instant.now().minusSeconds(segundosSlaConfig);
        return paciente.getFechaRegistro().isBefore(limiteParaNivel);
    }

    /**
     * Ejecuta el escalamiento de un paciente:
     *  1. Guarda el flag en BD.
     *  2. Registra auditoría.
     *  3. Publica evento Kafka.
     *
     * RN-03: la query ya filtra escalado=false, pero si por alguna condición
     * de carrera llegara un paciente con escalado=true, el flatMap simplemente
     * no haría nada dañino porque el UPDATE de BD es idempotente.
     */
    private Mono<Void> escalarPaciente(Paciente paciente) {
        // Protección defensiva RN-03: segunda capa en dominio
        if (paciente.isEscalado()) {
            log.debug("Paciente {} ya estaba escalado, se omite (RN-03)", paciente.getId());
            return Mono.empty();
        }

        log.info("Escalando paciente {} [nivel={}, slaVencido]",
                 paciente.getId(), paciente.getNivelTriage());

        paciente.marcarEscalado();

        AuditEntry auditEntry = new AuditEntry(
            paciente.getId(),
            "REGISTRADO",
            "REGISTRADO",           // el estado no cambia, solo el flag escalado
            "paciente_escalado"
        );

        return repositoryPort.marcarComoEscalado(paciente.getId())
            .then(auditoriaPort.registrar(auditEntry))
            .then(eventoPort.publicarPacienteEscalado(paciente)
                .onErrorResume(error -> {
                    log.error("No se pudo publicar el evento principal de escalamiento del paciente {}: {}",
                            paciente.getId(), error.getMessage());
                    return Mono.empty();
                }))
            .then(alertaEscalamientoPort.publicar(new AlertaEscalamiento(
                paciente.getId(),
                paciente.getNivelTriage().name(),
                paciente.getNivelTriage().getSlaMinutos(),
                paciente.getEstado(),
                paciente.getFechaRegistro(),
                Instant.now()
            )))
            .doOnSuccess(v -> log.info("Paciente {} escalado correctamente", paciente.getId()))
            .doOnError(err -> log.error("Error escalando paciente {}: {}", paciente.getId(), err.getMessage()));
    }
}
