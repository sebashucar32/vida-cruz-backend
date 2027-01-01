## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- Basate en la estructura de carpetas del msv_triage para hacer la implementación de la arquitectura hexagonal toda la logica de este archivo debe ir solo en el msv_asistente_clinico



Objetivo:
Estado de la urgencia en tiempo real: GET /asistente/estado-urgencias
    - Devuelve la cantidad de pacientes activos (todos los que no estén en ALTA ) por          
      nivel de triaje.
    - El asistente debe reconstruir este estado consumiendo el topic triaje.eventos (no
      haciendo llamadas a la API de triaje), persistiendo la vista en Redis o en una base NoSQL a tu elección.



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador
para que tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_asistente_clinico con los nuevos cambios que es el que deberia modificarse en caso de que existan comunicaciones entre ambos microservicios y
se requiere documentar puedes hacerlo sin problemas.

