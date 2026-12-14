# SPEC-011 Envío de la solicitud a Secretaría (T01)

El estudiante envía su borrador completo a Secretaría. Es la transición T01 (`BORRADOR → ENVIADA`, rol `ESTUDIANTE`) de la máquina de estados v1.2. Tras el envío el estudiante ya no puede editar datos ni documentos. La revisión de Secretaría (T02/T03) y el reenvío tras una observación (T04) quedan para otras entregas.

## Guardas

El envío se acepta solo si se cumplen todas, comprobadas en el servidor dentro de una transacción con el trámite bloqueado:

1. El trámite pertenece al estudiante autenticado (RN3). Si no, `404`.
2. Está en `BORRADOR`. Si no, `409 TRAMITE_NO_EDITABLE`.
3. La `version` enviada es la vigente: el estudiante envía lo que está viendo. Si no, `409 VERSION_DESACTUALIZADA`.
4. El borrador está completo (`422`, con la lista de faltantes):
   - entidad receptora, tutor empresarial, fecha de inicio, fecha de fin y horas;
   - un documento de cada tipo obligatorio y activo de la etapa `SOLICITUD` (SPEC-010);
   - el período académico del trámite sigue activo (RN7).

**Pendientes de definición institucional:** elegibilidad del estudiante (RN5), fechas dentro de los plazos (RN14/RN17) y límites de horas (RN21). Se añadirán como faltantes cuando se confirmen sus valores, sin cambiar el contrato. Las notificaciones a Secretaría (RN31) llegarán con su propia especificación; la bandeja de Secretaría mostrará los trámites enviados.

## Faltantes

Una sola regla calcula lo que falta, y se usa en dos lugares:

- el detalle del trámite (`GET /api/pasantias/mias/{id}`) incluye `faltantesParaEnviar`, una lista de textos para el estudiante, vacía si se puede enviar o si el trámite ya no está en borrador;
- el envío la vuelve a calcular con el trámite bloqueado y responde `422` si no está vacía.

El cliente nunca decide si se puede enviar: solo muestra la lista.

## Contrato HTTP

### `POST /api/pasantias/mias/{id}/envio`

Exige autenticación habilitada, JWT válido, rol `ESTUDIANTE` y cambio de contraseña completado.

Cuerpo: `{ "version": 3 }` (obligatoria, mayor o igual a 0).

| Respuesta | Caso |
|---|---|
| `200` | Enviado. Devuelve el detalle con `estado = ENVIADA`, `editable = false`, la `version` nueva y `enviadaEn`. |
| `400` | Falta `version`. |
| `404` | Trámite inexistente o ajeno. |
| `409` con `codigo` | `TRAMITE_NO_EDITABLE` o `VERSION_DESACTUALIZADA`. |
| `422` | Borrador incompleto. `ProblemDetail` con `faltantes`: lista de textos. |

## Datos

- La migración V12 agrega `pasantia.enviada_en`: fecha del último envío. Ordena la bandeja de Secretaría y será la base de los plazos de revisión. La restricción `ck_pasantia_enviada` exige el dato fuera de `BORRADOR` para los trámites nuevos (`NOT VALID` para no bloquear datos anteriores).
- El envío incrementa `version`, actualiza `actualizado_en` y registra `ENVIAR_SOLICITUD` en `auditoria`, todo en la misma transacción.

## Criterios de aceptación

1. Un borrador completo se envía: queda en `ENVIADA` con `enviadaEn`, deja de ser editable y registra la auditoría.
2. Un borrador incompleto recibe `422` con cada faltante y no cambia.
3. Tras el envío, editar datos o subir documentos recibe `409 TRAMITE_NO_EDITABLE`.
4. Reenviar o enviar con una versión anterior recibe `409`.
5. Otro estudiante recibe `404`.
6. El detalle muestra los mismos faltantes que impedirían el envío.
