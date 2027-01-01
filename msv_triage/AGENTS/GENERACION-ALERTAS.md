## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia

Estructura:
- En base al microservicio msv_triage modificar las clases existentes de ser necesario respetando las buenas practicas ya implementadas o crear nuevas clases y funcionalidades.

Objetivo: Alertas de escalamiento al equipo médico
    - El sistema debe alertar al equipo médico cuando un paciente es escalado.
    - El canal, el formato y la tecnología no están especificados. Debes decidir, implementar y
      documentar tu elección con su justificación (en el README o en un ADR).
      Este requerimiento está deliberadamente abierto. Tu decisión, tus supuestos y cómo los
      documentes forman parte de la evaluación (autonomía, ownership y tolerancia a la ambigüedad).
    - Ten muy en cuenta en este proyecto el uso de la resiliencia 

Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador que se tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_triage con los nuevos cambios que es el que deberia modificarse en este caso.
