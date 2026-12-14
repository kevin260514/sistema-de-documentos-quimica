# API del Subdecanato

Rutas bajo `/api/subdecano`, solo para el rol `SUBDECANO` con la contraseña ya actualizada. El Subdecanato solo ve los trámites que tienen algún aval; los demás responden `404`.

- `GET /api/subdecano/avales?page=0&size=20`: avales pendientes de firma, el más antiguo primero.
- `GET /api/subdecano/tramites/{id}`: expediente del trámite, con sus documentos, evidencias, revisiones y avales.
- `GET /api/subdecano/tramites/{id}/documentos/{documento}/archivo`: descarga un documento o una evidencia.
- `GET /api/subdecano/tramites/{id}/avales/{aval}/archivo`: descarga el aval, firmado si ya lo está.
- `POST /api/subdecano/tramites/{id}/aval/firma` (multipart con `archivo` en PDF y `version`): registra el aval firmado y escaneado; el trámite queda `FINALIZADA` (T13).
- `POST /api/subdecano/tramites/{id}/aval/rechazo` con `{ "version", "motivo" }`: rechaza el aval y el trámite vuelve a Secretaría (T14). El motivo es obligatorio.

Las acciones responden `409` con `codigo` `AVAL_NO_PENDIENTE` o `VERSION_DESACTUALIZADA`. El contrato completo está en [SPEC-016](../specifications/SPEC-016-aval.md).
