# SPEC-015 Evidencias de la pasantía (T06, T08, T09, T10)

Con la solicitud aprobada, el estudiante sube las evidencias de su pasantía y las envía a Secretaría, que las aprueba u observa. Es el mismo ciclo de la solicitud (SPEC-010, SPEC-011, SPEC-012 y SPEC-014) aplicado a otra **etapa**.

## Etapas

`Etapa` (`SOLICITUD`, `EVIDENCIAS`) coincide con `documento.etapa`, `tipo_documento.etapa` y `revision.etapa`. Cada etapa define sus estados:

| Etapa | Se prepara en | Se envía a | Se observa en | Se aprueba en |
|---|---|---|---|---|
| SOLICITUD | BORRADOR | ENVIADA (T01, T04) | OBSERVADA (T03) | APROBADA (T02) |
| EVIDENCIAS | APROBADA | EVIDENCIAS_ENVIADAS (T06, T10) | EVIDENCIAS_OBSERVADAS (T09) | EVIDENCIAS_APROBADAS (T08) |

- **Etapa editable:** la que el estudiante prepara o corrige en el estado actual. Un trámite aprobado solo admite evidencias: los datos y documentos de la solicitud quedan cerrados.
- **Etapa en revisión:** la que Secretaría puede decidir en el estado actual.

## Reglas

- **Documentos:** cada tipo pertenece a una etapa. Solo se suben documentos de la etapa editable; un tipo de otra etapa responde `409 TRAMITE_NO_EDITABLE`. Siguen siendo PDF con versiones (SPEC-010).
- **Envío:** exige los documentos obligatorios de la etapa. Las evidencias no exigen el período activo, porque se entregan al terminar la pasantía. Si falta algo, responde `422` con la lista de faltantes.
- **Fecha de envío:** `evidencias_enviadas_en` guarda el último envío de evidencias; la bandeja ordena por ella.
- **Revisión:** misma regla que la solicitud (RN12: observar exige comentario). La revisión se registra con su etapa.
- **Auditoría:** `ENVIAR_EVIDENCIAS`, `REENVIAR_EVIDENCIAS`, `APROBAR_EVIDENCIAS` y `OBSERVAR_EVIDENCIAS`.

**Tipos provisionales**, pendientes de confirmar con la Facultad (configurables con una migración):

- Informe final de la pasantía (obligatorio).
- Certificado de cumplimiento de la entidad receptora (obligatorio).
- Registro de asistencia (opcional).

## API

| Método y ruta | Uso |
|---|---|
| `GET /api/pasantias/mias/{id}/documentos?etapa=EVIDENCIAS` | Requisitos de la etapa; sin `etapa`, la solicitud |
| `POST /api/pasantias/mias/{id}/documentos/{tipo}` | Sube un documento; la etapa sale del tipo |
| `POST /api/pasantias/mias/{id}/evidencias/envio` | Envía o reenvía las evidencias, con `{ "version": n }` |

- **Detalle del trámite:** agrega `etapaEditable` (`SOLICITUD`, `EVIDENCIAS` o `null`). `editable` sigue indicando si se pueden cambiar los datos de la solicitud. `faltantesParaEnviar` se refiere a la etapa editable.
- **Bandeja de Secretaría:** incluye las evidencias enviadas. Cada fila trae `etapa`, y `enviadaEn` es la fecha de envío de esa etapa.
- **Expediente:** agrega `etapaEnRevision` y `evidencias`, que es la lista vacía mientras el trámite está en la etapa de solicitud.
- **Revisión:** `POST /api/secretaria/solicitudes/{id}/revision` decide la etapa en revisión.

## Interfaz

- **Mis trámites:** el enlace dice "Subir evidencias" en un trámite aprobado y "Corregir evidencias" si están observadas.
- **Detalle del estudiante:** en la etapa de evidencias muestra la solicitud en solo lectura, la sección de evidencias y el envío con sus propios textos.
- **Secretaría:** la bandeja tiene la columna Etapa; el expediente muestra las evidencias y la decisión se refiere a la etapa en revisión.

## Criterios de aceptación

1. Un trámite aprobado acepta evidencias y rechaza con `409` los documentos y datos de la solicitud. Un borrador rechaza las evidencias con `409`.
2. Enviar evidencias completas deja el trámite en `EVIDENCIAS_ENVIADAS`, con `evidencias_enviadas_en` y auditoría `ENVIAR_EVIDENCIAS`, y lo muestra en la bandeja con etapa `EVIDENCIAS`.
3. Enviar evidencias incompletas responde `422` con los faltantes y no cambia el estado.
4. Secretaría observa las evidencias con comentario: el trámite queda en `EVIDENCIAS_OBSERVADAS` y el estudiante ve la observación. Tras corregir, el reenvío se audita como `REENVIAR_EVIDENCIAS`.
5. Secretaría aprueba las evidencias: el trámite queda en `EVIDENCIAS_APROBADAS` y la revisión se registra con etapa `EVIDENCIAS`.
6. El ciclo de la solicitud (SPEC-009 a SPEC-014) sigue igual.
