-- RN-04: el registro del paciente también se audita.
-- En ese evento no existe un estado anterior, por lo que la columna admite NULL.
ALTER TABLE auditoria_eventos
    ALTER COLUMN estado_anterior DROP NOT NULL;
