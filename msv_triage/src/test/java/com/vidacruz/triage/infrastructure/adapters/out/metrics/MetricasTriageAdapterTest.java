package com.vidacruz.triage.infrastructure.adapters.out.metrics;

import com.vidacruz.triage.domain.model.NivelTriage;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MetricasTriageAdapterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MetricasTriageAdapter metricas = new MetricasTriageAdapter(registry);

    @Test
    void cuentaPorNivelYPublicaLosDemasEnCero() {
        metricas.pacienteClasificado(NivelTriage.CRITICO);
        metricas.pacienteClasificado(NivelTriage.CRITICO);
        metricas.pacienteEscalado(NivelTriage.URGENTE);

        assertThat(valor("triage.pacientes.clasificados", "CRITICO")).isEqualTo(2);
        assertThat(valor("triage.pacientes.clasificados", "NO_URGENTE")).isZero();
        assertThat(valor("triage.pacientes.escalados", "URGENTE")).isEqualTo(1);
        assertThat(valor("triage.pacientes.escalados", "CRITICO")).isZero();
    }

    private double valor(String metrica, String nivel) {
        return registry.get(metrica).tag("nivel", nivel).counter().count();
    }
}
