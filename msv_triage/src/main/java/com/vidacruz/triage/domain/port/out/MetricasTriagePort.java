package com.vidacruz.triage.domain.port.out;

import com.vidacruz.triage.domain.model.NivelTriage;

/** Puerto de salida: indicadores de negocio. El dominio no conoce Micrometer. */
public interface MetricasTriagePort {

    void pacienteClasificado(NivelTriage nivel);

    void pacienteEscalado(NivelTriage nivel);
}
