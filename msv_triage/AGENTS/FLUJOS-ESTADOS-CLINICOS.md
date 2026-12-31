## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- En base al microservicio msv_triage modificar las clases existentes de ser necesario respetando las buenas practicas ya implementadas o crear nuevas clases y funcionalidades.



Reglas de Negocio:
- RN-04: Auditoría clínica. Todo cambio de estado o flag (registro, entrada a consulta,
escalamiento, alta) debe quedar registrado con: timestamp, id de paciente, estado anterior, estado
nuevo y tipo de evento. La auditoría no debe ser borrable a través de la API (no existe endpoint de
eliminación).



Objetivo:
Flujos de estados clinicos para el msv_triage 
  - Se Actualizar un estado por medio de un PATCH de la siguiente manera 
    PATCH /triage/pacientes/{id}/estado — cuerpo { "estado": "..." }
  - Estados: REGISTRADO , EN_CONSULTA , ALTA .
  - Transiciones válidas: REGISTRADO → EN_CONSULTA , REGISTRADO → ALTA (alta directa),
    EN_CONSULTA → ALTA .
  - Transición inválida (ej. ALTA → EN_CONSULTA ) → respuesta 409 con mensaje descriptivo.
  - Cada transición válida debe: registrar entrada de auditoría (RN-04) y publicar el evento
    correspondiente en triaje.eventos ( paciente_en_consulta o paciente_alta ).
  - GET /triage/pacientes/{id} → datos completos del paciente, estado actual, flags (ej. escalado)
    y tiempo en el estado actual.



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador que se 
tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_triage con los nuevos cambios que es el unio que deberia modificarse
en este caso, separar muy bien las funcionalidades en la explicación de este documento por ejemplo el requerimiento 1
registro de pacientes separarlo en la explicación con este que es el de la actualización del Estado.

