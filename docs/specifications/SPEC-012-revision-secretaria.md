# SPEC-012 Revisión de solicitudes por Secretaría (T02/T03)

Secretaría revisa las solicitudes enviadas y decide: las aprueba (T02, `ENVIADA → APROBADA`) o las observa con un comentario obligatorio (T03, `ENVIADA → OBSERVADA`, RN12). El reenvío del estudiante tras una observación (T04), la revisión de evidencias y las suplencias (RN28) quedan para otras entregas.

## Alcance y reglas

- Solo usuarios con rol `SECRETARIO`, autenticación habilitada y contraseña actualizada.
- Secretaría ve trámites que ya se enviaron. Un borrador es privado del estudiante: se responde `404` como si no existiera.
- Solo se decide sobre trámites en `ENVIADA`. El trámite se bloquea durante la decisión y se compara su `version`, de modo que dos secretarias no deciden a la vez sobre lo mismo.
- Observar exige un comentario no vacío, de hasta 2000 caracteres. Al aprobar, el comentario es opcional.
- Cada decisión inserta una fila en `revision` (etapa `SOLICITUD`, revisor, decisión, comentario), cambia el estado, incrementa `version` y registra `APROBAR_SOLICITUD` u `OBSERVAR_SOLICITUD` en `auditoria` con rol efectivo `SECRETARIO`. Todo ocurre en una transacción. `revision` es de solo inserción: el historial no se reescribe.
- El estudiante ve la observación vigente en su listado de trámites (ya implementado en Mis trámites).

## Contrato HTTP

| Método y ruta | Respuesta |
|---|---|
| `GET /api/secretaria/solicitudes?page=0&size=20` | `200`: `{ solicitudes, pagina, haySiguiente }`. Cada solicitud: `id`, `estudiante`, `cedula`, `carrera`, `periodo`, `entidad`, `enviadaEn`. Solo `ENVIADA`, la más antigua primero. |
| `GET /api/secretaria/solicitudes/{id}` | `200`: el expediente: `tramite` (mismo formato que el detalle del estudiante), `estudiante` (nombres, apellidos, cédula, correo, carrera, nivel), `documentos` (requisitos con la versión vigente) y `revisiones` (de la más reciente a la más antigua). `404` si no existe o es un borrador. |
| `GET /api/secretaria/solicitudes/{id}/documentos/{documento}/archivo` | El PDF, con las mismas cabeceras que la descarga del estudiante (SPEC-010). `404` si el documento no es de ese trámite o el trámite es un borrador. |
| `POST /api/secretaria/solicitudes/{id}/revision` | Cuerpo `{ "version": n, "decision": "APROBADO" \| "OBSERVADO", "comentario": "…" }`. `200` con el expediente actualizado. |

Errores de la decisión:

| Respuesta | Caso |
|---|---|
| `400` | Falta `version` o `decision`, o se observa sin comentario. |
| `404` | Trámite inexistente o borrador. |
| `409` con `codigo = SOLICITUD_YA_REVISADA` | El trámite ya no está en `ENVIADA`. |
| `409` con `codigo = VERSION_DESACTUALIZADA` | El trámite cambió desde que se abrió el expediente. |

Todas las respuestas usan `Cache-Control: no-store`.

## Criterios de aceptación

1. La bandeja lista solo solicitudes `ENVIADA`, la más antigua primero, y no muestra borradores.
2. Aprobar deja el trámite en `APROBADA` con su revisión y auditoría; la solicitud sale de la bandeja.
3. Observar sin comentario recibe `400` y no cambia nada; con comentario deja `OBSERVADA` y el estudiante ve la observación.
4. Decidir dos veces, o con una versión anterior, recibe `409`.
5. Un estudiante recibe `403` en las rutas de Secretaría; un borrador recibe `404`.
6. Secretaría descarga cualquier versión de los documentos de la solicitud.
