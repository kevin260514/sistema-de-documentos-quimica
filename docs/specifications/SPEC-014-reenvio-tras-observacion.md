# SPEC-014 Corrección y reenvío tras una observación (T04)

Cuando Secretaría observa una solicitud (T03), el estudiante la corrige y la vuelve a enviar: T04, `OBSERVADA → ENVIADA`, rol `ESTUDIANTE`. Sin esta transición el trámite quedaba detenido. El vencimiento de una solicitud observada sin corregir (T05) queda para la entrega de vencimientos automáticos.

## Reglas

- **Estados que admiten cambios del estudiante:** `BORRADOR` y `OBSERVADA`. La regla vive en `EstadoPasantia.admiteCambiosDelEstudiante()`, y la usan la edición de datos (SPEC-009), la carga de documentos (SPEC-010) y el envío (SPEC-011). En cualquier otro estado, esas operaciones responden `409 TRAMITE_NO_EDITABLE`.
- **El reenvío usa el mismo endpoint y las mismas guardas que el envío:** dueño, versión vigente, datos completos, documentos obligatorios y período activo (`POST /api/pasantias/mias/{id}/envio`). Si falta algo, responde `422` con la lista de faltantes.
- **Efectos del reenvío:** pasa a `ENVIADA`, actualiza `enviada_en` (fecha del último envío, que ordena la bandeja de Secretaría), incrementa `version` y registra `REENVIAR_SOLICITUD` en `auditoria`, todo en una transacción. El primer envío sigue registrando `ENVIAR_SOLICITUD`.
- **Historial:** la observación queda en `revision`, que es de solo inserción, así que Secretaría ve en el expediente qué se observó antes de revisar de nuevo.

## Observación vigente en el detalle

`GET /api/pasantias/mias/{id}` agrega `observacion`: el comentario de la última observación de la etapa actual. Solo tiene valor en `OBSERVADA` (y, más adelante, en `EVIDENCIAS_OBSERVADAS`); en los demás estados es `null`. La consulta es la misma que usa el listado de Mis trámites (`ObservacionVigente`).

## Interfaz

- En el listado, un trámite observado ofrece **Corregir y reenviar**.
- El detalle muestra la observación destacada sobre el formulario. El botón de envío dice **Reenviar a Secretaría**.

## Criterios de aceptación

1. Un trámite observado se puede editar y recibir documentos nuevos; uno enviado o aprobado responde `409`.
2. Reenviar un trámite observado y completo lo deja en `ENVIADA` con un `enviadaEn` nuevo y la auditoría `REENVIAR_SOLICITUD`; vuelve a aparecer en la bandeja de Secretaría.
3. Un reenvío incompleto (por ejemplo, con el período ya inactivo) responde `422` con sus faltantes y no cambia el estado.
4. El detalle de un trámite observado muestra el comentario de Secretaría; tras el reenvío, `observacion` vuelve a `null`.
5. Al corregir, guardar un dato obligatorio vacío (entidad, tutor empresarial, fechas u horas) responde `422` con los faltantes y no modifica el trámite: fuera de `BORRADOR` la base exige datos completos (`ck_pasantia_completa`). La lista de obligatorios es la misma del envío (`RequisitosEnvio`).
