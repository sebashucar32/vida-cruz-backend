package com.vidacruz.triage.domain.model;

import java.time.Instant;
import java.util.Map;

public record ReporteOperacion(
        Instant hora,
        long totalPacientes,
        Map<String, Long> conteoPorNivel,
        double tiempoPromedioEsperaMinutos,
        double p95EsperaMinutos
) {
}
