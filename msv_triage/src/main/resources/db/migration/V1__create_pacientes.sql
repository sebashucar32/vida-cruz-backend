-- Tabla de pacientes registrados en triaje
CREATE TABLE IF NOT EXISTS pacientes (
    id                  UUID PRIMARY KEY,
    nombre_completo     VARCHAR(100) NOT NULL,
    edad                INTEGER      NOT NULL,
    frecuencia_cardiaca INTEGER      NOT NULL,
    presion_sistolica   INTEGER      NOT NULL,
    presion_diastolica  INTEGER      NOT NULL,
    spo2                INTEGER      NOT NULL,
    temperatura         NUMERIC(4,1) NOT NULL,
    dolor               INTEGER      NOT NULL,
    gcs                 INTEGER      NOT NULL,
    queja_principal     VARCHAR(500),
    nivel_triage        VARCHAR(20)  NOT NULL,
    estado              VARCHAR(20)  NOT NULL DEFAULT 'REGISTRADO',
    fecha_registro      TIMESTAMPTZ  NOT NULL
);
