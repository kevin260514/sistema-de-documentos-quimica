# API de Secretaría

Rutas bajo `/api/secretaria`, solo para el rol `SECRETARIO` con la contraseña ya actualizada. Los borradores de los estudiantes no son visibles: responden `404`.

- `GET /api/secretaria/solicitudes?page=0&size=20`: trámites que esperan una acción de Secretaría, el que espera desde hace más tiempo primero. Cada fila trae `tarea` (`REVISAR_SOLICITUD`, `REVISAR_EVIDENCIAS` o `GENERAR_AVAL`) y `desde`.
- `GET /api/secretaria/solicitudes/{id}`: expediente con el trámite, el estudiante, los documentos, las evidencias, el historial de revisiones, los avales y `etapaEnRevision`.
- `GET /api/secretaria/solicitudes/{id}/documentos/{documento}/archivo`: descarga un PDF de la solicitud o de las evidencias.
- `POST /api/secretaria/solicitudes/{id}/revision` con `{ "version", "decision": "APROBADO" | "OBSERVADO", "comentario" }`: aprueba u observa la etapa en revisión: la solicitud (T02/T03) o las evidencias (T08/T09, [SPEC-015](../specifications/SPEC-015-evidencias.md)). Observar exige comentario. Responde `409` con `codigo` `SOLICITUD_YA_REVISADA` o `VERSION_DESACTUALIZADA`.

- `POST /api/secretaria/solicitudes/{id}/aval` con `{ "version" }`: genera el aval de un trámite con las evidencias aprobadas (T12). Responde `409` con `codigo` `AVAL_NO_GENERABLE` o `VERSION_DESACTUALIZADA`.
- `GET /api/secretaria/solicitudes/{id}/avales/{aval}/archivo`: descarga el aval, firmado si ya lo está.

El contrato completo está en [SPEC-012](../specifications/SPEC-012-revision-secretaria.md) y [SPEC-016](../specifications/SPEC-016-aval.md).
