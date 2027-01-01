WITH entradas_consulta AS (
    SELECT
        ae.paciente_id,
        ae.timestamp,
        ROW_NUMBER() OVER (
            PARTITION BY ae.paciente_id
            ORDER BY ae.timestamp ASC
        ) AS posicion
    FROM auditoria_eventos ae
    WHERE ae.estado_nuevo = 'EN_CONSULTA'
),
primera_entrada AS (
    SELECT paciente_id, timestamp
    FROM entradas_consulta
    WHERE posicion = 1
),
pacientes_rango AS (
    SELECT
        p.id,
        p.nivel_triage,
        p.fecha_registro,
        date_trunc('hour', p.fecha_registro AT TIME ZONE 'UTC') AT TIME ZONE 'UTC' AS hora,
        pe.timestamp AS primera_consulta
    FROM pacientes p
    LEFT JOIN primera_entrada pe ON pe.paciente_id = p.id
    WHERE p.fecha_registro >= :desde
      AND p.fecha_registro < :hasta
),
esperas AS (
    SELECT
        pr.*,
        CASE
            WHEN pr.primera_consulta IS NOT NULL
            THEN EXTRACT(EPOCH FROM (pr.primera_consulta - pr.fecha_registro)) / 60.0
        END AS espera_minutos
    FROM pacientes_rango pr
)
SELECT
    hora,
    COUNT(*) AS total_pacientes,
    COUNT(*) FILTER (WHERE nivel_triage = 'CRITICO') AS critico,
    COUNT(*) FILTER (WHERE nivel_triage = 'URGENTE') AS urgente,
    COUNT(*) FILTER (WHERE nivel_triage = 'URGENTE_2') AS urgente_2,
    COUNT(*) FILTER (WHERE nivel_triage = 'NO_URGENTE') AS no_urgente,
    COUNT(*) FILTER (WHERE nivel_triage = 'NO_URGENTE_2') AS no_urgente_2,
    COALESCE(AVG(espera_minutos), 0.0) AS promedio_espera_minutos,
    COALESCE(
        PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY espera_minutos)
            FILTER (WHERE espera_minutos IS NOT NULL),
        0.0
    ) AS p95_espera_minutos
FROM esperas
GROUP BY hora
ORDER BY hora ASC;
