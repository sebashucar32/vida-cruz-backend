package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.ReporteOperacion;

import java.time.Instant;
import java.util.Map;

public record ReporteOperacionResponse(
        Instant hora,
        long totalPacientes,
        Map<String, Long> conteoPorNivel,
        double tiempoPromedioEsperaMinutos,
        double p95EsperaMinutos
) {
    public static ReporteOperacionResponse from(ReporteOperacion reporte) {
        return new ReporteOperacionResponse(
                reporte.hora(),
                reporte.totalPacientes(),
                reporte.conteoPorNivel(),
                reporte.tiempoPromedioEsperaMinutos(),
                reporte.p95EsperaMinutos()
        );
    }
}
