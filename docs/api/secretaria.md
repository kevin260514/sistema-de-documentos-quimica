# API de Secretaría

Rutas bajo `/api/secretaria`, solo para el rol `SECRETARIO` con la contraseña ya actualizada. Los borradores de los estudiantes no son visibles: responden `404`.

- `GET /api/secretaria/solicitudes?tarea=&texto=&page=0&size=20`: trámites que esperan una acción de Secretaría, el que espera desde hace más tiempo primero. Cada fila trae `tarea` (`REVISAR_SOLICITUD`, `REVISAR_EVIDENCIAS` o `GENERAR_AVAL`) y `desde`. `tarea` y `texto` (cédula, nombre o entidad) son opcionales. `totales` trae cuántos pendientes hay de cada tarea con ese texto ([SPEC-022](../specifications/SPEC-022-bandejas-y-aval.md)).
- `GET /api/secretaria/tramites?texto=&estado=&periodo=&page=0&size=20`: todos los trámites enviados, en cualquier estado, el que cambió más recientemente primero. `texto` busca en la cédula, el nombre del estudiante y la entidad, sin distinguir mayúsculas ni tildes. `GET /api/secretaria/periodos` lista los períodos para filtrar ([SPEC-019](../specifications/SPEC-019-consulta-tramites-secretaria.md)).
- `GET /api/secretaria/solicitudes/{id}`: expediente con el trámite, el estudiante, los documentos, las evidencias, el historial de revisiones, los avales, `etapaEnRevision` y `alertas`: avisos de posible fraude en los documentos, cada uno con `tipo` (`MISMO_ARCHIVO` o `ARCHIVO_DE_OTRO_ESTUDIANTE`) y `mensaje` ([SPEC-021](../specifications/SPEC-021-controles-antifraude.md)).
- `GET /api/secretaria/solicitudes/{id}/documentos/{documento}/archivo`: descarga un PDF de la solicitud o de las evidencias.
- `POST /api/secretaria/solicitudes/{id}/revision` con `{ "version", "decision": "APROBADO" | "OBSERVADO", "comentario" }`: aprueba u observa la etapa en revisión: la solicitud (T02/T03) o las evidencias (T08/T09, [SPEC-015](../specifications/SPEC-015-evidencias.md)). Observar exige comentario. Responde `409` con `codigo` `SOLICITUD_YA_REVISADA` o `VERSION_DESACTUALIZADA`.

- `POST /api/secretaria/solicitudes/{id}/aval` con `{ "version" }`: genera el aval de un trámite con las evidencias aprobadas (T12). Responde `409` con `codigo` `AVAL_NO_GENERABLE`, `VERSION_DESACTUALIZADA` o `PASANTIA_EN_CURSO` (la fecha de fin aún no llega).
- `GET /api/secretaria/solicitudes/{id}/avales/{aval}/archivo`: descarga el aval, firmado si ya lo está.
- `POST /api/secretaria/solicitudes/{id}/aval/anulacion` con `{ "version", "motivo" }`: anula el aval que espera la firma del Subdecanato (T19/A04); el trámite vuelve a `EVIDENCIAS_APROBADAS` para generar otro. Responde `409` con `codigo` `AVAL_NO_PENDIENTE` o `VERSION_DESACTUALIZADA`.
- `POST /api/secretaria/solicitudes/{id}/cancelacion` con `{ "version", "motivo" }`: cancela un trámite enviado que aún no tiene evidencias en revisión ni aval (T17). Responde `409` con `codigo` `TRAMITE_NO_CANCELABLE` o `VERSION_DESACTUALIZADA`.

Las acciones con motivo responden `400` si falta. El contrato completo está en [SPEC-012](../specifications/SPEC-012-revision-secretaria.md), [SPEC-016](../specifications/SPEC-016-aval.md) y [SPEC-018](../specifications/SPEC-018-cancelacion-y-anulacion.md).
