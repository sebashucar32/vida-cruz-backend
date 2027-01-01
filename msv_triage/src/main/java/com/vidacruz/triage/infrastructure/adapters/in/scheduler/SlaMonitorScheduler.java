package com.vidacruz.triage.infrastructure.adapters.in.scheduler;

import com.vidacruz.triage.domain.port.in.MonitoreoSlaPort;
import com.vidacruz.triage.infrastructure.correlacion.Correlacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Adaptador de entrada: scheduler periódico de monitoreo SLA.
 *
 * Invoca {@link MonitoreoSlaPort#evaluarSlaVencidos()} con la frecuencia
 * configurada en {@code app.sla.intervalo-ms} (por defecto cada 60 segundos).
 *
 * Al ser un adaptador de entrada, solo conoce el puerto; toda la lógica
 * de negocio vive en {@code EscalarPacienteUseCase}.
 *
 * El intervalo es configurable para facilitar pruebas sin esperar minutos reales:
 * <pre>
 *   app.sla.intervalo-ms=5000   # evalúa cada 5 segundos en entorno de prueba
 * </pre>
 */
@Component
public class SlaMonitorScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaMonitorScheduler.class);

    private final MonitoreoSlaPort monitoreoSlaPort;

    public SlaMonitorScheduler(MonitoreoSlaPort monitoreoSlaPort) {
        this.monitoreoSlaPort = monitoreoSlaPort;
    }

    /**
     * Ejecuta una ronda de monitoreo SLA.
     *
     * fixedDelayString: espera el intervalo completo DESPUÉS de que termine
     * la ronda anterior, evitando solapamientos si una evaluación tarda.
     *
     * initialDelayString: espera antes del primer disparo para dar tiempo a
     * que la aplicación arranque completamente (conexiones BD, Kafka, etc.).
     */
    @Scheduled(
        fixedDelayString  = "${app.sla.intervalo-ms:60000}",
        initialDelayString = "${app.sla.initial-delay-ms:10000}"
    )
    public void evaluarSla() {
        log.debug("Iniciando ronda de monitoreo SLA");
        monitoreoSlaPort.evaluarSlaVencidos()
            .doOnSuccess(v  -> log.debug("Ronda de monitoreo SLA completada"))
            .doOnError(err  -> log.error("Error en ronda de monitoreo SLA: {}", err.getMessage()))
            // Cada ronda tiene su propio id: enlaza el escalamiento con su evento y su alerta
            .contextWrite(contexto -> contexto.put(Correlacion.CLAVE, "sla-" + Correlacion.nueva()))
            .subscribe();   // subscribe() necesario porque @Scheduled no es reactivo
    }
}
