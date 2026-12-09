# API de Secretaría

Rutas bajo `/api/secretaria`, solo para el rol `SECRETARIO` con la contraseña ya actualizada. Los borradores de los estudiantes no son visibles: responden `404`.

- `GET /api/secretaria/solicitudes?page=0&size=20`: solicitudes en `ENVIADA`, la más antigua primero.
- `GET /api/secretaria/solicitudes/{id}`: expediente con el trámite, el estudiante, los documentos y el historial de revisiones.
- `GET /api/secretaria/solicitudes/{id}/documentos/{documento}/archivo`: descarga un PDF de la solicitud.
- `POST /api/secretaria/solicitudes/{id}/revision` con `{ "version", "decision": "APROBADO" | "OBSERVADO", "comentario" }`: aprueba (T02) u observa (T03). Observar exige comentario. Responde `409` con `codigo` `SOLICITUD_YA_REVISADA` o `VERSION_DESACTUALIZADA`.

El contrato completo está en [SPEC-012](../specifications/SPEC-012-revision-secretaria.md).
