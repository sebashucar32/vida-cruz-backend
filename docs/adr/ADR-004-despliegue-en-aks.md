# ADR-004: despliegue en AKS con la infraestructura dentro del clúster

- **Estado:** aceptado
- **Fecha:** 2027-01-01

## Contexto

Hay que publicar el sistema en Azure con manifests de Kubernetes, dentro del crédito de una cuenta gratuita.
Además de los dos servicios hacen falta PostgreSQL, Redis y Kafka.

## Decisión

1. **AKS con un nodo** (2 vCPU, 8 GB) y el plano de control gratuito. Los mismos manifests funcionan en
   cualquier Kubernetes, también en local.
2. **PostgreSQL, Redis y Kafka como StatefulSet** con disco propio y sin exposición pública.
3. **Una sola entrada pública con HTTPS** (Caddy), que enruta por prefijo y gestiona el certificado. La API
   key nunca viaja en claro.
4. **Secretos creados desde el `.env`** con `kubectl`, fuera del repositorio.

## Alternativas

- **Azure Container Apps:** menos operación y escala a cero, pero no usa `Deployment` ni `Service`, y Kafka
  con estado encaja mal.
- **Servicios gestionados** (Azure Database for PostgreSQL, Azure Cache for Redis, Event Hubs): es lo indicado
  en producción, con copias de seguridad y alta disponibilidad; para esta prueba multiplica el coste. El cambio
  son variables de entorno, más autenticación SASL si se pasa a Event Hubs.

## Consecuencias

- **No hay alta disponibilidad:** si cae el nodo, cae el servicio. Tampoco hay copias de seguridad.
- Los servicios soportan varias réplicas (el escalamiento es idempotente en base de datos), pero el nodo solo
  da para una de cada.
- Kafka usa KRaft, sin ZooKeeper, para ahorrar memoria; en Docker Compose se mantiene ZooKeeper.
- Los `Secret` de Kubernetes no sustituyen a un gestor como Azure Key Vault, recomendable en producción.
