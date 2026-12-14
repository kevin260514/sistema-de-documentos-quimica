# API de datos académicos (administrador)

Rutas bajo `/api/admin`, solo para el rol `ADMIN`. Errores con `ProblemDetail`: `400` con `detail` y `errores`, `404` si no existe el recurso y `409` ante un nombre repetido o una cuenta que no es de estudiante.

- `GET /api/admin/carreras` y `POST /api/admin/carreras` con `{ "nombre" }`; `PUT /api/admin/carreras/{id}` para renombrar.
- `GET /api/admin/periodos` y `POST /api/admin/periodos` con `{ "nombre", "fechaInicio", "fechaFin" }` (se crea inactivo); `PUT /api/admin/periodos/{id}/activo` con `{ "activo" }`. Activar uno desactiva el vigente.
- `GET` y `PUT /api/admin/usuarios/{id}/ficha-estudiante` con `{ "carreraId", "nivel" }` (1 a 12). La respuesta es `{ "ficha" }`, `null` si la cuenta aún no tiene ficha.

El contrato completo está en [SPEC-013](../specifications/SPEC-013-datos-academicos.md).
