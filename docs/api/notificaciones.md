# API de avisos

Rutas bajo `/api/notificaciones`, para cualquier cuenta con sesión y la contraseña temporal ya cambiada. Cada usuario solo ve y marca sus propios avisos.

- `GET /api/notificaciones?page=0&size=20`: avisos del usuario, del más reciente al más antiguo. Incluye `noLeidas`.
- `POST /api/notificaciones/{id}/lectura`: marca un aviso como leído (`204`); `404` si no existe o es de otro usuario.
- `POST /api/notificaciones/lectura`: marca todos los avisos como leídos (`204`).

Cada aviso trae `id`, `asunto`, `mensaje`, `tramite`, `rol` (con qué rol se abre el trámite), `leida` y `creadaEn`. Los avisos también se envían por correo desde una bandeja de salida con reintentos. El contrato completo está en [SPEC-017](../specifications/SPEC-017-notificaciones.md).
