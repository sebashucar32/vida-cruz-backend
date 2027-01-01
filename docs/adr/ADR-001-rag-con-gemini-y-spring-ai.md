# ADR-001: RAG con Gemini y Spring AI, con validación propia y modo degradado

- **Estado:** aceptado
- **Fecha:** 2027-01-01

## Contexto

El asistente debe responder en lenguaje natural solo con los protocolos del corpus, citando la
fuente (RN-05), y tolerar la caída del proveedor de IA. El presupuesto de la prueba es cero.

## Decisión

1. **Gemini por su plan gratuito**, que no pide tarjeta e incluye chat y embeddings con una sola key.
2. **Spring AI 1.1.x** como abstracción. El código depende de `ChatModel` y `EmbeddingModel`, no de
   clases de Gemini: cambiar de proveedor es cambiar el starter y las propiedades.
3. **No confiar en el prompt para RN-05.** El caso de uso valida cada respuesta: fuentes que existan
   entre las secciones entregadas y cifras presentes en ellas.
4. **Modo degradado: 503 explícito.** Un circuit breaker de Resilience4j evita insistir cuando el
   proveedor falla o se agota la cuota.

## Alternativas

- **Groq:** rápido y gratuito, pero con menos peticiones diarias y sin embeddings en su plan gratuito.
- **Ollama local:** sin cuotas y sin enviar datos fuera, pero exige descargar modelos de varios GB y
  una máquina mayor en Azure.
- **Responder con el texto del protocolo cuando el LLM cae:** se descartó porque el enunciado pide un
  503 explícito y porque la búsqueda también depende del proveedor.

## Consecuencias

- Spring AI 1.1 exige Spring Boot 3.4/3.5: el asistente pasa de 3.2.5 a 3.5.15. `msv-triage` no cambia.
- En el plan gratuito Google puede usar el contenido enviado para mejorar sus productos. Es aceptable
  con el corpus y preguntas de prueba; **con datos de pacientes hace falta un plan de pago**.
- El cliente de Spring AI es bloqueante: se ejecuta en `boundedElastic`, fuera del event loop.
- La validación es conservadora: ante la duda responde que no hay protocolo o devuelve el texto literal.
