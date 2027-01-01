package com.vidacruz.triage.infrastructure.adapters.out.metrics;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.port.out.MetricasTriagePort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

/**
 * Adaptador de salida: contadores por nivel de triaje.
 * Se registran todos los niveles al arrancar, para que aparezcan en 0 y no "falten" en los tableros.
 */
@Component
public class MetricasTriageAdapter implements MetricasTriagePort {

    private final Map<NivelTriage, Counter> clasificados = new EnumMap<>(NivelTriage.class);
    private final Map<NivelTriage, Counter> escalados = new EnumMap<>(NivelTriage.class);

    public MetricasTriageAdapter(MeterRegistry meterRegistry) {
        for (NivelTriage nivel : NivelTriage.values()) {
            clasificados.put(nivel, Counter.builder("triage.pacientes.clasificados")
                    .description("Pacientes registrados por nivel de triaje")
                    .tag("nivel", nivel.name()).register(meterRegistry));
            escalados.put(nivel, Counter.builder("triage.pacientes.escalados")
                    .description("Pacientes escalados por superar su SLA")
                    .tag("nivel", nivel.name()).register(meterRegistry));
        }
    }

    @Override
    public void pacienteClasificado(NivelTriage nivel) {
        clasificados.get(nivel).increment();
    }

    @Override
    public void pacienteEscalado(NivelTriage nivel) {
        escalados.get(nivel).increment();
    }
}
