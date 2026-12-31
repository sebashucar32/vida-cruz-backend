-- Columna para registrar cuándo se realizó el último cambio de estado
ALTER TABLE pacientes
    ADD COLUMN IF NOT EXISTS fecha_ultimo_estado TIMESTAMPTZ NOT NULL DEFAULT now();

-- Tabla de auditoría clínica (RN-04)
-- No expone endpoint de eliminación; solo se escribe.
CREATE TABLE IF NOT EXISTS auditoria_eventos (
    id               UUID PRIMARY KEY,
    paciente_id      UUID         NOT NULL REFERENCES pacientes(id),
    estado_anterior  VARCHAR(20)  NOT NULL,
    estado_nuevo     VARCHAR(20)  NOT NULL,
    tipo_evento      VARCHAR(50)  NOT NULL,
    timestamp        TIMESTAMPTZ  NOT NULL
);
