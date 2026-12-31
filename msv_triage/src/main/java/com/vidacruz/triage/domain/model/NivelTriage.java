package com.vidacruz.triage.domain.model;

/**
 * Niveles de clasificación de triaje según RN-01.
 * Cada nivel lleva su SLA en minutos (RN-02).
 */
public enum NivelTriage {
    CRITICO(5),
    URGENTE(10),
    URGENTE_2(30),
    NO_URGENTE(60),
    NO_URGENTE_2(120);

    private final int slaMinutos;

    NivelTriage(int slaMinutos) {
        this.slaMinutos = slaMinutos;
    }

    public int getSlaMinutos() {
        return slaMinutos;
    }
}
