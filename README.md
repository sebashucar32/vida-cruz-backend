# VidaCruz — Triaje digital y asistente clínico

Backend reactivo para salas de urgencias: clasifica pacientes con reglas clínicas objetivas, escala
automáticamente a los que superan su tiempo de espera y responde consultas sobre los protocolos internos
con IA, citando siempre la fuente.

| Servicio | Puerto | Responsabilidad |
|---|---|---|
| [`msv-triage`](msv_triage/README.md) | 8081 | Registro, clasificación, estados, SLA, auditoría, alertas y reporte |
| [`msv-asistente-clinico`](msv_asistente_clinico/README.md) | 8082 | Consulta de protocolos con RAG y estado de la urgencia en tiempo real |

**Desplegado en Azure:** <https://vidacruz-31146.centralus.cloudapp.azure.com>. Usa las mismas rutas que en
local, en una sola dirección, y exige la cabecera `X-API-Key`; la key se entrega al evaluador por separado.

## Ejecutar en local

Requisitos: Docker con Docker Compose 2.20 o superior. No hace falta Java ni Maven.

**1. Crear el archivo `.env`** a partir de `.env.example` y completar las tres variables:

| Variable | Obligatoria | Qué es |
|---|---|---|
| `API_KEY` | Sí | Key que envían los clientes en `X-API-Key`. Elegir una de 16 caracteres o más |
| `DB_PASSWORD` | Sí | Contraseña de PostgreSQL. Elegir una con letras y números |
| `GEMINI_API_KEY` | No | Key gratuita de [Google AI Studio](https://aistudio.google.com). Sin ella todo funciona salvo `/asistente/consulta`, que responde 503 |

**2. Levantar todo:**

```bash
docker compose up --build
```

Está listo cuando `docker compose ps` muestra los dos microservicios en `healthy`. Más detalles y solución de
problemas en la [guía de Docker](DOCKER-GUIDE.md).

## Probarlo

Registrar un paciente (ejemplo E1 del enunciado):

```bash
curl -X POST http://localhost:8081/triage/pacientes \
  -H "X-API-Key: $API_KEY" -H "Content-Type: application/json" \
  -d '{"nombreCompleto":"Paciente E1","edad":50,"frecuenciaCardiaca":130,"presionSistolica":180,
       "presionDiastolica":110,"spO2":97,"temperatura":36.8,"dolor":8,"gcs":15,
       "quejaPrincipal":"Dolor torácico"}'
```

Responde `201` con `"nivelTriage": "CRITICO"`. A los 5 minutos sin entrar a consulta queda escalado.

Consultar un protocolo:

```bash
curl -X POST http://localhost:8082/asistente/consulta \
  -H "X-API-Key: $API_KEY" -H "Content-Type: application/json" \
  -d '{"pregunta":"¿Cuándo se administra el primer antibiótico en sepsis?"}'
```

### Endpoints

Todos exigen la cabecera `X-API-Key`, salvo `/actuator/health`.

| Método y ruta | Puerto | Descripción |
|---|---|---|
| `POST /triage/pacientes` | 8081 | Registra y clasifica (RF-01) |
| `GET /triage/pacientes/{id}` | 8081 | Datos, estado, flag de escalado y tiempo en el estado (RF-02) |
| `PATCH /triage/pacientes/{id}/estado` | 8081 | Cambia el estado: `EN_CONSULTA` o `ALTA` (RF-02) |
| `GET /triage/reportes/operacion?desde=&hasta=` | 8081 | Reporte por hora con promedio y p95 de espera (RF-05) |
| `POST /asistente/consulta` | 8082 | Pregunta en lenguaje natural sobre los protocolos (RF-04 A) |
| `GET /asistente/estado-urgencias` | 8082 | Pacientes activos por nivel (RF-04 B) |
| `GET /actuator/health/liveness` y `/readiness` | ambos | Probes |
| `GET /actuator/prometheus` | ambos | Métricas |

Kafka UI, para ver los mensajes: <http://localhost:8090>.

## Arquitectura

```mermaid
flowchart LR
    enfermeria([Enfermería])
    medico([Médico])
    equipo([Equipo médico<br/>consumidor externo])

    subgraph triage["msv-triage :8081"]
        apiT[API de triaje y reporte]
        sla[Monitor de SLA]
    end

    subgraph asistente["msv-asistente-clinico :8082"]
        rag[Consulta con RAG]
        vista[Estado de urgencias]
    end

    pg[(PostgreSQL<br/>pacientes y auditoría)]
    kafka{{Kafka}}
    redis[(Redis<br/>vista de urgencias)]
    gemini[Gemini<br/>chat y embeddings]

    enfermeria --> apiT
    medico --> rag
    medico --> vista
    apiT --> pg
    sla --> pg
    apiT -- triaje.eventos --> kafka
    sla -- triaje.eventos --> kafka
    sla -- triaje.alertas --> kafka
    kafka -- triaje.eventos --> vista
    kafka -- triaje.alertas --> equipo
    vista --> redis
    rag -- circuit breaker --> gemini
```

**Dos servicios independientes.** Triage es crítico y no llama nunca al asistente: se comunican solo por
Kafka. Si Gemini o el asistente caen, el triaje sigue igual.

**Arquitectura hexagonal** en ambos: el dominio define puertos, y HTTP, Kafka, PostgreSQL, Redis y Gemini
son adaptadores. Así el LLM se simula en los tests y cambiar de proveedor no toca las reglas de negocio.

**Reactivo de extremo a extremo:** WebFlux, R2DBC, Reactor Kafka y Redis reactivo. Lo único bloqueante
—el cliente de Spring AI— corre en `boundedElastic`, fuera del event loop.

### Eventos

JSON en el topic `triaje.eventos`, con el id del paciente como clave para conservar su orden:

```json
{
  "evento": "paciente_registrado",
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "nivelTriage": "CRITICO",
  "slaMinutos": 5,
  "estado": "REGISTRADO",
  "escalado": false,
  "fechaRegistro": "2026-12-31T10:15:00Z"
}
```

`evento` puede ser `paciente_registrado`, `paciente_en_consulta`, `paciente_escalado` o `paciente_alta`. Cada
mensaje lleva la cabecera `X-Correlation-Id`. Las alertas van a `triaje.alertas`, con
`triaje.alertas.dlq` de respaldo ([formato](msv_triage/README.md#alertas-de-escalamiento-médico)).

## Decisiones clave

| Decisión | Por qué | Detalle |
|---|---|---|
| Gemini con Spring AI | Plan gratuito con chat y embeddings; el código depende de interfaces de Spring AI | [ADR-001](docs/adr/ADR-001-rag-con-gemini-y-spring-ai.md) |
| Validar la respuesta del LLM en código | Un prompt no garantiza la RN-05: se descartan citas inexistentes y cifras sin respaldo | [ADR-001](docs/adr/ADR-001-rag-con-gemini-y-spring-ai.md) |
| 503 explícito si falla el LLM | Mejor no responder que inventar; un circuit breaker evita insistir | [ADR-001](docs/adr/ADR-001-rag-con-gemini-y-spring-ai.md) |
| Vector store en memoria | 7 secciones que no cambian en ejecución no justifican más infraestructura | [ADR-002](docs/adr/ADR-002-vector-store-en-memoria.md) |
| API key en vez de JWT | Los clientes son sistemas; no hay usuarios ni roles definidos | [ADR-003](docs/adr/ADR-003-autenticacion-por-api-key.md) |
| Alertas por Kafka (RF-06) | Permite conectar luego correo, mensajería o un sistema hospitalario sin tocar triage | [README de triage](msv_triage/README.md#alertas-de-escalamiento-médico) |
| AKS con una sola entrada HTTPS | Manifests estándar y coste dentro del crédito gratuito | [ADR-004](docs/adr/ADR-004-despliegue-en-aks.md) |
| Escalamiento con `UPDATE` condicional | Garantiza la RN-03 aunque haya varias réplicas | [README de triage](msv_triage/README.md#rn-03-idempotencia-del-escalamiento) |

### Supuestos

- La queja administrativa (nivel 5) debe coincidir completa con la lista, sin distinguir tildes ni mayúsculas.
- El reporte agrupa por hora en UTC e incluye `desde`, pero no `hasta`. Si nadie entró a consulta en una hora,
  el promedio y el p95 son 0.
- El escalamiento se evalúa cada 60 segundos, así que puede ocurrir hasta un minuto después del SLA.

## Despliegue en Azure

Los manifests están en [`k8s/`](k8s): `base` contiene la plataforma y `azure` añade la entrada HTTPS y las
imágenes del registro. Pasos completos en la [guía de despliegue](docs/DESPLIEGUE-AZURE.md).

```bash
curl -H "X-API-Key: $API_KEY" https://vidacruz-31146.centralus.cloudapp.azure.com/asistente/estado-urgencias
```

Por seguridad, `/actuator` no es accesible desde internet: los probes y las métricas quedan dentro del clúster.

## Tecnologías

Java 17 · Spring Boot 3.5 · Spring WebFlux · Project Reactor · Reactor Kafka · R2DBC y Flyway ·
PostgreSQL 16 · Redis 7 · Spring AI 1.1 · Resilience4j · Micrometer · Docker ·
Kubernetes (AKS)

## Tests

Con Java 17 y Maven 3.9, dentro de `msv_triage` o de `msv_asistente_clinico`:

| Comando | Qué ejecuta | Necesita Docker |
|---|---|---|
| `mvn test` | Unitarios | No |
| `mvn verify` | Unitarios y de integración | Sí |

**Unitarios:** casos E1-E6, transiciones válidas e inválidas, idempotencia del escalamiento, citas del RAG, el
caso sin protocolo, respuestas del LLM incorrectas a propósito, circuit breaker y autenticación.

**De integración**, con Testcontainers y PostgreSQL, Kafka y Redis reales:

- Triage: registro con auditoría y evento, flujo de estados, escalamiento único con rondas simultáneas,
  atomicidad de la transacción y cálculo del reporte en SQL.
- Asistente: reconstrucción del estado desde Kafka con mensajes duplicados e inválidos, consulta con cita, caso
  sin protocolo y modo degradado.

Ninguno usa la red ni la key de Gemini: el LLM y los embeddings se simulan.

Sin Java ni Maven instalados, se pueden ejecutar con Docker Desktop desde la raíz (cambiar la carpeta para el otro
servicio):

```bash
docker run --rm -v "${PWD}:/app" -v vidacruz-m2:/root/.m2 -v //var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal -w /app/msv_triage \
  maven:3.9.9-eclipse-temurin-17 mvn -B verify
```

## Limitaciones conocidas

- **Publicación en Kafka:** el evento se envía después de confirmar la transacción. Si Kafka falla justo
  entonces, el paciente queda guardado pero el evento se pierde; la solución sería un patrón outbox.
- **Alertas:** se publican en `triaje.alertas`, pero no se incluye un consumidor que notifique a personas.
- **Auditoría:** registra qué cambió y cuándo, no quién, porque la API key no identifica usuarios.
- **Plan gratuito de Gemini:** Google puede usar el contenido enviado. Con datos reales haría falta uno de pago.

## Estructura

```
├── docker-compose.yml          Toda la plataforma
├── .env.example                Variables necesarias
├── DOCKER-GUIDE.md             Guía de ejecución y problemas frecuentes
├── docs/                       Guía de despliegue en Azure y decisiones (adr/)
├── k8s/                        Manifests de Kubernetes
├── msv_triage/                 Servicio de triaje
└── msv_asistente_clinico/      Servicio de asistente clínico
```
