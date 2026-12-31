## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- En base al microservicio msv_triage modificar las clases existentes de ser necesario respetando las buenas practicas ya implementadas o crear nuevas clases y funcionalidades.



Reglas de Negocio:
- RN-02: SLA por nivel (tiempo máximo desde el registro hasta entrar a consulta, y momento del
escalamiento):
Nivel                 SLA (minutos)
CRITICO               5
URGENTE               10
URGENTE_2             30
NO_URGENTE            60
NO_URGENTE_2          120

- RN-03: Idempotencia del escalamiento. Un paciente puede ser escalado una única vez (el
segundo intento no publica otro evento ni duplica auditoría). Un paciente en estado EN_CONSULTA o
ALTA nunca debe ser escalado.



Objetivo:
Monitoreo de SLA y escalamiento automático
    - Un proceso de fondo (scheduler: puede hacer una evaluación periodica cada minuto para revisar su estado) debe evaluar periódicamente a los pacientes activos (estado REGISTRADO).
    - Si un paciente superó su SLA (RN-02) sin haber entrado a consulta: marcarlo como ESCALADO (flag persistente), publicar el 
      evento paciente_escalado en triaje.eventos y registrar auditoría.
    - Cumplir la RN-03 (idempotencia del escalamiento).
    - El intervalo de evaluación y los SLA deben ser configurables (propiedades de aplicación) para
      permitir probar el escalamiento sin esperar decenas de minutos.
    - Realizar pruebas unitarias para los casos de uso y la infraestructura.



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador que se 
tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_triage con los nuevos cambios que es el unio que deberia modificarse
en este caso.
- Revisar el caso de uso del registro al parecer cuando se registra un paciente se esta guardando en db con la fecha del día despues
y no con la del día del registro eso es un error.
