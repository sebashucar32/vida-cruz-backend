## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- Basate en la estructura de carpetas del msv_triage para hacer la implementación de la arquitectura hexagonal toda la logica de este archivo debe ir solo en el msv_asistente_clinico



Reglas de Negocio:
- RN-05: Anti-alucinación del asistente. Toda respuesta del asistente sobre contenido clínico
debe incluir al menos una fuente válida del corpus. Si la fuente no existe en el corpus, la respuesta es
inválida. Si no hay coincidencia relevante, la respuesta debe ser exclusivamente el aviso de "no existe
protocolo disponible", sin contenido clínico generado.



Objetivo:
Consulta con Rag: Parte A — Consulta con RAG: POST /asistente/consulta — cuerpo { "pregunta": "..." }
    - Respuesta: { "respuesta": "...", "fuentes": [ { "protocolo": "PROTO-XXX", "seccion":
      "..." } ] } .
    - Usar RAG (Retrieval-Augmented Generation) sobre el corpus de protocolos proporcionado
      (ver Datos de Referencia, se encuentra en el archivo pdf adjunto en esta carpeta de AGENTS). Toda respuesta debe cumplir la RN-05 (cita obligatoria, sin
      alucinaciones).
    - Si no hay protocolo relevante en el corpus, el asistente debe responder de forma    explícita que no existe un protocolo disponible para la pregunta y no debe generar contenido clínico.



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador
para que tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_asistente_clinico con los nuevos cambios que es el que deberia modificarse
en este caso.

