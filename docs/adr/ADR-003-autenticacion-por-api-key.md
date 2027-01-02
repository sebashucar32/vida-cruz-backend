# ADR-003: autenticación por API key

- **Estado:** aceptado
- **Fecha:** 2027-01-01

## Contexto

El enunciado pide autenticación básica en los endpoints, con JWT o API key. Los consumidores son otros
sistemas del hospital: no hay frontend, usuarios ni roles definidos.

## Decisión

Una API key en la cabecera `X-API-Key`, comprobada por un `WebFilter` en cada servicio.

- Se protege todo por defecto; la única excepción es `/actuator/health`, para los probes.
- La key llega por variable de entorno y el servicio no arranca sin ella.
- Se compara en tiempo constante.

## Alternativas

- **JWT:** aporta identidad, roles y caducidad, pero exige un emisor de tokens que hoy no existe.
- **Spring Security:** es la opción natural si se pasa a JWT; para una sola key añade configuración sin
  más protección.

## Consecuencias

- No identifica a la persona: la auditoría registra qué cambió, no quién. Si se exige, hay que migrar a JWT.
- Rotar la key requiere reiniciar los servicios.
- La key viaja en cada petición: fuera de local es obligatorio HTTPS (ver ADR-004).
- Kafka y Redis siguen sin autenticación; en local son accesibles desde el equipo y en Azure deben quedar
  en red privada o con credenciales.
