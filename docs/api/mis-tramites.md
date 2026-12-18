# Consulta de trámites del estudiante

`GET /api/pasantias/mias?page=0&size=20` lista los trámites del estudiante autenticado, del más reciente al más antiguo. El backend obtiene el identificador del token y filtra los registros por propietario.

La respuesta contiene `tramites`, `pagina` y `haySiguiente`. Cada elemento contiene `id`, `periodo`, `entidad`, `estado`, `actualizadoEn` y `observacion`. La entidad puede ser nula en borradores. La observación es el último comentario registrado para la etapa que está siendo observada, de solicitud o de evidencias. Una página sin trámites devuelve una lista vacía.

Para probar el flujo en un entorno local de desarrollo, activa la API de autenticación con `APP_SECURITY_AUTH_API_ENABLED=true` en el proceso del backend. La API requiere un JWT válido y rol ESTUDIANTE. Las cuentas con cambio de contraseña pendiente deben completarlo antes de consultar. `page` debe ser mayor o igual a cero y `size` admite 1 a 50. La respuesta usa `Cache-Control: no-store`.

## Creación de borrador

`POST /api/pasantias/mias` crea un borrador para la ficha del estudiante autenticado en el período activo. Devuelve 201 con `id`. Devuelve 409 si no existe ficha o período activo, o si ya existe un trámite activo. La restricción de PostgreSQL impide dos trámites activos aun con solicitudes concurrentes. El borrador y su evento de auditoría se guardan en la misma transacción. Este paso crea únicamente el borrador según RN6, RN7 y RN9. El envío requiere los datos, documentos y guardas de elegibilidad del flujo completo.

## Detalle y edición del borrador

`GET /api/pasantias/mias/{id}` devuelve el detalle del trámite propio y `PUT /api/pasantias/mias/{id}` guarda los datos del borrador con la `version` vigente. Responde `404` para trámites ajenos o inexistentes y `409` con `codigo` `VERSION_DESACTUALIZADA` o `TRAMITE_NO_EDITABLE`. El contrato completo está en [SPEC-009](../specifications/SPEC-009-editar-borrador.md).

## Documentos de la solicitud

`GET /api/pasantias/mias/{id}/documentos` lista los requisitos configurados con la versión vigente de cada documento. `POST /api/pasantias/mias/{id}/documentos/{tipo}` sube un PDF (`multipart/form-data`, campo `archivo`) y `GET /api/pasantias/mias/{id}/documentos/{documentoId}/archivo` lo descarga. El contrato completo está en [SPEC-010](../specifications/SPEC-010-documentos-solicitud.md).

## Envío a Secretaría

`POST /api/pasantias/mias/{id}/envio` con `{ "version": n }` envía el borrador completo (T01). Responde `422` con `faltantes` si falta algún dato o documento obligatorio, y `409` si el trámite ya no es borrador o la versión está desactualizada. El detalle del trámite incluye `faltantesParaEnviar` y `enviadaEn`. El contrato completo está en [SPEC-011](../specifications/SPEC-011-enviar-solicitud.md).

## Reenvío tras una observación

Un trámite `OBSERVADA` vuelve a admitir cambios de datos y documentos, y se reenvía con el mismo `POST /api/pasantias/mias/{id}/envio` (T04). El detalle incluye `observacion`, el comentario vigente de Secretaría. Ver [SPEC-014](../specifications/SPEC-014-reenvio-tras-observacion.md).

## Evidencias

Con la solicitud `APROBADA`, el estudiante sube las evidencias y las envía con `POST /api/pasantias/mias/{id}/evidencias/envio` (T06 y, tras una observación, T10). Los datos y documentos de la solicitud quedan cerrados. `GET /api/pasantias/mias/{id}/documentos?etapa=EVIDENCIAS` lista los requisitos de evidencias, y el detalle incluye `etapaEditable` (`SOLICITUD`, `EVIDENCIAS` o `null`). Ver [SPEC-015](../specifications/SPEC-015-evidencias.md).

## Aval

Con el trámite `FINALIZADA`, `GET /api/pasantias/mias/{id}/aval/archivo` descarga el aval firmado; antes responde `404`. Ver [SPEC-016](../specifications/SPEC-016-aval.md).

## Plazo para corregir

Si Secretaría observa una etapa, el detalle trae `plazoCorreccion`: la fecha límite para corregir y reenviar (15 días por defecto). Al cumplirse, el trámite pasa a `VENCIDA` y `plazoCorreccion` indica cuándo venció; en otros estados es `null`. Reenviar fuera de plazo responde `409` con `codigo` `PLAZO_VENCIDO`. Ver [SPEC-020](../specifications/SPEC-020-plazos-y-vencimiento.md).

`faltantesParaEnviar` también señala datos incoherentes: más horas de las que caben en los días de la pasantía, fechas que se cruzan con otra pasantía del estudiante y, en la etapa de evidencias, una pasantía que aún no termina. Ver [SPEC-021](../specifications/SPEC-021-controles-antifraude.md).

## Cancelación

Mientras el trámite está en `BORRADOR`, `ENVIADA`, `OBSERVADA`, `APROBADA` o `EVIDENCIAS_OBSERVADAS` (el detalle trae `cancelable: true`), `POST /api/pasantias/mias/{id}/cancelacion` con `{ "version", "motivo" }` lo cancela (T17). El estado `CANCELADA` es definitivo y el estudiante puede crear otro borrador. El detalle incluye `cancelacion` (`motivo`, `canceladaEn`, `porSecretaria`), o `null`. Responde `400` sin motivo y `409` con `codigo` `TRAMITE_NO_CANCELABLE` o `VERSION_DESACTUALIZADA`. Ver [SPEC-018](../specifications/SPEC-018-cancelacion-y-anulacion.md).
