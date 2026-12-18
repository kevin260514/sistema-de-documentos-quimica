# API del Subdecanato

Rutas bajo `/api/subdecano`, solo para el rol `SUBDECANO` con la contraseña ya actualizada. El Subdecanato solo ve los trámites que tienen algún aval; los demás responden `404`.

- `GET /api/subdecano/avales?texto=&estado=&page=0&size=20`: avales de cualquier estado. Primero van los pendientes de firma, del más antiguo al más reciente, y después los resueltos, del más reciente al más antiguo. `estado` (`PENDIENTE_FIRMA`, `FIRMADO`, `RECHAZADO` o `ANULADO`) es opcional. `texto` busca en la cédula, el estudiante, la entidad y el número de aval, sin distinguir mayúsculas ni tildes. `totales` trae cuántos avales hay de cada estado con ese texto ([SPEC-022](../specifications/SPEC-022-bandejas-y-aval.md)).
- `GET /api/subdecano/tramites/{id}`: expediente del trámite, con sus documentos, evidencias, revisiones y avales.
- `GET /api/subdecano/tramites/{id}/documentos/{documento}/archivo`: descarga un documento o una evidencia.
- `GET /api/subdecano/tramites/{id}/avales/{aval}/archivo`: descarga el aval, firmado si ya lo está.
- `POST /api/subdecano/tramites/{id}/aval/firma` (multipart con `archivo` en PDF y `version`): registra el aval firmado y escaneado; el trámite queda `FINALIZADA` (T13).
- `POST /api/subdecano/tramites/{id}/aval/rechazo` con `{ "version", "motivo" }`: rechaza el aval y el trámite vuelve a Secretaría (T14). El motivo es obligatorio.

Las acciones responden `409` con `codigo` `AVAL_NO_PENDIENTE` o `VERSION_DESACTUALIZADA`. El contrato completo está en [SPEC-016](../specifications/SPEC-016-aval.md).
