# API de Secretaría

Rutas bajo `/api/secretaria`, solo para el rol `SECRETARIO` con la contraseña ya actualizada. Los borradores de los estudiantes no son visibles: responden `404`.

- `GET /api/secretaria/solicitudes?page=0&size=20`: trámites en `ENVIADA` o `EVIDENCIAS_ENVIADAS`, el envío más antiguo primero. Cada fila trae `etapa` (`SOLICITUD` o `EVIDENCIAS`).
- `GET /api/secretaria/solicitudes/{id}`: expediente con el trámite, el estudiante, los documentos, las evidencias, el historial de revisiones y `etapaEnRevision`.
- `GET /api/secretaria/solicitudes/{id}/documentos/{documento}/archivo`: descarga un PDF de la solicitud o de las evidencias.
- `POST /api/secretaria/solicitudes/{id}/revision` con `{ "version", "decision": "APROBADO" | "OBSERVADO", "comentario" }`: aprueba u observa la etapa en revisión: la solicitud (T02/T03) o las evidencias (T08/T09, [SPEC-015](../specifications/SPEC-015-evidencias.md)). Observar exige comentario. Responde `409` con `codigo` `SOLICITUD_YA_REVISADA` o `VERSION_DESACTUALIZADA`.

El contrato completo está en [SPEC-012](../specifications/SPEC-012-revision-secretaria.md).
