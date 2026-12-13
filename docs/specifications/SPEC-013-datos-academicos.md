# SPEC-013 Datos académicos: carreras, períodos y fichas de estudiante

El administrador mantiene desde la aplicación los datos sin los que ningún estudiante puede iniciar un trámite: las carreras, los períodos académicos y la ficha de cada estudiante (carrera y nivel). Hasta ahora solo se podían crear con SQL.

## Reglas

- Solo el rol `ADMIN` con la API de autenticación habilitada, igual que el resto de `/api/admin`.
- **Carreras:** nombre obligatorio, único, hasta 150 caracteres. Se pueden renombrar. No se eliminan, porque las fichas y los trámites las referencian.
- **Períodos:** nombre único de hasta 60 caracteres, y fecha de fin posterior a la de inicio. Se crean inactivos. Activar uno desactiva el que estaba activo, en la misma transacción (RN7: un solo período activo). También se puede desactivar sin activar otro, por ejemplo al cerrar el semestre. No se eliminan.
- **Ficha de estudiante:** solo para cuentas con rol `ESTUDIANTE`. Guarda la carrera y el nivel (1 a 12). Crearla o cambiarla es la misma operación. Los trámites existentes conservan su vínculo con la ficha.
- Cada cambio registra un evento en `auditoria` con rol efectivo `ADMIN`, en la misma transacción.

## Contrato HTTP

| Método y ruta | Respuesta |
|---|---|
| `GET /api/admin/carreras` | `200`: `[{ id, nombre }]`, por nombre. |
| `POST /api/admin/carreras` | Cuerpo `{ nombre }`. `201` con la carrera. |
| `PUT /api/admin/carreras/{id}` | Cuerpo `{ nombre }`. `200` con la carrera. |
| `GET /api/admin/periodos` | `200`: `[{ id, nombre, fechaInicio, fechaFin, activo }]`, el más reciente primero. |
| `POST /api/admin/periodos` | Cuerpo `{ nombre, fechaInicio, fechaFin }`. `201` con el período, inactivo. |
| `PUT /api/admin/periodos/{id}/activo` | Cuerpo `{ activo }`. `200` con la lista de períodos actualizada. |
| `GET /api/admin/usuarios/{id}/ficha-estudiante` | `200`: `{ ficha }`, con `ficha = { carreraId, carrera, nivel }` o `null` si aún no tiene. |
| `PUT /api/admin/usuarios/{id}/ficha-estudiante` | Cuerpo `{ carreraId, nivel }`. `200`: `{ ficha }`. |

Errores comunes:

| Respuesta | Caso |
|---|---|
| `400` | Datos inválidos. `detail` trae el primer mensaje y `errores` cada campo. |
| `404` | Carrera, período o cuenta inexistente. |
| `409` | Nombre repetido, o la cuenta no tiene el rol `ESTUDIANTE`. |

Las respuestas usan `Cache-Control: no-store`.

## Auditoría común

Las acciones sobre trámites y sobre datos académicos se registran con un único componente, `RegistroAuditoria`, que exige una transacción activa. Acciones nuevas: `CREAR_CARRERA`, `RENOMBRAR_CARRERA`, `CREAR_PERIODO`, `ACTIVAR_PERIODO`, `DESACTIVAR_PERIODO` y `GUARDAR_FICHA_ESTUDIANTE`.

## Fuera de alcance

Importación masiva de estudiantes, edición de las fechas de un período y archivado de carreras.

## Criterios de aceptación

1. El administrador crea una carrera y un período, activa el período y asigna la ficha a un estudiante. Ese estudiante puede crear su borrador sin SQL.
2. Activar un período desactiva el anterior; nunca hay dos activos.
3. Un nombre repetido de carrera o de período recibe `409`, sin cambios.
4. Asignar una ficha a una cuenta sin rol `ESTUDIANTE` recibe `409`.
5. Un estudiante o Secretaría reciben `403` en estas rutas.
6. Cada cambio deja su evento de auditoría.
