# msv-asistente-clinico

Microservicio de **Asistente Clínico** del sistema VidaCruz. Recibe los eventos de triage clasificados por `msv-triage` y gestiona la atención clínica del paciente: seguimiento de síntomas, registro de intervenciones y soporte a decisiones médicas.

---

## ¿Qué hace este microservicio?

| Responsabilidad | Descripción |
|---|---|
| Recepción de eventos de triage | Consume `triage.events` publicados por `msv-triage` vía Kafka |
| Gestión de atención clínica | Registra intervenciones y seguimiento del estado del paciente |
| Soporte a decisiones | Provee información clínica consolidada al personal médico |
| Publicación de comandos | Publica en `asistente.commands` para notificar a `msv-triage` sobre cambios de estado |

---

## Stack tecnológico

| Tecnología | Versión | Rol |
|---|---|---|
| Java | 17 | Lenguaje base |
| Spring Boot | 3.2.5 | Framework principal |
| Spring WebFlux | 3.2.5 | API REST reactiva (non-blocking) |
| Reactor Kafka | latest | Productor/consumidor Kafka reactivo |
| Spring Data R2DBC | 3.2.5 | Persistencia reactiva en PostgreSQL |
| PostgreSQL | 15+ | Base de datos relacional |
| Flyway | incluido en Boot | Migraciones de base de datos |
| Lombok | incluido en Boot | Reducción de boilerplate |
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
| `app.kafka.topics.triage-events` | `triage.events` | Topic que escucha (desde msv-triage) |
| `app.kafka.topics.asistente-commands` | `asistente.commands` | Topic donde publica respuestas |

> **Nota sobre `auto-offset-reset: earliest`:** el consumidor arranca leyendo desde el mensaje más antiguo disponible. Esto garantiza que ningún evento de triage se pierda si el servicio estuvo caído.

---

## Requisitos previos

- **Java 17** instalado (`java -version`)
- **Maven 3.9+** instalado (`mvn -version`)
- **PostgreSQL 15+** corriendo localmente con la base de datos `db_asistente` creada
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
msv-triage  ──[triage.events]──►  msv-asistente-clinico
            ◄─[asistente.commands]─
```

- `triage.events`: este servicio **escucha** aquí los pacientes clasificados por triage.
- `asistente.commands`: este servicio **publica** aquí para informar a triage sobre el estado de la atención clínica.

---

## Orden de arranque recomendado

1. PostgreSQL
2. Kafka
3. `msv-triage` (puerto 8081)
4. `msv-asistente-clinico` (puerto 8082)
