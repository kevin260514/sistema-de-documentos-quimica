# SPEC-010 Documentos de la solicitud

El estudiante adjunta a su borrador los documentos que exige la solicitud antes de enviarla a Secretaría. Esta especificación cubre los tipos configurables, la carga, la consulta y la descarga en la etapa `SOLICITUD`. Las evidencias (etapa `EVIDENCIAS`) y la verificación de documentos obligatorios en el envío (T01) quedan para otras entregas.

## Tipos de documento configurables

La tabla `tipo_documento` (migración V11) define qué se pide en cada etapa:

| Columna | Uso |
|---|---|
| `codigo` | Identificador estable, por ejemplo `CARTA_ACEPTACION`. `documento.tipo` lo referencia. |
| `nombre` | Texto que ve el estudiante. |
| `etapa` | `SOLICITUD` o `EVIDENCIAS`. |
| `obligatorio` | Si el envío lo exigirá. |
| `orden` | Orden en pantalla. |
| `activo` | Un tipo inactivo deja de pedirse y de aceptarse; sus documentos ya subidos se conservan. |

**Provisional:** V11 carga `CARTA_ACEPTACION` y `PLAN_ACTIVIDADES` como obligatorios y `DOCUMENTO_ADICIONAL` como opcional para que el flujo funcione. La lista real está pendiente de confirmar con la facultad y se cambia con una migración nueva, sin tocar el código. La administración desde pantalla queda para otra entrega.

## Reglas

- Solo el dueño del trámite sube, consulta y descarga (RN3). Un trámite ajeno o inexistente responde `404`.
- Solo se sube en estado `BORRADOR` y para tipos activos de la etapa `SOLICITUD`.
- Solo PDF: el archivo debe empezar con la firma `%PDF-`. La extensión o el `Content-Type` enviados por el cliente no bastan.
- Tamaño máximo: `app.storage.max-archivo-mb` (10 MB por defecto, variable `MAX_ARCHIVO_MB`).
- `documento` es de solo inserción (RN15). Subir otra vez el mismo tipo crea una versión nueva; la vigente es la de mayor versión. Las anteriores se conservan para auditoría.

## Contrato HTTP

Todas las rutas exigen autenticación habilitada, JWT válido, rol `ESTUDIANTE` y cambio de contraseña completado.

### `GET /api/pasantias/mias/{id}/documentos`

Devuelve `200` con la lista de requisitos de la solicitud, en el orden configurado:

```json
[
  {
    "tipo": "CARTA_ACEPTACION",
    "nombre": "Carta de aceptación de la entidad receptora",
    "obligatorio": true,
    "documento": {
      "id": "…", "nombreOriginal": "carta.pdf", "tamanoBytes": 183204,
      "version": 2, "subidoEn": "2026-12-08T10:15:00-05:00"
    }
  }
]
```

`documento` es `null` si aún no se subió. Solo se muestra la versión vigente.

### `POST /api/pasantias/mias/{id}/documentos/{tipo}`

Cuerpo `multipart/form-data` con el campo `archivo`. Devuelve `201` con el documento creado.

| Respuesta | Caso |
|---|---|
| `400` | Archivo vacío, sin campo `archivo`, o contenido que no es PDF. |
| `404` | Trámite inexistente o ajeno, o tipo inexistente, inactivo o de otra etapa. |
| `409` con `codigo = TRAMITE_NO_EDITABLE` | El trámite ya no está en `BORRADOR`. |
| `413` | Supera el tamaño máximo. |

### `GET /api/pasantias/mias/{id}/documentos/{documentoId}/archivo`

Descarga el PDF con `Content-Type: application/pdf`, `Content-Disposition: attachment` con el nombre original, `X-Content-Type-Options: nosniff` y `Cache-Control: no-store`. Permite descargar cualquier versión propia.

## Almacenamiento y consistencia

Los archivos se guardan bajo `app.storage.path` en `{pasantia}/{uuid}.pdf`. La base guarda la ruta relativa, el nombre original, el tamaño y el hash SHA-256 calculado al recibir el archivo. El hash permite detectar alteraciones del archivo almacenado; no acredita la autenticidad del contenido.

La carga escribe primero el archivo y luego, en una transacción, bloquea el trámite, calcula la versión siguiente e inserta la fila y el evento `SUBIR_DOCUMENTO` en `auditoria`. Si la transacción falla, el archivo se elimina. Si el proceso se detiene entre ambos pasos puede quedar un archivo huérfano sin fila; nunca queda una fila sin archivo. La limpieza de huérfanos queda para la entrega de respaldos.

El nombre original se guarda solo como dato: nunca se usa para construir rutas.

## Criterios de aceptación

1. El dueño ve los requisitos configurados con su estado y sube un PDF; aparece como versión 1.
2. Subir de nuevo el mismo tipo crea la versión 2; la lista muestra la vigente y ambas se pueden descargar.
3. Un archivo que no es PDF recibe `400` y no deja fila ni archivo.
4. Otro estudiante recibe `404` al listar, subir o descargar.
5. Un tipo inactivo, inexistente o de evidencias recibe `404`.
6. Un trámite fuera de `BORRADOR` recibe `409 TRAMITE_NO_EDITABLE`.
7. Cada carga registra `SUBIR_DOCUMENTO` en la misma transacción.
