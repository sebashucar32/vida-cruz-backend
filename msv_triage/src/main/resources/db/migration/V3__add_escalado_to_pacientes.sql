-- Columna de escalamiento automático (RN-03)
-- Indica si el paciente superó su SLA sin entrar a consulta y fue escalado.
-- Solo se puede escalar una vez (idempotencia garantizada por el caso de uso).
ALTER TABLE pacientes
    ADD COLUMN IF NOT EXISTS escalado BOOLEAN NOT NULL DEFAULT false;
