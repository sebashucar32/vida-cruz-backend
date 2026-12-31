package com.vidacruz.triage.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Entidad de dominio que representa a un paciente en triaje.
 *
 * Contiene los signos vitales, el nivel clasificado y los metadatos
 * del registro. Es el objeto central del dominio: no depende de
 * ningún framework ni infraestructura.
 */
public class Paciente {
    private UUID id;
    private String nombreCompleto;
    private int edad;

    // Signos vitales numéricos
    private int frecuenciaCardiaca;    // bpm
    private int presionSistolica;      // mmHg
    private int presionDiastolica;     // mmHg
    private int spO2;                  // %
    private double temperatura;        // °C
    private int dolor;                 // escala 0-10
    private int gcs;                   // escala 3-15

    // Queja principal en texto libre (usado para NO_URGENTE_2)
    private String quejaPrincipal;

    // Resultado de la clasificación
    private NivelTriage nivelTriage;
    private String estado;
    private Instant fechaRegistro;
    private Instant fechaUltimoEstado;

    // Constructor para crear un paciente nuevo desde los datos de entrada
    public Paciente(String nombreCompleto, int edad, int frecuenciaCardiaca,
                    int presionSistolica, int presionDiastolica, int spO2,
                    double temperatura, int dolor, int gcs, String quejaPrincipal) {
        this.id = UUID.randomUUID();
        this.nombreCompleto = nombreCompleto;
        this.edad = edad;
        this.frecuenciaCardiaca = frecuenciaCardiaca;
        this.presionSistolica = presionSistolica;
        this.presionDiastolica = presionDiastolica;
        this.spO2 = spO2;
        this.temperatura = temperatura;
        this.dolor = dolor;
        this.gcs = gcs;
        this.quejaPrincipal = quejaPrincipal;
        this.estado = "REGISTRADO";
        this.fechaRegistro = Instant.now();
        this.fechaUltimoEstado = this.fechaRegistro;
    }

    // Constructor de rehidratación: reconstruye el dominio desde la persistencia
    public Paciente(UUID id, String nombreCompleto, int edad, int frecuenciaCardiaca,
                    int presionSistolica, int presionDiastolica, int spO2,
                    double temperatura, int dolor, int gcs, String quejaPrincipal,
                    NivelTriage nivelTriage, String estado,
                    Instant fechaRegistro, Instant fechaUltimoEstado) {
        this.id = id;
        this.nombreCompleto = nombreCompleto;
        this.edad = edad;
        this.frecuenciaCardiaca = frecuenciaCardiaca;
        this.presionSistolica = presionSistolica;
        this.presionDiastolica = presionDiastolica;
        this.spO2 = spO2;
        this.temperatura = temperatura;
        this.dolor = dolor;
        this.gcs = gcs;
        this.quejaPrincipal = quejaPrincipal;
        this.nivelTriage = nivelTriage;
        this.estado = estado;
        this.fechaRegistro = fechaRegistro;
        this.fechaUltimoEstado = fechaUltimoEstado;
    }

    // Getters

    public UUID getId() { return id; }
    public String getNombreCompleto() { return nombreCompleto; }
    public int getEdad() { return edad; }
    public int getFrecuenciaCardiaca() { return frecuenciaCardiaca; }
    public int getPresionSistolica() { return presionSistolica; }
    public int getPresionDiastolica() { return presionDiastolica; }
    public int getSpO2() { return spO2; }
    public double getTemperatura() { return temperatura; }
    public int getDolor() { return dolor; }
    public int getGcs() { return gcs; }
    public String getQuejaPrincipal() { return quejaPrincipal; }
    public NivelTriage getNivelTriage() { return nivelTriage; }
    public String getEstado() { return estado; }
    public Instant getFechaRegistro() { return fechaRegistro; }
    public Instant getFechaUltimoEstado() { return fechaUltimoEstado; }

    // Setter solo para el nivel (lo asigna el caso de uso tras clasificar)
    public void setNivelTriage(NivelTriage nivelTriage) {
        this.nivelTriage = nivelTriage;
    }

    // Setter de estado: lo usa el caso de uso de transición
    public void setEstado(String estado) {
        this.estado = estado;
        this.fechaUltimoEstado = Instant.now();
    }
}
