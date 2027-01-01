# msv-asistente-clinico

Microservicio de **Asistente Clínico** del sistema VidaCruz. Recibe los eventos de triage clasificados por `msv-triage` y gestiona la atención clínica del paciente: seguimiento de síntomas, registro de intervenciones y soporte a decisiones médicas.

---

## ¿Qué hace este microservicio?

| Responsabilidad | Descripción |
|---|---|
| Recepción de eventos de triage | Consume `triaje.eventos` publicados por `msv-triage` vía Kafka |
| Estado de urgencias | Reconstruye y expone pacientes activos por nivel desde `triaje.eventos` |
| Gestión de atención clínica | Registra intervenciones y seguimiento del estado del paciente |
| Soporte a decisiones | Provee información clínica consolidada al personal médico |
| Publicación de comandos | Publica en `asistente.commands` para notificar a `msv-triage` sobre cambios de estado |

---

## Stack tecnológico

| Tecnología | Versión | Rol |
|---|---|---|
| Java | 17 | Lenguaje base |
| Spring Boot | 3.5.15 | Framework principal |
| Spring WebFlux | 6.2 | API REST reactiva (non-blocking) |
| Reactor Kafka | latest | Productor/consumidor Kafka reactivo |
| Spring Data R2DBC | 3.5 | Persistencia reactiva en PostgreSQL |
| PostgreSQL | 15+ | Base de datos relacional |
| Flyway | incluido en Boot | Migraciones de base de datos |
| Lombok | incluido en Boot | Reducción de boilerplate |
| Spring Data Redis Reactive | 3.5 | Persistencia reactiva de la vista de urgencias |
| Spring AI | 1.1.8 | Chat y embeddings de Gemini, vector store |
| Resilience4j | 2.3.0 | Circuit breaker del proveedor de IA |
| Maven | 3.9+ | Gestión de dependencias y build |

---

## Arquitectura hexagonal

```
com.vidacruz.asistente
│
├── domain/                        ← Núcleo del negocio (sin dependencias de frameworks)
│   ├── model/                     ← Entidades y objetos de valor del dominio
│   ├── port/
│   │   ├── in/                    ← Interfaces que el dominio expone (casos de uso)
│   │   └── out/                   ← Interfaces que el dominio necesita (repos, eventos)
│   └── usecase/                   ← Implementación de los casos de uso
│
└── infrastructure/                ← Adaptadores y configuración técnica
    ├── adapters/
    │   ├── in/
    │   │   ├── web/               ← Controladores WebFlux (entrada HTTP)
    │   │   └── kafka/             ← Consumidores Kafka (entrada de eventos de triage)
    │   └── out/
    │       ├── persistence/       ← Repositorios R2DBC (salida a base de datos)
    │       └── kafka/             ← Productores Kafka (salida de comandos)
    └── config/                    ← Beans de configuración (Kafka, R2DBC, Flyway)
```

**Regla clave:** el paquete `domain` no importa nada de `infrastructure`. La dependencia siempre va de infrastructure → domain.

---

## Configuración

Todas las propiedades están en `src/main/resources/application.yml`.

### Variables a ajustar antes de ejecutar

| Propiedad | Valor por defecto | Descripción |
|---|---|---|
| `spring.r2dbc.url` | `r2dbc:postgresql://localhost:5432/db_asistente` | URL R2DBC de PostgreSQL |
| `spring.r2dbc.username` | `postgres` | Usuario de base de datos |
| `spring.r2dbc.password` | `postgres` | Contraseña de base de datos |
| `spring.flyway.url` | `jdbc:postgresql://localhost:5432/db_asistente` | URL JDBC para Flyway |
| `spring.kafka.bootstrap-servers` | `localhost:9092` | Broker de Kafka |
| `spring.kafka.consumer.group-id` | `asistente-consumer-group` | Grupo de consumo Kafka |
| `spring.data.redis.host` | `localhost` | Servidor Redis para la vista de urgencias |
| `spring.data.redis.port` | `6379` | Puerto de Redis |
| `app.kafka.topics.triaje-eventos` | `triaje.eventos` | Topic que escucha (desde msv-triage) |
| `app.kafka.topics.asistente-commands` | `asistente.commands` | Topic donde publica respuestas |

> **Nota sobre `auto-offset-reset: earliest`:** el consumidor arranca leyendo desde el mensaje más antiguo disponible. Esto garantiza que ningún evento de triage se pierda si el servicio estuvo caído.

## Consulta clínica con RAG

`POST /asistente/consulta` responde preguntas en lenguaje natural sobre los protocolos de
`src/main/resources/corpus/protocolos-clinicos.json`.

```
pregunta ─► embeddings (Gemini) ─► vector store en memoria ─► ¿secciones relevantes?
                                                                │no: "No existe un protocolo..."
                                                                ▼sí
                               respuesta ◄─ validación RN-05 ◄─ LLM (Gemini)
```

```bash
curl -X POST http://localhost:8082/asistente/consulta \
  -H "Content-Type: application/json" \
  -d "{\"pregunta\":\"¿Cuáles son las medidas iniciales ante una crisis hipertensiva?\"}"
```

```json
{
  "respuesta": "Reconfirmar la presión tras 5 minutos de reposo. No reducirla más de un 25% en la primera hora...",
  "fuentes": [
    { "protocolo": "PROTO-001", "seccion": "Medidas iniciales" }
  ]
}
```

### Anti-alucinación (RN-05)

La respuesta del LLM no se devuelve sin comprobarla:

| Situación | Resultado |
|---|---|
| Ninguna sección supera la similitud mínima | Aviso de "no existe protocolo", sin llamar al LLM |
| El LLM indica que los protocolos no tratan la condición | Aviso de "no existe protocolo" |
| No cita fuentes, o cita alguna que no se le entregó | Se descarta: aviso de "no existe protocolo" |
| Menciona una cifra que no está en las secciones citadas | Se sustituye por el texto literal del protocolo |

Límite conocido: la comprobación de cifras detecta números escritos con dígitos, no con palabras.

### Modo degradado

Las llamadas a Gemini tienen timeout y un circuit breaker de Resilience4j. Si fallan, se agota la
cuota o falta la API key, la respuesta es `503` con la cabecera `Retry-After`:

```json
{ "status": 503, "error": "El asistente clínico no está disponible en este momento. Intente de nuevo en unos minutos." }
```

`/asistente/estado-urgencias` y `msv-triage` no dependen de Gemini y siguen funcionando.

### Configuración

| Variable / propiedad | Por defecto | Descripción |
|---|---|---|
| `GEMINI_API_KEY` | — | API key de [Google AI Studio](https://aistudio.google.com). Solo por variable de entorno |
| `GEMINI_CHAT_MODEL` | `gemini-3.5-flash-lite` | Modelo de chat |
| `GEMINI_EMBEDDING_MODEL` | `gemini-embedding-001` | Modelo de embeddings |
| `RAG_SIMILITUD_MINIMA` | `0.55` | Subirla si recupera secciones ajenas; bajarla si omite relevantes |
| `app.llm.timeout` | `20s` | Tiempo máximo por llamada |
| `app.llm.circuit-breaker.*` | ver `application.yml` | Ventana, porcentaje de fallos y espera |

### Métricas

En `/actuator/metrics`: `asistente.llm.latencia` (por operación y resultado) y
`resilience4j.circuitbreaker.*` (estado del circuito).

Decisiones: [ADR-001](../docs/adr/ADR-001-rag-con-gemini-y-spring-ai.md) (proveedor y modo degradado)
y [ADR-002](../docs/adr/ADR-002-vector-store-en-memoria.md) (vector store).

## Estado de urgencias en tiempo real

`GET /asistente/estado-urgencias` devuelve los pacientes activos agrupados por
nivel de triaje. Un paciente permanece activo salvo que su último evento tenga
estado `ALTA`.

```bash
curl http://localhost:8082/asistente/estado-urgencias
```

Respuesta de ejemplo:

```json
{
  "CRITICO": 2,
  "URGENTE": 3,
  "URGENTE_2": 1,
  "NO_URGENTE": 4,
  "NO_URGENTE_2": 1
}
```

El servicio consume únicamente el topic `triaje.eventos` y mantiene la vista
reactiva en Redis bajo la clave hash
`vida-cruz:estado-urgencias:pacientes-activos`. Redis debe estar disponible antes
de iniciar este microservicio.

---

## Requisitos previos

- **Java 17** instalado (`java -version`)
- **Maven 3.9+** instalado (`mvn -version`)
- **PostgreSQL 15+** corriendo localmente con la base de datos `db_asistente` creada
- **Redis** corriendo localmente en `localhost:6379`
- **Kafka** corriendo en `localhost:9092`
- **`msv-triage` corriendo** en `localhost:8081` (publica los eventos que este servicio consume)

### Crear la base de datos

```sql
CREATE DATABASE db_asistente;
```

Flyway ejecuta automáticamente los scripts SQL de `src/main/resources/db/migration/` al arrancar.

### Levantar Kafka con Docker (opcional)

```bash
docker run -d --name kafka \
  -p 9092:9092 \
  -e KAFKA_CFG_ZOOKEEPER_CONNECT=zookeeper:2181 \
  bitnami/kafka:latest
```

---

## Ejecutar el microservicio

```bash
# Compilar y ejecutar
mvn spring-boot:run

# Solo compilar
mvn clean package

# Ejecutar el JAR generado
java -jar target/msv-asistente-clinico-1.0.0-SNAPSHOT.jar
```

---

## Validar que el microservicio está corriendo

```bash
# Health check
curl http://localhost:8082/actuator/health

# Respuesta esperada
# {"status":"UP"}
```

---

## Migraciones de base de datos

Los scripts SQL van en `src/main/resources/db/migration/` siguiendo la convención de Flyway:

```
V1__create_atencion_table.sql
V2__add_intervencion_table.sql
```

Flyway los detecta y ejecuta en orden al iniciar la aplicación.

---

## Comunicación entre microservicios

```
msv-triage  ──[triaje.eventos]──►  msv-asistente-clinico
            ◄─[asistente.commands]─
```

- `triaje.eventos`: este servicio **escucha** aquí los eventos de pacientes y reconstruye el estado de urgencias.
- `asistente.commands`: este servicio **publica** aquí para informar a triage sobre el estado de la atención clínica.

---

## Orden de arranque recomendado

1. PostgreSQL
2. Kafka
3. `msv-triage` (puerto 8081)
4. `msv-asistente-clinico` (puerto 8082)
