# Sistema de Gestion de Pasantias - Facultad de Quimica (UCE)

Sistema web para digitalizar el tramite de pasantias de la Facultad de Quimica de la Universidad Central del Ecuador: desde la solicitud del estudiante hasta el aval firmado de forma manuscrita y digitalizado por el subdecano.

> Estado: **v0.2.0**. El trámite completo funciona de principio a fin. La autenticación por HTTPS local y la restauración de respaldos cifrados se verificaron con datos ficticios; esto no certifica un despliegue institucional. Las suplencias y decisiones de la Facultad siguen pendientes. Los cambios de cada versión están en [CHANGELOG.md](CHANGELOG.md).

## Flujo general

1. El estudiante llena la solicitud digital y adjunta documentos.
2. El secretario la revisa y la aprueba u observa.
3. El estudiante realiza la pasantia y sube las evidencias.
4. El secretario revisa las evidencias y genera el aval en PDF.
5. El subdecano (o suplente vigente) imprime, firma a mano y carga el aval escaneado. PAdES queda para Fase 2.
6. El estudiante descarga el aval firmado.

## Roles

Estudiante, Secretario, Subdecano y Administrador. Las suplencias temporales de Secretaría y Subdecanato están pendientes.

## Qué incluye

- **Estudiante:** borrador de la solicitud, documentos en PDF, envío y reenvío tras una observación, evidencias, cancelación y descarga del aval firmado.
- **Secretaría:** bandeja de pendientes, expediente, aprobar u observar cada etapa, generar o anular el aval, cancelar trámites y buscar cualquier trámite enviado.
- **Subdecanato:** firmar a mano el aval y subir el escaneado, o rechazarlo con motivo.
- **Administración:** cuentas y roles, carreras, períodos académicos y fichas de estudiante.
- **Para todos:** avisos en el sistema y por correo en cada cambio de estado, plazo de 15 días para corregir con aviso previo y vencimiento automático, y auditoría de solo inserción.

## Tecnologias

| Capa | Tecnologia |
|---|---|
| Backend | Java 21, Spring Boot 4 (Spring Security + JWT, JdbcClient y Spring Data JPA, Flyway, Spring Mail) |
| PDF del aval | Generador propio sin dependencias (`documento/pdf`); la firma es manuscrita y escaneada ([ADR 0002](docs/decisiones/0002-firma-manuscrita-escaneada.md)) |
| Frontend | React + TypeScript (Vite), React Router, TanStack Query, Tailwind CSS |
| Base de datos | PostgreSQL 16 |
| Pruebas | JUnit 5, Testcontainers (PostgreSQL real), MockMvc, ArchUnit |
| Infraestructura | Docker Compose, nginx, Mailpit para los correos de desarrollo |

## Estructura del repositorio

```
pasantias-fq/
├── backend/        API REST con Spring Boot
├── frontend/       Aplicacion web con React
├── docs/           API, reglas de negocio, especificaciones (SPEC) y decisiones (ADR)
├── scripts/        Arranque de la demo local en Windows
├── .env.example    Variables de entorno de ejemplo
├── CHANGELOG.md    Cambios de cada version
└── CONTRIBUTING.md Guia de ramas y commits
```

## Requisitos previos

- Git
- Docker Desktop
- JDK 21 (para desarrollar el backend)
- Node.js 20 o superior (para desarrollar el frontend)
- IntelliJ IDEA o similar

## Como arrancar

### Demo local en Windows (recomendada para probar)

Desde la raíz del proyecto, cada script en su propia ventana de PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\demo-backend.ps1    # PostgreSQL, Mailpit y backend
powershell -ExecutionPolicy Bypass -File scripts\demo-datos.ps1      # cuentas de prueba (con el backend ya arriba)
powershell -ExecutionPolicy Bypass -File scripts\demo-frontend.ps1   # http://localhost:5173
```

Los correos de los avisos se ven en http://localhost:8025 (Mailpit). La contraseña de las cuentas de prueba está al inicio de `scripts/demo-datos.ps1`.

### Con Docker Compose

```bash
# 1. Clonar
git clone <URL-DEL-REPOSITORIO>
cd pasantias-fq

# 2. Variables de entorno
cp .env.example .env      # en PowerShell: Copy-Item .env.example .env
# editar .env con tus valores

# 3. Levantar todo
docker compose up --build
```

La configuración HTTP sirve para desarrollo. También hay una demo HTTPS local con certificado, donde se probaron ingreso, renovación y cierre de sesión; esto no acredita todavía un despliegue institucional. No uses datos reales hasta completar y revisar los controles de despliegue.

### Demo local con HTTPS

Instala [mkcert](https://github.com/FiloSottile/mkcert) y, desde la raíz del proyecto, genera los certificados locales:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\generar-certificados.ps1
```

Luego inicia la demo HTTPS (requiere el `.env` indicado arriba):

```powershell
docker compose -f docker-compose.yml -f docker-compose.https.yml --profile dev up --build
```

Abre https://localhost:8443. La autenticación está habilitada para la demo local. Git ignora `infra/tls/`; nunca subas la clave privada. Para detenerla, usa el mismo comando con `down`.

Los plazos se ajustan con `PLAZO_DIAS_CORRECCION` y `PLAZO_DIAS_AVISO` en `.env`.

## Documentacion

- Reglas de negocio: `docs/negocio/`
- Contrato de la API: `docs/api/`; con el backend arriba, también en http://localhost:8080/api/swagger-ui.html
- Especificación de cada funcionalidad: `docs/specifications/` (SPEC-001 a SPEC-020)
- Decisiones técnicas: `docs/decisiones/`
- [Manuales de usuario por rol](docs/manuales/README.md), con capturas de la demo ficticia

## Trabajo en equipo

Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de hacer tu primer commit.

## Seguridad

- Nunca subir `.env`, claves ni archivos `.p12`.
- La firma electrónica PAdES se difiere a Fase 2. No almacenar claves privadas en la aplicación.

## Equipo

- Persona A - Backend: _completar_
- Persona B - Frontend e infraestructura: _completar_

## Licencia

_Por definir con la facultad._

## Línea base v1.2

- MVP local con HTTPS, firma manuscrita escaneada, RBAC, auditoría append-only y respaldos cifrados.
- Dos máquinas de estados: trámite (T-01 a T-19) y aval (A-01 a A-05).
- Los parámetros institucionales son configurables y requieren validación antes del piloto.
- IA, acceso externo y firma PAdES quedan fuera del MVP.
- [Auditoría y plan de sincronización](docs/auditoria-mvp-v1.2.md).
