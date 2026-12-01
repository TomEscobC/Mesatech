# MesaTech Cloud - Plataforma Cloud-Native de Soporte Técnico

Solución full stack desarrollada para dar cumplimiento al **100% de los requerimientos** del caso de negocio **MesaTech Cloud**, integrando React, Microsoft Entra ID (Azure AD), AWS API Gateway, Backend for Frontend (BFF) y microservicios desacoplados con Spring Boot y MySQL sobre Amazon EC2 / Amazon RDS.

---

## EP3 · Seguimiento operativo con Apache Kafka (versión vigente)

Extiende la EP2 (3 EC2, 2 RDS, RabbitMQ) con tres flujos Kafka simultáneos de tres particiones cada uno. El flujo de categorías con RabbitMQ sigue operativo.

| Hecho de negocio | Tópico | Key | Productor | Consumidor (grupo) | Resultado en RDS propietario |
|---|---|---|---|---|---|
| Se crea una solicitud | `solicitudes.creadas` | id de la solicitud | ms-solicitudes | `mesatech-solicitudes-creadas` | `seguimiento_creacion` (ATENCION_PREFERENTE / ATENCION_NORMAL) |
| Cambia el estado | `solicitudes.estados` | id de la solicitud | ms-solicitudes | `mesatech-solicitudes-estados` | `seguimiento_estado` (SALE_DE_ATENCION / CONTINUA_EN_SEGUIMIENTO) |
| Cambia el nombre de una prioridad | `catalogo.prioridades` | id de la prioridad | ms-catalogo | `mesatech-catalogo-prioridades` | `revision_prioridad` (REQUIERE_REVISION / CORRECCION_FORMATO) |
| Eventos rechazados | `mesatech.errores` | la del evento | ambos | revisión manual | (solo el tópico) |

**Contrato del evento:** JSON con `eventId` (UUID), `tipoEvento`, la entidad (`solicitudId` o `prioridadId`), los datos de la decisión y `fechaOperacion` (ISO-8601 UTC). Los DTO validados están en `mesatech-solicitudes/.../kafka/dto` y `mesatech-catalogo/.../kafka/dto`; ejemplos válido e inválido por tópico en `infrastructure/kafka/ejemplos/`.

**Versiones:** Spring Boot 3.2.4, Java 21, spring-kafka (gestionado por Boot), Confluent Platform 7.9.0 (Kafka + ZooKeeper), Kafka UI v0.7.2, RabbitMQ 4.0.9, MySQL 8.4 (RDS), Ubuntu 24.04, Docker 29 / Compose v5, Node 18+ para el frontend.

**Tablas:** se crean solas al arrancar cada servicio (`spring.jpa.hibernate.ddl-auto=update`); no hay scripts SQL adicionales para la EP3.

### Despliegue
1. `infrastructure/aws/crear-recursos.sh` (CloudShell): security groups (incluye 9092 y 8080 de Kafka), 2 RDS y 3 EC2. Luego `crear-api-gateway.sh`.
2. EC2-C: copiar `infrastructure/rabbitmq` y `infrastructure/kafka`; en cada carpeta `cp .env.example .env` (completar contraseña y `KAFKA_ADVERTISED_HOST` = IP **privada** de EC2-C), `docker compose up -d` y, para Kafka, `./crear-topicos.sh`.
3. EC2-A y EC2-B: `infrastructure/ec2/setup-java.sh`; `mvn -DskipTests package` en cada módulo; `sudo ./install-service.sh <nombre> <jar> <puerto>`.
4. Variables nuevas en `/etc/mesatech/{catalogo,solicitudes}.env` (ver `.env.example` de cada servicio): `KAFKA_BOOTSTRAP=<IP privada EC2-C>:9092`, `KAFKA_CONCURRENCY` (3), `KAFKA_DELAY_*_MS` (0 salvo en la prueba de lag) y `OPERACION_LOG_FILE`.

### Arranque, detención y recuperación
- Arranque: las aplicaciones (systemd) y los contenedores (`restart: unless-stopped`) vuelven solos al encender las EC2.
- Detención: `sudo systemctl stop mesatech-solicitudes` (EC2-B) y `mesatech-catalogo mesatech-bff` (EC2-A); `docker compose stop` en `~/kafka` y `~/rabbitmq` (EC2-C).
- Orden de recuperación: RDS → EC2-C (RabbitMQ y Kafka) → EC2-B → EC2-A. Comprobar con `bash scripts/ep3/verificar-todo.sh`.
- Si cambia la IP pública de B o C o la IP administrativa: actualizar `scripts/ep3/entorno.sh` y las reglas de los security groups.

### Pruebas y evidencias (`scripts/ep3/`)
`verificar-todo.sh`, `topologia.sh`, `flujos.sh creadas|estados|prioridades`, `validacion.sh <tópico>`, `lag.sh incidente <concurrencia> <N> <base> <demora_ms>`, `lag-sesgado.sh`, `buscar-evento.sh <eventId>` y `exportar-log.sh`. El log de una ejecución real está en `docs/ep3/operacion.jsonl`. Los secretos (`~/.mesatech_secrets`) y las claves `.pem` no se versionan.

---

## Estructura del Repositorio

```
c:\WORKSPACE\Mesatech\
├── database/                          # Scripts de Persistencia Relacional MySQL
│   ├── 01_schema_solicitudes.sql      # DDL para base de datos de Solicitudes
│   ├── 02_schema_catalogo.sql         # DDL para base de datos de Catálogo
│   └── 03_seed_data.sql               # Semillas iniciales (Categorías, Prioridades, Tickets)
│
├── infrastructure/                    # Configuraciones de Infraestructura Cloud
│   ├── api-gateway/                   # AWS API Gateway (HTTP API + JWT Authorizer)
│   │   ├── aws-api-gateway-config.md  # Guía de configuración en AWS y comandos CLI
│   │   └── openapi-http-api.yaml      # Especificación OpenAPI 3.0 con extensiones AWS
│   ├── ec2/                           # Amazon EC2
│   │   ├── docker-compose.yml         # Orquestación multi-contenedor para EC2
│   │   └── setup-ec2.sh               # Script de aprovisionamiento de instancia
│   └── entra-id/                      # Microsoft Entra ID (Azure AD)
│       ├── api-cloud-native-manifest.json # Manifiesto para API con Roles y Scopes v2.0
│       ├── spa-react-manifest.json    # Manifiesto para SPA React con Redirect URIs
│       └── azure-entra-id-guide.md    # Guía detallada paso a paso de configuración
│
├── mesatech-bff/                      # Microservicio BFF (Puerto 8080)
│   ├── src/main/java/com/mesatech/bff/
│   │   ├── config/                    # SecurityConfig, JwtRoleConverter (RBAC)
│   │   ├── client/                    # SolicitudesClient, CatalogoClient (RestClient)
│   │   └── controller/                # Enrutadores /v1/solicitudes, /v2/solicitudes, /v1/catalogo
│   └── pom.xml
│
├── mesatech-solicitudes/              # Microservicio 1: Solicitudes (Puerto 8081)
│   ├── src/main/java/com/mesatech/solicitudes/
│   │   ├── model/                     # Solicitud, HistorialTransicion, EstadoSolicitud
│   │   ├── service/                   # Máquina de estados y regla crítica de RESUELTA
│   │   └── controller/                # SolicitudV1Controller y SolicitudV2Controller
│   └── pom.xml
│
├── mesatech-catalogo/                 # Microservicio 2: Catálogo (Puerto 8082)
│   ├── src/main/java/com/mesatech/catalogo/
│   │   ├── model/                     # Categoria, Prioridad (SLA)
│   │   └── controller/                # CRUD completo /v1/catalogo/categorias y prioridades
│   └── pom.xml
│
├── mesatech-frontend/                 # Frontend React SPA (Puerto 3000)
│   ├── src/
│   │   ├── auth/                      # Configuración MSAL (@azure/msal-react / browser)
│   │   ├── components/                # Navbar, TokenClaimsModal, StatusBadge, Stepper
│   │   ├── views/                     # UnauthenticatedHero, Cliente, Operador, Admin
│   │   └── services/                  # apiService (Axios con inyección de Bearer Token)
│   └── package.json
│
├── docs/                              # Documentación Académica y Técnica
│   ├── EP1_ARQUITECTURA_SOLUCION.md   # Especificación de arquitectura y diagramas Mermaid
│   ├── JUSTIFICACION_RDS_VS_EC2.md    # Justificación técnica y económica Amazon RDS vs EC2
│   ├── INFORME_EVIDENCIA_MESATECH.md  # Informe pormenorizado de configuraciones y evidencias
│   ├── MATRIZ_PRUEBAS_VERIFICACION.md # Matriz de pruebas obligatorias (401, 403, 200, 422)
│   └── GUIA_PRESENTACION_DOCENTE.md   # Guía de defensa oral y banco de preguntas de examen
│
└── scripts/
    └── verificar-escenarios.ps1       # Script PowerShell para automatizar pruebas HTTP
```

---

## Ejecución Rápida y Verificación Local

### 1. Compilación de Microservicios Backend (Java 25 / Maven)
```powershell
# Microservicio 1: Solicitudes (8081)
mvn clean test -f c:\WORKSPACE\Mesatech\mesatech-solicitudes\pom.xml

# Microservicio 2: Catálogo (8082)
mvn clean test -f c:\WORKSPACE\Mesatech\mesatech-catalogo\pom.xml

# Backend for Frontend (BFF) (8080)
mvn clean test -f c:\WORKSPACE\Mesatech\mesatech-bff\pom.xml
```

### 2. Construcción de Frontend React
```powershell
cd c:\WORKSPACE\Mesatech\mesatech-frontend
npm install
npm run build
npm start
```

### 3. Matriz de Pruebas de Control Obligatorias
Ejecutar el script de verificación automatizada:
```powershell
powershell -ExecutionPolicy Bypass -File c:\WORKSPACE\Mesatech\scripts\verificar-escenarios.ps1
```
