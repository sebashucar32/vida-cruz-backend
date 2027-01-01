package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.MonitoreoSlaPort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.MetricasTriagePort;
import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.model.AlertaEscalamiento;
import com.vidacruz.triage.domain.port.out.AlertaEscalamientoPort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import com.vidacruz.triage.domain.port.out.TransaccionPort;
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
 *  2. Marcar como escalado con un UPDATE condicional (sigue REGISTRADO y sin escalar).
 *  3. Registrar auditoría "paciente_escalado" en la misma transacción.
 *  4. Publicar evento "paciente_escalado" y la alerta médica en Kafka.
 *
 * El UPDATE condicional es la garantía real de RN-03: si otra ronda u otra réplica
 * ya lo escaló, o el paciente entró a consulta, no se afecta ninguna fila y los
 * pasos 3 y 4 no se ejecutan.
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
    private final TransaccionPort transaccionPort;
    private final MetricasTriagePort metricas;

    // SLA configurables en segundos (permiten pruebas sin esperar minutos reales)
    private final Map<NivelTriage, Long> slaSegundos;

    public EscalarPacienteUseCase(
            PacienteRepositoryPort repositoryPort,
            AuditoriaRepositoryPort auditoriaPort,
            PacienteEventoPort eventoPort,
            AlertaEscalamientoPort alertaEscalamientoPort,
            TransaccionPort transaccionPort,
            MetricasTriagePort metricas,
            @Value("${app.sla.critico-segundos:300}")    long slaCritico,
            @Value("${app.sla.urgente-segundos:600}")    long slaUrgente,
            @Value("${app.sla.urgente2-segundos:1800}")  long slaUrgente2,
            @Value("${app.sla.no-urgente-segundos:3600}")      long slaNoUrgente,
            @Value("${app.sla.no-urgente2-segundos:7200}")     long slaNoUrgente2) {

        this.repositoryPort = repositoryPort;
        this.auditoriaPort  = auditoriaPort;
        this.eventoPort     = eventoPort;
        this.alertaEscalamientoPort = alertaEscalamientoPort;
        this.transaccionPort = transaccionPort;
        this.metricas = metricas;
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
     * La consulta usa el SLA más corto como límite, para que entren los candidatos
     * de todos los niveles, y luego se filtra cada paciente por el SLA de su nivel.
     * Si falla el escalamiento de un paciente, la ronda continúa con los demás.
     */
    @Override
    public Mono<Void> evaluarSlaVencidos() {
        long slaMasCorto = slaSegundos.values().stream().mapToLong(Long::longValue).min().orElseThrow();
        Instant limite = Instant.now().minusSeconds(slaMasCorto);

        return repositoryPort.buscarRegistradosSinEscalarAntesde(limite)
            .filter(this::slaVencido)
            .flatMap(paciente -> escalarPaciente(paciente).onErrorResume(error -> Mono.empty()))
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
     *  1. Guarda el flag y la auditoría en una transacción.
     *  2. Solo si el flag cambió realmente, publica el evento y la alerta (RN-03).
     */
    private Mono<Void> escalarPaciente(Paciente paciente) {
        // Protección defensiva RN-03: segunda capa en dominio
        if (paciente.isEscalado()) {
            log.debug("Paciente {} ya estaba escalado, se omite (RN-03)", paciente.getId());
            return Mono.empty();
        }

        AuditEntry auditEntry = new AuditEntry(
            paciente.getId(),
            "REGISTRADO",
            "REGISTRADO",           // el estado no cambia, solo el flag escalado
            "paciente_escalado"
        );

        Mono<Boolean> marcarConAuditoria = repositoryPort.marcarComoEscalado(paciente.getId())
            .filter(Boolean::booleanValue)
            .flatMap(marcado -> auditoriaPort.registrar(auditEntry).thenReturn(marcado));

        return transaccionPort.ejecutar(marcarConAuditoria)
            .flatMap(marcado -> {
                paciente.marcarEscalado();
                metricas.pacienteEscalado(paciente.getNivelTriage());
                log.info("Paciente {} escalado [nivel={}]", paciente.getId(), paciente.getNivelTriage());
                return notificarEscalamiento(paciente);
            })
            .doOnError(err -> log.error("Error escalando paciente {}: {}", paciente.getId(), err.getMessage()));
    }

    /** Publica el evento de dominio y la alerta; un fallo del primero no impide la segunda. */
    private Mono<Void> notificarEscalamiento(Paciente paciente) {
        return eventoPort.publicarPacienteEscalado(paciente)
                .onErrorResume(error -> {
                    log.error("No se pudo publicar el evento principal de escalamiento del paciente {}: {}",
                            paciente.getId(), error.getMessage());
                    return Mono.empty();
                })
            .then(alertaEscalamientoPort.publicar(new AlertaEscalamiento(
                paciente.getId(),
                paciente.getNivelTriage().name(),
                paciente.getNivelTriage().getSlaMinutos(),
                paciente.getEstado(),
                paciente.getFechaRegistro(),
                Instant.now()
            )));
    }
}
