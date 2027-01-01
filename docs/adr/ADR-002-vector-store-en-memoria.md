# ADR-002: vector store en memoria

- **Estado:** aceptado
- **Fecha:** 2027-01-01

## Contexto

El RAG necesita buscar por similitud en el corpus: hoy 7 secciones de 3 protocolos, que cambian con
cada versión del servicio y no en ejecución.

## Decisión

Usar `SimpleVectorStore` de Spring AI, en memoria. El índice se construye en la primera consulta,
no al arrancar, para que el servicio levante aunque Gemini esté caído.

## Alternativas

- **pgvector:** persistente y escalable, pero añade una extensión a PostgreSQL y una migración para
  guardar 7 vectores.
- **Redis con búsqueda vectorial:** exige una imagen de Redis con ese módulo.

## Consecuencias

- Sin infraestructura adicional ni sincronización entre el corpus y el índice.
- Cada réplica calcula sus vectores en su primera consulta (una llamada por sección), que será más lenta.
- La búsqueda recorre todos los vectores. Con miles de secciones, o protocolos editables en
  ejecución, conviene pasar a pgvector; el cambio se limita a `ProtocoloVectorStoreAdapter`.
