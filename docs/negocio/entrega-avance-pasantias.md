# Entrega del avance de pasantías

Este avance permite iniciar sesión como estudiante, consultar expedientes propios y crear un borrador. El punto de partida fue `dev` en `aaf9c1c`. Ese punto de partida ya incluía los PR de autenticación y administración que se detallan abajo, además de la matriz de estados del proyecto.

## Historial del aporte individual

Estos diez PR se abrieron desde **Ricardo Paul Chapi Velasco (`Paulzdxgery`)** entre el 1 y el 6 de diciembre de 2026, hora de Ecuador. La columna de estado corresponde al momento del traspaso.

| PR | Aporte incorporado | Estado |
| --- | --- | --- |
| [#31](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/31) | Inicio y cierre de sesión en React, restauración y renovación de sesión y cambio obligatorio de contraseña. | Integrado en `dev` |
| [#32](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/32) | Revocación de sesiones cuando cambian los roles de una cuenta. | Integrado en `dev` |
| [#38](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/38) | Listado y detalle de cuentas en el panel de administración. | Integrado en `dev` |
| [#39](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/39) | Edición administrativa de datos personales. | Integrado en `dev` |
| [#40](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/40) | Alta de cuentas con rol inicial y contraseña temporal. | Integrado en `dev` |
| [#41](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/41) | Cambios de estado y roles de cuentas operativas. | Integrado en `dev` |
| [#42](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/42) | Restablecimiento de contraseñas y consulta del historial de auditoría. | Integrado en `dev` |
| [#43](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/43) | Auditoría de operaciones administrativas rechazadas y consulta global o por cuenta. | Integrado en `dev` |
| [#44](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/44) | Consulta paginada de expedientes propios, con estado y observación vigente. | Integrado en `dev` |
| [#45](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/45) | Creación de borradores en el período activo y guía de continuidad. | Abierto para revisión |

## Cambios entregados

- El [PR #44](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/44) incorporó `GET /api/pasantias/mias`. Obtiene la cuenta desde el JWT, la relaciona con la ficha y pagina los expedientes propios. Devuelve período, entidad, estado, fecha y la última observación de la etapa vigente. La pantalla **Mis trámites** muestra estos datos y admite paginación y reintentos.
- Esta entrega añade `POST /api/pasantias/mias` y **Crear borrador**. Requiere una ficha y un período activo. La restricción de PostgreSQL impide dos expedientes activos por estudiante. El borrador y su evento `CREAR_BORRADOR` quedan en la misma transacción.
- Ambas operaciones requieren autenticación habilitada, JWT válido, rol `ESTUDIANTE` y cambio de contraseña completado. Se reutilizan las tablas y migraciones vigentes.
- Se añadieron pruebas de PostgreSQL para propiedad, paginación, observaciones, creación, rechazo de duplicados y auditoría. Consulta el [contrato HTTP](../api/mis-tramites.md) y el [estado del flujo](implementacion-workflow.md).

El backend está en `backend/src/main/java/ec/edu/uce/fq/pasantias/pasantia`, en `ConsultaMisTramites`, `CrearBorrador` y `web/MisTramitesController`. La pantalla está en `frontend/src/pages/estudiante/MisTramitesPage.tsx`. La prueba se llama `ConsultaMisTramitesIntegrationTest`. En la base, `usuario.id` identifica la cuenta y `pasantia.estudiante_id` referencia `estudiante.id`, que identifica la ficha.

## Ejecutar la demo en Windows

Necesitas JDK 21, Maven, npm y Docker Desktop con motor Linux. Ejecuta desde la raíz del repositorio. Usa una base aislada con datos ficticios.

En una terminal PowerShell, inicia PostgreSQL. Si ya existe ese contenedor, puedes usar `docker start pasantias-demo-avance`.

```powershell
docker run -d --name pasantias-demo-avance -p 127.0.0.1:55439:5432 -e POSTGRES_DB=pasantias -e POSTGRES_PASSWORD=avance-local-solo-demo postgres:16-alpine

$env:DB_URL = 'jdbc:postgresql://localhost:55439/pasantias'
$env:DB_USER = 'postgres'
$env:DB_PASSWORD = 'avance-local-solo-demo'
$env:APP_SECURITY_AUTH_API_ENABLED = 'true'
$env:APP_SECURITY_ALLOWED_ORIGINS = 'http://localhost:5173'
$bytes = [byte[]]::new(32)
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)

mvn.cmd -f backend/pom.xml spring-boot:run '-Dspring-boot.run.arguments=--server.address=127.0.0.1'
```

Espera `Started PasantiasApplication`. Flyway crea el esquema al arrancar. Si Maven está fuera del PATH, usa el ejecutable Maven de IntelliJ con los mismos argumentos.

En otra terminal, arranca Vite y abre `http://localhost:5173`. El proxy envía `/api` al backend en `8080`. Si un puerto está ocupado, identifica el servicio antes de detenerlo.

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run dev -- --strictPort
```

### Preparar un estudiante de prueba

Ejecuta una vez sobre la base de demo recién migrada. La cuenta empieza sin trámite activo.

```powershell
$sql = @'
BEGIN;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO usuario (id, cedula, nombres, apellidos, correo, password_hash, debe_cambiar_password)
VALUES ('00000000-0000-4000-8000-000000000011', '0000000011', 'Estudiante', 'Demo',
        'borrador.demo@example.com', crypt('PasantiasDemo-2026!', gen_salt('bf', 12)), false);
INSERT INTO usuario_rol (usuario_id, rol)
VALUES ('00000000-0000-4000-8000-000000000011', 'ESTUDIANTE');
INSERT INTO carrera (id, nombre)
VALUES ('00000000-0000-4000-8000-000000000002', 'Quimica');
INSERT INTO periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
VALUES ('00000000-0000-4000-8000-000000000003', 'Periodo demo',
        current_date - 1, current_date + 90, true);
INSERT INTO estudiante (id, usuario_id, carrera_id, nivel)
VALUES ('00000000-0000-4000-8000-000000000012',
        '00000000-0000-4000-8000-000000000011',
        '00000000-0000-4000-8000-000000000002', 6);
COMMIT;
'@
$sql | docker exec -i pasantias-demo-avance psql -U postgres -d pasantias -v ON_ERROR_STOP=1
```

1. Entra con `borrador.demo@example.com` y la contraseña ficticia `PasantiasDemo-2026!`.
2. Abre **Mis trámites**, pulsa **Crear borrador** y verifica que aparece un expediente en estado **Borrador**.
3. Repite el intento. Debe aparecer un aviso y conservarse un solo borrador.
4. Recarga la página para comprobar que PostgreSQL conserva el expediente.

Detén Vite y Spring Boot con **Ctrl+C**. Puedes detener PostgreSQL con `docker stop pasantias-demo-avance` y conservar el contenedor para reutilizar sus datos.

## Verificar antes de otro PR

```powershell
mvn.cmd -f backend/pom.xml '-Dtest=ConsultaMisTramitesIntegrationTest' test
mvn.cmd -f backend/pom.xml verify
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend run lint
```

La suite general de 1.633 pruebas pasó en el avance de consulta. Para el borrador pasaron las dos pruebas de integración con PostgreSQL, el empaquetado y la compilación y lint del frontend. La API local se probó con inicio de sesión, creación con respuesta 201, consulta del borrador con respuesta 200 y rechazo de creación sin sesión o con un trámite activo. Queda comprobar el recorrido completo en navegador y revisar el CI.

## Siguiente entrega recomendada

1. **Editar el borrador.** Define primero el contrato HTTP. Permite al dueño completar entidad receptora, tutor, fechas y horas. Valida los campos en el servidor y usa la columna `version` para detectar cambios concurrentes.
2. **Adjuntar documentos.** Confirma con el equipo los tipos obligatorios y límites. Valida estado y propiedad, registra hash y versión, y define cómo reconciliar errores entre el almacenamiento y PostgreSQL.
3. **Enviar a Secretaría.** Implementa T01 tras validar elegibilidad, período, campos y documentos. Guarda transición y auditoría en la misma transacción y aplica las reglas de notificaciones.
4. **Revisar la solicitud.** Implementa T02 y T03 con permisos de Secretaría, comentario obligatorio al observar y pruebas de autorización y concurrencia.

Para empezar, comprueba el estado del PR #45. Si sigue abierto, usa su rama para probar el avance de borradores. Cuando esté integrado, actualiza `dev` y crea desde allí tu rama para editar el borrador.

Antes de conectar la edición al formulario, prueba que la API permita editar un borrador propio, rechace los de otros estudiantes y detecte una versión desactualizada. Comprueba también que una edición no cambie el estado del expediente. Esos casos permiten cerrar la primera entrega sin depender todavía de la carga de documentos.

Abre cada entrega en una rama desde `dev`. Si cambia el esquema, agrega una migración Flyway. Guarda los secretos locales fuera de Git y usa la configuración HTTP solo para la demo en la máquina.
