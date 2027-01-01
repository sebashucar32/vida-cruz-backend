# msv-asistente-clinico

Microservicio de **Asistente Clínico** del sistema VidaCruz. Responde consultas sobre los protocolos clínicos
internos con IA, citando la fuente, y muestra el estado de la urgencia en tiempo real. Visión general y
diagrama en el [README principal](../README.md).

---

## ¿Qué hace este microservicio?

| Responsabilidad | Descripción |
|---|---|
| Consulta de protocolos | Responde en lenguaje natural con RAG sobre el corpus oficial, con cita obligatoria (RN-05) |
| Modo degradado | Si el proveedor de IA falla, responde 503 con un mensaje claro |
| Estado de urgencias | Reconstruye los pacientes activos por nivel consumiendo `triaje.eventos`, sin llamar a la API de triaje |

---

## Stack tecnológico

| Tecnología | Versión | Rol |
|---|---|---|
| Java | 17 | Lenguaje base |
| Spring Boot | 3.5.15 | Framework principal |
| Spring WebFlux | 6.2 | API REST reactiva (non-blocking) |
| Reactor Kafka | 1.3 | Consumidor Kafka reactivo |
| PostgreSQL con R2DBC y Flyway | incluido en Boot | Configurado, sin tablas todavía: el estado vive en Redis |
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
    │   │   ├── web/               ← Controladores WebFlux y manejo de errores
    │   │   └── kafka/             ← Consumidor de triaje.eventos
    │   └── out/
    │       ├── ia/                ← Gemini, con timeout y circuit breaker
    │       ├── retrieval/         ← Búsqueda semántica en el corpus
    │       └── persistence/       ← Vista de urgencias en Redis
    ├── correlacion/               ← X-Correlation-Id en HTTP, Kafka y logs
    └── config/                    ← API key, circuit breaker, Kafka y R2DBC
```

**Regla clave:** el paquete `domain` no importa nada de `infrastructure`. La dependencia siempre va de infrastructure → domain.

---

## Observabilidad

**Probes** (públicos, sin API key):

- `/actuator/health/liveness`: el proceso está vivo.
- `/actuator/health/readiness`: puede recibir tráfico; comprueba Redis. Gemini no se incluye: si cae, el servicio sigue en modo degradado.

**Métricas** en `/actuator/prometheus` y `/actuator/metrics` (requieren `X-API-Key`):

| Métrica | Etiquetas | Descripción |
|---|---|---|
| `asistente.llm.latencia` | `operacion`, `resultado` | Latencia de las llamadas a Gemini |
| `resilience4j.circuitbreaker.state` | `state` | Estado del circuito del LLM |
| `http.server.requests` | `uri`, `status` | Peticiones HTTP y su latencia |

**Logs con correlación.** Cada petición recibe un `X-Correlation-Id` (se respeta el que envíe el cliente),
que vuelve en la respuesta, aparece en todos los logs y viaja como cabecera de Kafka. Con el mismo id se
sigue una operación desde `msv-triage` hasta `msv-asistente-clinico`. En contenedores los logs salen en
JSON (formato ECS).

---

## Seguridad

Todos los endpoints exigen la cabecera `X-API-Key` con el valor de la variable de entorno `API_KEY`;
sin ella responden `401`. Solo `/actuator/health` es público, para los probes. El servicio no arranca si
`API_KEY` falta o tiene menos de 16 caracteres. Decisión en [ADR-003](../docs/adr/ADR-003-autenticacion-por-api-key.md).

---

## Configuración

Todas las propiedades están en `src/main/resources/application.yml`.

### Variables a ajustar antes de ejecutar

| Propiedad | Valor por defecto | Descripción |
|---|---|---|
| `spring.r2dbc.url` | `r2dbc:postgresql://localhost:5432/db_asistente` | URL R2DBC de PostgreSQL |
| `DB_USERNAME` | `postgres` | Usuario de base de datos |
| `DB_PASSWORD` | — (obligatoria) | Contraseña de base de datos |
| `API_KEY` | — (obligatoria) | Key de acceso a la API |
| `spring.flyway.url` | `jdbc:postgresql://localhost:5432/db_asistente` | URL JDBC para Flyway |
| `spring.kafka.bootstrap-servers` | `localhost:9092` | Broker de Kafka |
| `spring.kafka.consumer.group-id` | `asistente-consumer-group` | Grupo de consumo Kafka |
| `spring.data.redis.host` | `localhost` | Servidor Redis para la vista de urgencias |
| `spring.data.redis.port` | `6379` | Puerto de Redis |
| `app.kafka.topics.triaje-eventos` | `triaje.eventos` | Topic que escucha (desde msv-triage) |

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
  -H "X-API-Key: $API_KEY" \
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

Decisiones: [ADR-001](../docs/adr/ADR-001-rag-con-gemini-y-spring-ai.md) (proveedor y modo degradado)
y [ADR-002](../docs/adr/ADR-002-vector-store-en-memoria.md) (vector store).

## Estado de urgencias en tiempo real

`GET /asistente/estado-urgencias` devuelve los pacientes activos agrupados por
nivel de triaje. Un paciente permanece activo salvo que su último evento tenga
estado `ALTA`.

```bash
curl -H "X-API-Key: $API_KEY" http://localhost:8082/asistente/estado-urgencias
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

## Ejecutar sin Docker

Se necesitan Java 17, Maven 3.9 y la infraestructura levantada. Lo más simple es usar la de Docker,
desde la raíz del repositorio y con el archivo `.env` completo:

```bash
docker compose up -d postgres redis zookeeper kafka
```

El servicio lee las credenciales de variables de entorno, que deben coincidir con las del `.env`:

```bash
export API_KEY=...  DB_PASSWORD=...  GEMINI_API_KEY=...
mvn spring-boot:run
```

En PowerShell: `$env:API_KEY="..."; $env:DB_PASSWORD="..."; $env:GEMINI_API_KEY="..."`. Flyway aplica las migraciones al arrancar.

Comprobar que está arriba:

```bash
curl http://localhost:8082/actuator/health
# {"status":"UP"}
```
