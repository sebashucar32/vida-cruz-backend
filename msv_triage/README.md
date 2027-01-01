# msv-triage

Microservicio de **Triage** del sistema VidaCruz. Registra pacientes, los clasifica automáticamente por nivel de urgencia, gestiona sus transiciones de estado clínico y publica los eventos correspondientes en Kafka.

---

## ¿Qué hace este microservicio?

| Responsabilidad           | Descripción                                                                          |
|---------------------------|--------------------------------------------------------------------------------------|
| Registro de paciente      | Recibe signos vitales vía POST, valida rangos y persiste en PostgreSQL               |
| Clasificación automática  | Aplica RN-01 (5 niveles) y asigna SLA según RN-02                                   |
| Actualización de estado   | Permite transiciones de estado clínico vía PATCH con validación de flujo             |
| Consulta de paciente      | Devuelve datos completos, estado actual, flag de escalado y tiempo en estado actual  |
| Auditoría clínica (RN-04) | Registra cada cambio de estado con timestamp, estados y tipo de evento               |
| Publicación de eventos    | Publica eventos en el topic Kafka `triaje.eventos`                                   |
| Alertas médicas           | Publica alertas resilientes de escalamiento en Kafka                                 |
| Reporte de operación      | Agrupa registros por hora y calcula esperas promedio y p95 desde PostgreSQL           |

---

## Stack tecnológico

| Tecnología        | Versión   | Rol                                       |
|-------------------|-----------|-------------------------------------------|
| Java              | 17        | Lenguaje base                             |
| Spring Boot       | 3.2.5     | Framework principal                       |
| Spring WebFlux    | 3.2.5     | API REST reactiva (non-blocking)          |
| Reactor Kafka     | latest    | Productor Kafka reactivo                  |
| Spring Data R2DBC | 3.2.5     | Persistencia reactiva en PostgreSQL       |
| PostgreSQL        | 15+       | Base de datos relacional                  |
| Flyway            | incluido  | Migraciones de base de datos              |
| Maven             | 3.9+      | Gestión de dependencias y build           |

---

## Arquitectura hexagonal

```
com.vidacruz.triage
│
├── domain/                                  ← Núcleo del negocio (sin dependencias de frameworks)
│   ├── model/
│   │   ├── Paciente.java                    ← Entidad de dominio con signos vitales y estado
│   │   ├── NivelTriage.java                 ← Enum con los 5 niveles y su SLA en minutos
│   │   ├── AuditEntry.java                  ← Registro inmutable de auditoría (RN-04)
│   │   └── TransicionEstadoInvalidaException.java  ← Excepción para transiciones inválidas (→ 409)
│   ├── port/
│   │   ├── in/
│   │   │   ├── RegistrarPacientePort.java   ← Contrato para el POST de registro
│   │   │   ├── ActualizarEstadoPort.java    ← Contrato para el PATCH de estado
│   │   │   └── ObtenerPacientePort.java     ← Contrato para el GET de paciente
│   │   └── out/
│   │       ├── PacienteRepositoryPort.java  ← Contrato de persistencia (guardar, buscar, actualizar)
│   │       ├── AuditoriaRepositoryPort.java ← Contrato de persistencia de auditoría
│   │       └── PacienteEventoPort.java      ← Contrato de publicación Kafka (3 eventos)
│   └── usecase/
│       ├── PacienteUseCase.java             ← Lógica RN-01 + orquestación registro
│       ├── ActualizarEstadoUseCase.java     ← Validación de transición + auditoría + evento
│       └── ObtenerPacienteUseCase.java      ← Consulta por ID
│
└── infrastructure/
    ├── adapters/
    │   ├── in/
    │   │   └── web/
    │   │       ├── PacienteController.java          ← POST, PATCH y GET
    │   │       ├── RegistrarPacienteRequest.java     ← DTO entrada registro
    │   │       ├── RegistrarPacienteResponse.java    ← DTO salida registro
    │   │       ├── ActualizarEstadoRequest.java      ← DTO entrada PATCH
    │   │       ├── PacienteDetalleResponse.java      ← DTO salida PATCH y GET
    │   │       └── GlobalExceptionHandler.java       ← 400, 409 con mensajes claros
    │   └── out/
    │       ├── kafka/
    │       │   └── PacienteEventoAdapter.java        ← Publica los 3 eventos en triaje.eventos
    │       └── persistence/
    │           ├── PacienteEntity.java               ← Entidad R2DBC (tabla pacientes)
    │           ├── PacienteR2dbcRepository.java      ← Repositorio reactivo Spring Data
    │           ├── PacientePersistenceAdapter.java   ← Mapeo dominio ↔ entidad (guardar, buscar, actualizar)
    │           ├── AuditoriaEntity.java              ← Entidad R2DBC (tabla auditoria_eventos)
    │           ├── AuditoriaR2dbcRepository.java     ← Repositorio reactivo de auditoría
    │           └── AuditoriaPersistenceAdapter.java  ← Persiste entradas de auditoría
    └── config/
        ├── KafkaConfig.java         ← KafkaSender reactivo
        └── R2dbcConfig.java         ← R2DBC + ejecución de Flyway
```

**Regla clave:** `domain` no importa nada de `infrastructure`. La dependencia siempre va de infrastructure → domain.

---

## Funcionalidad 1: Registro de pacientes

### `POST /triage/pacientes`

Registra un paciente, lo clasifica automáticamente según RN-01 y publica el evento `paciente_registrado` en Kafka.

**Request body:**

```json
{
  "nombreCompleto": "Juan Pérez",
  "edad": 45,
  "frecuenciaCardiaca": 95,
  "presionSistolica": 130,
  "presionDiastolica": 85,
  "spO2": 97,
  "temperatura": 37.2,
  "dolor": 4,
  "gcs": 15,
  "quejaPrincipal": "dolor de cabeza"
}
```

**Respuesta 201 Created:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "nivelTriage": "URGENTE_2",
  "slaMinutos": 30,
  "estado": "REGISTRADO",
  "fechaRegistro": "2026-12-31T10:15:00Z"
}
```

**Respuesta 400** (campo fuera de rango):

```json
{
  "status": 400,
  "error": "Datos inválidos",
  "campos": {
    "spO2": "El SpO2 mínimo es 70%"
  }
}
```

---

## Funcionalidad 2: Actualización de estado clínico

### `PATCH /triage/pacientes/{id}/estado`

Cambia el estado clínico del paciente, registra la auditoría (RN-04) y publica el evento Kafka correspondiente.

**Estados válidos:** `REGISTRADO` · `EN_CONSULTA` · `ALTA`

**Transiciones permitidas:**

| Estado actual | Estados destino permitidos |
|---------------|---------------------------|
| REGISTRADO    | EN_CONSULTA, ALTA          |
| EN_CONSULTA   | ALTA                       |
| ALTA          | _(ninguno)_                |

**Request body:**

```json
{ "estado": "EN_CONSULTA" }
```

**Respuesta 200 OK:**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "nombreCompleto": "Juan Pérez",
  "nivelTriage": "URGENTE_2",
  "slaMinutos": 30,
  "estado": "EN_CONSULTA",
  "escalado": false,
  "segundosEnEstadoActual": 0,
  "fechaRegistro": "2026-12-31T10:15:00Z",
  "fechaUltimoEstado": "2026-12-31T10:20:00Z"
}
```

**Respuesta 409** (transición inválida, ej. ALTA → EN_CONSULTA):

```json
{
  "status": 409,
  "error": "Transición inválida: no se puede pasar de ALTA a EN_CONSULTA"
}
```

**Respuesta 404** (paciente no encontrado):

```json
{
  "status": 404,
  "error": "Paciente no encontrado: 3fa85f64-..."
}
```

### `GET /triage/pacientes/{id}`

Devuelve los datos completos del paciente: signos vitales, nivel de triaje, SLA, estado actual, flag de escalado y tiempo transcurrido en el estado actual.

**Respuesta 200 OK:** misma estructura que el PATCH.

---

## Reglas de negocio

### RN-01: Clasificación de triaje

Se evalúa en orden de gravedad; el primer nivel que se cumpla determina la clasificación.

| Nivel | Nombre       | Condiciones (cualquiera)                                              |
|-------|--------------|-----------------------------------------------------------------------|
| 1     | CRITICO      | FC < 40 o FC > 120, SpO2 < 90, P. sistólica < 90, GCS ≤ 8           |
| 2     | URGENTE      | 90 ≤ SpO2 ≤ 93, 90 ≤ P. sistólica ≤ 100, Temp ≥ 38.5, 9 ≤ GCS ≤ 13 |
| 3     | URGENTE_2    | 90 ≤ FC ≤ 120, 38.0 ≤ Temp < 38.5, Dolor ≥ 7                        |
| 4     | NO_URGENTE   | No cumple ninguna condición anterior                                  |
| 5     | NO_URGENTE_2 | Clasifica como nivel 4 y queja pertenece a lista administrativa       |

Quejas administrativas: `documentos`, `recolección de resultados`, `renovación de recetario`,
`vacunación` y `seguimiento`. Se comparan sin distinguir mayúsculas ni tildes.

### RN-02: SLA por nivel

| Nivel        | SLA (minutos) |
|--------------|---------------|
| CRITICO      | 5             |
| URGENTE      | 10            |
| URGENTE_2    | 30            |
| NO_URGENTE   | 60            |
| NO_URGENTE_2 | 120           |

### RN-03: Idempotencia del escalamiento

El flag se marca con un `UPDATE` condicional (`estado = 'REGISTRADO' AND escalado = false`).
Si no afecta filas, no se audita ni se publica nada, aunque haya varias rondas o réplicas a la vez.

### RN-04: Auditoría clínica

El registro, cada cambio de estado y el escalamiento generan un registro en la tabla `auditoria_eventos` con:
- `timestamp` del momento del cambio
- `paciente_id`
- `estado_anterior` (nulo en el registro) y `estado_nuevo`
- `tipo_evento` (`paciente_registrado`, `paciente_en_consulta`, `paciente_escalado` o `paciente_alta`)

El cambio del paciente y su auditoría se guardan en la misma transacción; los eventos Kafka se
publican después de confirmarla.

La auditoría no tiene endpoint de eliminación.

---

## Validaciones de datos

| Campo               | Rango válido                                      |
|---------------------|---------------------------------------------------|
| nombreCompleto      | 3 – 100 caracteres                                |
| edad                | 0 – 120 años                                      |
| frecuenciaCardiaca  | 20 – 250 bpm                                      |
| presionSistolica    | 60 – 260 mmHg                                     |
| presionDiastolica   | 30 – 160 mmHg, y siempre menor que la sistólica   |
| spO2                | 70 – 100 %                                        |
| temperatura         | 34.0 – 42.0 °C                                    |
| dolor               | 0 – 10                                            |
| gcs                 | 3 – 15                                            |

---

## Eventos Kafka

| Topic            | Evento                 | Cuándo se publica                        |
|------------------|------------------------|------------------------------------------|
| `triaje.eventos` | `paciente_registrado`  | Al completar el POST de registro         |
| `triaje.eventos` | `paciente_en_consulta` | Al hacer PATCH con estado EN_CONSULTA    |
| `triaje.eventos` | `paciente_alta`        | Al hacer PATCH con estado ALTA           |
| `triaje.eventos` | `paciente_escalado`    | Cuando el scheduler detecta SLA vencido  |

---

## Alertas de escalamiento médico

El canal elegido es Kafka, porque ya integra los microservicios de forma
asíncrona y permite que equipos médicos u otros sistemas consuman alertas sin
acoplarse al microservicio de triaje.

Cuando vence el SLA y el paciente es escalado, se publica una alerta en:

- `triaje.alertas`: canal principal para el equipo médico.
- `triaje.alertas.dlq`: destino de respaldo si la entrega principal falla después
  de los reintentos.

Formato principal de la alerta:

```json
{
  "tipo": "paciente_escalado",
  "pacienteId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "nivelTriage": "URGENTE",
  "slaMinutos": 10,
  "estado": "REGISTRADO",
  "fechaRegistro": "2026-12-31T10:15:00Z",
  "generadoEn": "2026-12-31T10:25:00Z",
  "accionRequerida": "Atender al paciente escalado"
}
```

Supuestos:

- Existe un consumidor autorizado del canal `triaje.alertas`.
- La clave Kafka es el `pacienteId`, por lo que las alertas del mismo paciente
  conservan orden dentro de una partición.
- Kafka confirma con `acks=all`; el productor usa reintentos configurados.
- La publicación aplica tres reintentos reactivos con espera exponencial antes
  de enviar a DLQ.
- Si falla tanto el canal principal como la DLQ, el escalamiento ya persistido
  permanece registrado y queda trazado en los logs; no se revierte.
- El flujo conserva la idempotencia RN-03: un paciente solo genera una alerta por
  escalamiento.

ADR corto: se eligió Kafka en lugar de un email o webhook directo porque permite
resiliencia, desacoplamiento y adaptación futura a Slack, WhatsApp, push,
correo o un sistema hospitalario. El formato es JSON estable y contiene el
contexto mínimo necesario para que el equipo actúe.

---

## Reporte de operación

### `GET /triage/reportes/operacion`

Devuelve una serie agrupada por hora para los pacientes registrados dentro del
rango ISO 8601 indicado por `desde` y `hasta`.

```bash
curl "http://localhost:8081/triage/reportes/operacion?desde=2026-12-31T10:00:00Z&hasta=2026-12-31T12:00:00Z"
```

Respuesta de ejemplo:

```json
[
  {
    "hora": "2026-12-31T10:00:00Z",
    "totalPacientes": 5,
    "conteoPorNivel": {
      "CRITICO": 1,
      "URGENTE": 2,
      "URGENTE_2": 1,
      "NO_URGENTE": 1,
      "NO_URGENTE_2": 0
    },
    "tiempoPromedioEsperaMinutos": 8.5,
    "p95EsperaMinutos": 14.0
  }
]
```

El tiempo de espera se calcula desde `fecha_registro` hasta la primera entrada
a consulta registrada en `auditoria_eventos` (`estado_nuevo = EN_CONSULTA`).
Los pacientes sin entrada a consulta no participan en promedio ni p95.

La consulta avanzada utilizada por el repositorio está en
`src/main/resources/sql/reporte-operacion.sql`. Usa `ROW_NUMBER()` con `OVER`,
agregados filtrados por nivel y `PERCENTILE_CONT` para el percentil 95.

---

## Migraciones de base de datos

| Archivo                                          | Descripción                                             |
|--------------------------------------------------|---------------------------------------------------------|
| `V1__create_pacientes.sql`                       | Tabla `pacientes`                                       |
| `V2__create_auditoria_and_estado_timestamp.sql`  | Columna `fecha_ultimo_estado` + tabla `auditoria_eventos` |
| `V3__add_escalado_to_pacientes.sql`              | Columna `escalado`                                      |
| `V4__auditoria_estado_anterior_nullable.sql`     | `estado_anterior` admite nulo (auditoría del registro)  |

---

## Configuración

Todas las propiedades están en `src/main/resources/application.yml`.

| Propiedad                            | Valor por defecto                            | Descripción                     |
|--------------------------------------|----------------------------------------------|---------------------------------|
| `spring.r2dbc.url`                   | `r2dbc:postgresql://localhost:5432/db_triage` | URL R2DBC                      |
| `spring.r2dbc.username`              | `postgres`                                   | Usuario de base de datos        |
| `spring.r2dbc.password`              | `postgres`                                   | Contraseña                      |
| `spring.flyway.url`                  | `jdbc:postgresql://localhost:5432/db_triage` | URL JDBC para Flyway            |
| `spring.kafka.bootstrap-servers`     | `localhost:9092`                             | Broker Kafka                    |
| `app.kafka.topics.triage-eventos`    | `triaje.eventos`                             | Topic de eventos de pacientes   |
| `app.kafka.topics.alertas`           | `triaje.alertas`                             | Alertas al equipo médico        |
| `app.kafka.topics.alertas-dlq`       | `triaje.alertas.dlq`                         | DLQ de alertas no entregadas    |

---

## Requisitos previos

- **Java 17** (`java -version`)
- **Maven 3.9+** (`mvn -version`)
- **PostgreSQL 15+** con la base de datos `db_triage` creada
- **Kafka** corriendo en `localhost:9092`

```sql
CREATE DATABASE db_triage;
```

Flyway ejecuta automáticamente las migraciones al arrancar.

---

## Ejecutar el microservicio

```bash
mvn spring-boot:run
```

```bash
# Health check
curl http://localhost:8081/actuator/health
```
