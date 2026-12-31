## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- Crear un modelo llamado 'Paciente' se crea en el dominio carpeta model
- El 'Paciente' tendra la siguientes atributos para su Clase nombre completo, edad, frecuencia cardíaca (bpm), 
presión sistólica (mmHg), presión diastólica (mmHg), SpO2 (%), temperatura (°C), dolor (0-10), GCS (3-15),
dolor (texto).
- Crear el caso de uso que ira relacionado a la logica del negocio del Paciente llamado 'PacienteUseCase'
- Crear la logica en el kafka la idea es usar esta tecnologia para el manejo de los eventos



Validaciones de Datos:
- Frecuencia cardíaca
  - Rango válido: 20 – 250 bpm
- Presión sistólica
  - Rango válido: 60 – 260 mmHg
- Presión diastólica
  - Rango válido: 30 – 160 mmHg, y siempre menor que la sistólica
- SpO2
  - Rango válido: 70 – 100 %
- Temperatura
  - Rango válido: 34.0 – 42.0 °C
- Dolor
  - Rango válido: 0 – 10
- GCS
  - Rango válido: 3 – 15
- Edad
  - Rango válido: 0 – 120 años
- Nombre
  - Rango válido: 3 – 100 caracteres



Reglas de Negocio:
- RN-01: Clasificación por nivel de triaje. Evaluar las condiciones en el orden indicado; el
primer nivel que se cumpla determina la clasificación. Si varias condiciones de distintos niveles se
cumplen, rige el nivel de mayor gravedad.
Nivel         Nombre            Condiciones (cualquiera)
1             CRITICO           FC < 40 o FC > 120, o SpO2 < 90, o P. sistólica < 90, o GCS ≤ 8
2             URGENTE           90 ≤ SpO2 ≤ 93, o 90 ≤ P. sistólica ≤ 100, o Temperatura ≥ 38.5, o 9 ≤ GCS ≤ 13
3             URGENTE_2         90 ≤ FC ≤ 120, o 38.0 ≤ Temperatura < 38.5, o Dolor ≥ 7
4             NO_URGENTE        No cumple ninguna condición de los niveles 1-3
5             NO_URGENTE_2      Clasifica como nivel 4 y la queja principal pertenece a la lista de quejas
administrativas (ver Datos de Referencia)

- RN-02: SLA por nivel (tiempo máximo desde el registro hasta entrar a consulta, y momento del
escalamiento):
Nivel                 SLA (minutos)
CRITICO               5
URGENTE               10
URGENTE_2             30
NO_URGENTE            60
NO_URGENTE_2          120



Objetivo:
Registrar pacientes para el msv_triage 
    - Registro del paciente como metodo post que tendra la siguiente ruta /triage/pacientes hacer el cuerpo del body teniendo en cuenta la especificación de los atributos mencionados en el modelo 'Paciente'
    - Validar los rangos de datos (Validaciones de Datos). Valor fuera de rango → respuesta
      400 con mensaje claro indicando el campo inválido.
    - Clasificar automáticamente al paciente según la RN-01.
    - La respuesta debe incluir: id , nivel clasificado, slaMinutos según RN-02, estado: "REGISTRADO" y fechaRegistro (ISO 8601).
    - Publicar el evento paciente_registrado en el topic Kafka triaje.eventos



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador que se 
tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_triage con los nuevos cambios que es el unio que deberia modificarse
en este caso.

