package com.vidacruz.triage.domain.usecase;

import com.vidacruz.triage.domain.model.AuditEntry;
import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.RegistrarPacientePort;
import com.vidacruz.triage.domain.port.out.AuditoriaRepositoryPort;
import com.vidacruz.triage.domain.port.out.MetricasTriagePort;
import com.vidacruz.triage.domain.port.out.PacienteEventoPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import com.vidacruz.triage.domain.port.out.TransaccionPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * Caso de uso: registrar paciente.
 *
 * Pasos:
 *  1. Clasifica al paciente según RN-01.
 *  2. Persiste el registro y su auditoría en una misma transacción (RN-04).
 *  3. Publica el evento Kafka "paciente_registrado".
 *
 * Toda la lógica de negocio vive aquí; no depende de HTTP ni Kafka directamente.
 */
@Service
public class PacienteUseCase implements RegistrarPacientePort {
    // Quejas administrativas que llevan de NO_URGENTE a NO_URGENTE_2 (RN-01 nivel 5).
    // Van sin tildes y en minúsculas: se comparan contra la queja normalizada.
    private static final Set<String> QUEJAS_ADMINISTRATIVAS = Set.of(
        "documentos",
        "recoleccion de resultados",
        "renovacion de recetario",
        "vacunacion",
        "seguimiento"
    );

    private final PacienteRepositoryPort repositoryPort;
    private final AuditoriaRepositoryPort auditoriaPort;
    private final PacienteEventoPort eventoPort;
    private final TransaccionPort transaccionPort;
    private final MetricasTriagePort metricas;

    public PacienteUseCase(PacienteRepositoryPort repositoryPort,
                           AuditoriaRepositoryPort auditoriaPort,
                           PacienteEventoPort eventoPort,
                           TransaccionPort transaccionPort,
                           MetricasTriagePort metricas) {
        this.repositoryPort = repositoryPort;
        this.auditoriaPort = auditoriaPort;
        this.eventoPort = eventoPort;
        this.transaccionPort = transaccionPort;
        this.metricas = metricas;
    }

    @Override
    public Mono<Paciente> registrar(Paciente paciente) {
        NivelTriage nivel = clasificar(paciente);
        paciente.setNivelTriage(nivel);

        // Es un alta en el sistema: no existe estado anterior
        AuditEntry auditEntry = new AuditEntry(
            paciente.getId(), null, paciente.getEstado(), "paciente_registrado");

        Mono<Paciente> guardarConAuditoria = repositoryPort.guardar(paciente)
            .flatMap(guardado -> auditoriaPort.registrar(auditEntry).thenReturn(guardado));

        return transaccionPort.ejecutar(guardarConAuditoria)
            .doOnNext(guardado -> metricas.pacienteClasificado(guardado.getNivelTriage()))
            .flatMap(guardado -> eventoPort.publicarPacienteRegistrado(guardado)
                .thenReturn(guardado));
    }

    // ----------------------------------------------------------------
    // RN-01: Clasificación por nivel de triaje
    // Se evalúa del nivel más grave al menos grave; el primero que
    // se cumpla determina la clasificación.
    // ----------------------------------------------------------------

    private NivelTriage clasificar(Paciente p) {
        if (esCritico(p))    return NivelTriage.CRITICO;
        if (esUrgente(p))    return NivelTriage.URGENTE;
        if (esUrgente2(p))   return NivelTriage.URGENTE_2;
        if (esNoUrgente2(p)) return NivelTriage.NO_URGENTE_2;
        return NivelTriage.NO_URGENTE;
    }

    /** Nivel 1: FC < 40 o FC > 120, o SpO2 < 90, o P. sistólica < 90, o GCS ≤ 8 */
    private boolean esCritico(Paciente p) {
        return p.getFrecuenciaCardiaca() < 40
            || p.getFrecuenciaCardiaca() > 120
            || p.getSpO2() < 90
            || p.getPresionSistolica() < 90
            || p.getGcs() <= 8;
    }

    /** Nivel 2: 90 ≤ SpO2 ≤ 93, o 90 ≤ P. sistólica ≤ 100, o Temperatura ≥ 38.5, o 9 ≤ GCS ≤ 13 */
    private boolean esUrgente(Paciente p) {
        return (p.getSpO2() >= 90 && p.getSpO2() <= 93)
            || (p.getPresionSistolica() >= 90 && p.getPresionSistolica() <= 100)
            || p.getTemperatura() >= 38.5
            || (p.getGcs() >= 9 && p.getGcs() <= 13);
    }

    /** Nivel 3: 90 ≤ FC ≤ 120, o 38.0 ≤ Temperatura < 38.5, o Dolor ≥ 7 */
    private boolean esUrgente2(Paciente p) {
        return (p.getFrecuenciaCardiaca() >= 90 && p.getFrecuenciaCardiaca() <= 120)
            || (p.getTemperatura() >= 38.0 && p.getTemperatura() < 38.5)
            || p.getDolor() >= 7;
    }

    /**
     * Nivel 5 (se evalúa antes de nivel 4):
     * El paciente no cumple niveles 1-3 Y su queja pertenece a la lista administrativa.
     */
    private boolean esNoUrgente2(Paciente p) {
        if (p.getQuejaPrincipal() == null) return false;
        return QUEJAS_ADMINISTRATIVAS.contains(normalizar(p.getQuejaPrincipal()));
    }

    /** Quita tildes, mayúsculas y espacios sobrantes: "Renovación de recetario" → "renovacion de recetario". */
    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .toLowerCase(Locale.ROOT)
            .trim()
            .replaceAll("\\s+", " ");
    }
}
