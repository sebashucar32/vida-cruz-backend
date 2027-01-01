# Guía de ejecución con Docker

Este documento explica cómo levantar toda la plataforma VidaCruz (infraestructura + microservicios) utilizando Docker Compose.

---

## Requisitos previos

| Herramienta | Versión mínima | Verificar con |
|---|---|---|
| Docker Desktop / Docker Engine | 24+ | `docker --version` |
| Docker Compose | 2.20+ | `docker compose version` |

> No se necesita Java, Maven, PostgreSQL ni Kafka instalados localmente. Docker proporciona los entornos necesarios para construir y ejecutar los servicios.

---

## Estructura de archivos Docker

```text
PruebaCeiba/
├── docker-compose.yml
├── docker/
│   └── postgres/
│       └── init-multiple-dbs.sh
├── msv_triage/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
└── msv_asistente_clinico/
    ├── Dockerfile
    ├── pom.xml
    └── src/
```

**Nota:** Ambos microservicios utilizan Docker Multi-stage Build. La primera etapa utiliza Maven 3.9.9 con Java 17 para compilar el proyecto y generar el JAR. La segunda utiliza Java 17 JRE para ejecutar la aplicación.

No es necesario incluir Maven Wrapper (`mvnw` y `.mvn`) porque Maven ya viene instalado en la imagen de construcción.

---

## Servicios incluidos

| Servicio | Imagen | Puerto host | Descripción |
|---|---|---|---|
| `postgres` | postgres:16-alpine | 5432 | Base de datos compartida (`db_triage` y `db_asistente`) |
| `redis` | redis:7-alpine | 6379 | Vista de urgencias del asistente clínico |
| `zookeeper` | confluentinc/cp-zookeeper:7.6.1 | — | Coordinador requerido por Kafka |
| `kafka` | confluentinc/cp-kafka:7.6.1 | 9092 | Broker de mensajería |
| `kafka-ui` | provectuslabs/kafka-ui:latest | 8090 | Consola web para inspeccionar topics |
| `msv-triage` | vidacruz/msv-triage:1.0.0 | 8081 | Microservicio de triage |
| `msv-asistente-clinico` | vidacruz/msv-asistente-clinico:1.0.0 | 8082 | Microservicio asistente clínico |

---

## Configurar el archivo `.env`

Copiar `.env.example` como `.env` y completar las tres variables:

| Variable | Obligatoria | Uso |
|---|---|---|
| `API_KEY` | Sí | La envían los clientes en la cabecera `X-API-Key` (mínimo 16 caracteres) |
| `DB_PASSWORD` | Sí | Contraseña de PostgreSQL |
| `GEMINI_API_KEY` | No | Key gratuita de [Google AI Studio](https://aistudio.google.com). Sin ella, `/asistente/consulta` responde 503 |

`.env` está en `.gitignore`: no debe subirse al repositorio.

### Cambiar la contraseña de una base de datos que ya existe

PostgreSQL solo usa `DB_PASSWORD` al crear el volumen. Si la base de datos ya existe, cambiarla antes
también dentro de PostgreSQL, con el mismo valor del `.env`:

```bash
docker exec -it vidacruz-postgres psql -U postgres -c "\password postgres"
```

---

## Levantar todo el entorno

Ejecutar desde la raíz del proyecto (`PruebaCeiba/`):

```bash
docker compose up --build
```

La opción `--build` construye las imágenes de los microservicios antes de arrancarlos.

El orden de inicio está configurado mediante `depends_on` y healthchecks. PostgreSQL y Kafka deben estar saludables antes de que los microservicios comiencen a arrancar.

Para ejecutar los servicios en segundo plano (modo detached):

```bash
docker compose up --build -d
```

---

## Verificar que todo está en funcionamiento

### Estado de los contenedores

```bash
docker compose ps
```

Los servicios deben aparecer en estado `running` o `healthy`, dependiendo de si tienen configurado un healthcheck y si ya lo superaron.

### Health checks de los microservicios

```bash
# msv-triage
curl http://localhost:8081/actuator/health

# msv-asistente-clinico
curl http://localhost:8082/actuator/health
```

Respuesta esperada:

```json
{
  "status": "UP"
}
```

### Kafka UI

Abrir en el navegador:

```text
http://localhost:8090
```

Desde ahí se pueden inspeccionar los topics, mensajes publicados y estado de los consumer groups.

Los topics `triaje.eventos`, `triaje.alertas` y `triaje.alertas.dlq` se crean automáticamente cuando Kafka recibe solicitudes de acceso a ellos, siempre que la configuración de auto-creación esté habilitada.

### Conexión directa a PostgreSQL

```bash
docker exec -it vidacruz-postgres psql -U postgres -d db_triage

docker exec -it vidacruz-postgres psql -U postgres -d db_asistente
```

---

## Seguir los logs

```bash
# Todos los servicios
docker compose logs -f

# Solo un servicio
docker compose logs -f msv-triage

docker compose logs -f msv-asistente-clinico

docker compose logs -f kafka
```

---

## Detener el entorno

Detener y eliminar los contenedores, conservando los volúmenes de datos:

```bash
docker compose down
```

Detener y eliminar también los volúmenes, borrando los datos persistidos de PostgreSQL y Kafka:

```bash
docker compose down -v
```

**Advertencia:** utilizar `down -v` elimina los datos almacenados en los volúmenes. No ejecutar si se desea conservar la información de las bases de datos.

---

## Reconstruir solo un microservicio

Si se modifica el código de un microservicio y se quiere recompilar sin reconstruir las imágenes de los demás servicios:

```bash
docker compose up --build -d msv-triage

docker compose up --build -d msv-asistente-clinico
```

Docker reutilizará las capas de construcción que no hayan cambiado y generará una nueva imagen cuando sea necesario.

---

## Topics de Kafka

| Topic | Productor | Consumidor |
|---|---|---|
| `triaje.eventos` | msv-triage | msv-asistente-clinico |
| `triaje.alertas` | msv-triage | Equipo médico (consumidor externo) |
| `triaje.alertas.dlq` | msv-triage | Respaldo de alertas no entregadas |

Los topics se crean automáticamente gracias a la configuración:

```yaml
KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
```

La creación se produce cuando un cliente solicita un topic inexistente al broker.

---

## Solución de problemas frecuentes

**Los microservicios se reinician en bucle al arrancar**

Puede ocurrir durante la inicialización de PostgreSQL y Kafka. Esperar a que los servicios de infraestructura estén saludables y revisar los logs:

```bash
docker compose logs -f
```

**`container vidacruz-kafka is unhealthy`**

Revisar la causa con `docker logs vidacruz-kafka --tail 50`. Si aparece `InconsistentClusterIdException`,
los datos de Kafka y ZooKeeper quedaron desincronizados. Se resuelve recreando solo esos volúmenes
(borra los mensajes de Kafka; PostgreSQL y Redis se conservan):

```bash
docker compose down
docker volume rm pruebaceiba_kafka_data pruebaceiba_zookeeper_data
docker compose up --build
```

**Error de compilación Maven durante la construcción de imágenes**

Los Dockerfile utilizan la imagen:

```dockerfile
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder
```

Maven ya está instalado dentro de esta imagen. No es necesario utilizar Maven Wrapper ni generar los archivos `mvnw` y `.mvn`.

Si aparece un error de dependencias, revisar el `pom.xml` correspondiente y comprobar la compilación del microservicio.

**Error de Flyway o dependencias PostgreSQL**

Los microservicios utilizan:

- `flyway-core` para las migraciones.
- PostgreSQL JDBC para la conexión de Flyway.
- `r2dbc-postgresql` para las operaciones reactivas de base de datos.

Las dependencias están gestionadas mediante Spring Boot 3.5.15.

Si se modifica la configuración de dependencias, reconstruir las imágenes:

```bash
docker compose build
```

**Puerto ya en uso**

Si algún puerto (5432, 6379, 9092, 8081, 8082 o 8090) está ocupado en el host, cambiar el mapeo en `docker-compose.yml`.

Ejemplo:

```yaml
ports:
  - "5433:5432"
```

El puerto de la izquierda corresponde al host y el de la derecha al contenedor.

**Reiniciar solo la infraestructura sin reconstruir imágenes**

```bash
docker compose up -d postgres redis zookeeper kafka kafka-ui
```
