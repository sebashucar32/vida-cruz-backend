## AGENTS

Rol del agente:
Desarrollador web experto con aproximadamente 6 años de experiencia



Estructura:
- En base al microservicio msv_triage modificar las clases existentes de ser necesario respetando las buenas practicas ya implementadas o crear nuevas clases y funcionalidades.



Objetivo:
Reporte de operación GET /triage/reportes/operacion?desde=...&hasta=... (rango de fechas ISO 8601)
    - Agrupado por hora, debe devolver: total de pacientes registrados, conteo por nivel de 
      triaje, tiempo promedio de espera (registro → primera entrada a consulta, en minutos) y percentil 95 (p95) de ese tiempo.
    - La implementación debe usar SQL avanzado (window functions con OVER , RANK 
      / ROW_NUMBER , agregados con filtros, subconsultas correlacionadas o equivalente) — no está permitido iterar en memoria sobre todos los registros para calcular agregados.



Recomendaciones:
- Respetar las buenas practicas de arquitectura hexagonal usando codigo limpio
- manejar muy bien la separacion entre el kafka y los servicios relacionados al controlador que se tenga una buena comunicación y muy entendible
- Modificar el README.md del microservicio msv_triage con los nuevos cambios que es el que deberia modificarse en este caso.
- importante que la consulta SQL avanzada este como un archivo .sql en la estructura del proyecto continuando respetando la arquitectura hexagonal se hara su revisión de como queda la consulta.
- por ultimo hacer pruebas unitarias de las implementaciones creadas.
