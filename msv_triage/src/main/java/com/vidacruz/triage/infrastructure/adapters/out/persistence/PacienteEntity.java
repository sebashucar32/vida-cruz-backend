package com.vidacruz.triage.infrastructure.adapters.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Entidad de persistencia mapeada a la tabla "pacientes" vía R2DBC.
 *
 * Implementa Persistable<UUID> para que R2DBC siempre ejecute INSERT
 * cuando el ID es asignado externamente (UUID generado en el dominio).
 * Sin esto, R2DBC ve el ID no-nulo y asume que el registro ya existe,
 * ejecutando un UPDATE que falla porque la fila no existe todavía.
 */
@Table("pacientes")
public class PacienteEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    /**
     * Campo transient (no mapeado a columna) que indica si esta entidad
     * es nueva. Se marca true al construirla desde el dominio para un INSERT.
     */
    @Transient
    private boolean isNew = false;

    @Column("nombre_completo")
    private String nombreCompleto;

    private int edad;

    @Column("frecuencia_cardiaca")
    private int frecuenciaCardiaca;

    @Column("presion_sistolica")
    private int presionSistolica;

    @Column("presion_diastolica")
    private int presionDiastolica;

    @Column("spo2")
    private int spO2;

    private double temperatura;
    private int dolor;
    private int gcs;

    @Column("queja_principal")
    private String quejaPrincipal;

    @Column("nivel_triage")
    private String nivelTriage;

    private String estado;

    // RN-03: flag persistente de escalamiento automático
    private boolean escalado;

    @Column("fecha_registro")
    private Instant fechaRegistro;

    @Column("fecha_ultimo_estado")
    private Instant fechaUltimoEstado;

    // Constructor vacío requerido por R2DBC
    public PacienteEntity() {}

    // Getters y setters

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }

    public int getEdad() { return edad; }
    public void setEdad(int edad) { this.edad = edad; }

    public int getFrecuenciaCardiaca() { return frecuenciaCardiaca; }
    public void setFrecuenciaCardiaca(int frecuenciaCardiaca) { this.frecuenciaCardiaca = frecuenciaCardiaca; }

    public int getPresionSistolica() { return presionSistolica; }
    public void setPresionSistolica(int presionSistolica) { this.presionSistolica = presionSistolica; }

    public int getPresionDiastolica() { return presionDiastolica; }
    public void setPresionDiastolica(int presionDiastolica) { this.presionDiastolica = presionDiastolica; }

    public int getSpO2() { return spO2; }
    public void setSpO2(int spO2) { this.spO2 = spO2; }

    public double getTemperatura() { return temperatura; }
    public void setTemperatura(double temperatura) { this.temperatura = temperatura; }

    public int getDolor() { return dolor; }
    public void setDolor(int dolor) { this.dolor = dolor; }

    public int getGcs() { return gcs; }
    public void setGcs(int gcs) { this.gcs = gcs; }

    public String getQuejaPrincipal() { return quejaPrincipal; }
    public void setQuejaPrincipal(String quejaPrincipal) { this.quejaPrincipal = quejaPrincipal; }

    public String getNivelTriage() { return nivelTriage; }
    public void setNivelTriage(String nivelTriage) { this.nivelTriage = nivelTriage; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public boolean isEscalado() { return escalado; }
    public void setEscalado(boolean escalado) { this.escalado = escalado; }

    public Instant getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(Instant fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    public Instant getFechaUltimoEstado() { return fechaUltimoEstado; }
    public void setFechaUltimoEstado(Instant fechaUltimoEstado) { this.fechaUltimoEstado = fechaUltimoEstado; }

    // ----------------------------------------------------------------
    // Persistable: le indica a R2DBC si debe hacer INSERT o UPDATE
    // ----------------------------------------------------------------

    @Override
    public boolean isNew() { return isNew; }

    /** Llamar a este método antes de guardar una entidad nueva. */
    public void markAsNew() { this.isNew = true; }
}
