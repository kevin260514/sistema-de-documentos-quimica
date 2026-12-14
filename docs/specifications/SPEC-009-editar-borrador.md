# SPEC-009 Edición del borrador de pasantía

El estudiante completa su borrador por partes antes de enviarlo a Secretaría. Esta especificación cubre la consulta del detalle y el guardado de los datos del formulario. El envío (T01), los documentos y las guardas de elegibilidad quedan fuera.

## Alcance

- Solo el dueño del trámite puede verlo y editarlo (RN3). La identidad sale del JWT; el cliente nunca envía el estudiante.
- Solo se edita en estado `BORRADOR`. Un borrador puede guardarse incompleto (RN9); la restricción `ck_pasantia_completa` exige los datos al salir de ese estado.
- La edición no cambia el estado del trámite.

## Contrato HTTP

Ambas rutas exigen autenticación habilitada, JWT válido, rol `ESTUDIANTE` y cambio de contraseña completado. Las respuestas usan `Cache-Control: no-store`.

### `GET /api/pasantias/mias/{id}`

Devuelve `200` con el detalle:

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | |
| `estado` | texto | Valor de `pasantia.estado`. |
| `editable` | booleano | `true` solo en `BORRADOR`. |
| `version` | entero | Se envía de vuelta al guardar. |
| `periodo` | texto | Nombre del período académico. |
| `entidad` | objeto o `null` | `identificacion`, `nombre`, `direccion`, `contactoNombre`, `contactoCorreo`, `contactoTelefono`. |
| `tutorEmpresarial`, `tutorAcademico` | texto o `null` | |
| `fechaInicio`, `fechaFin` | fecha ISO o `null` | |
| `horas` | entero o `null` | |
| `actualizadoEn` | fecha y hora ISO | |

Devuelve `404` si el trámite no existe o pertenece a otro estudiante. No se distingue entre ambos casos para no revelar trámites ajenos.

### `PUT /api/pasantias/mias/{id}`

Reemplaza los datos editables. El cuerpo tiene `version` (obligatoria) y los campos editables del detalle. Un campo ausente o `null` queda vacío.

| Campo | Validación |
|---|---|
| `version` | Obligatoria, mayor o igual a 0. |
| `entidad` | Opcional. Si se envía, `identificacion` (RUC o cédula, ver abajo) y `nombre` (hasta 200) son obligatorios; `direccion` hasta 250, `contactoNombre` hasta 150, `contactoCorreo` correo válido hasta 150, `contactoTelefono` hasta 30. |
| `tutorEmpresarial`, `tutorAcademico` | Hasta 150 caracteres. |
| `fechaInicio`, `fechaFin` | Si ambas existen, `fechaFin` debe ser posterior a `fechaInicio`. |
| `horas` | Mayor que 0. |

Los textos se recortan y un texto vacío se guarda como `null`.

| Respuesta | Caso |
|---|---|
| `200` | Guardado. Devuelve el detalle con la `version` nueva. Si nada cambió, devuelve el detalle sin incrementar la versión. |
| `400` | Datos inválidos (`ProblemDetail` de validación). |
| `404` | Trámite inexistente o ajeno. |
| `409` con `codigo = TRAMITE_NO_EDITABLE` | El trámite ya no está en `BORRADOR`. |
| `409` con `codigo = VERSION_DESACTUALIZADA` | Otra sesión guardó antes. El cliente debe recargar. |

## Entidad receptora

El estudiante escribe los datos de la entidad. Su identificación la distingue: el RUC (13 dígitos) o, si es una persona natural sin RUC, la cédula (10 dígitos).

- Si no existe una entidad con esa identificación, se crea con los datos enviados.
- Si ya existe, el trámite se asocia a ella y se conservan sus datos registrados. El estudiante no puede modificar una entidad compartida con otros trámites. El detalle devuelto muestra los datos registrados.

Validación (`IdentificacionEcuatoriana`):

- Cédula y RUC de persona natural: provincia 01–24 o 30, tercer dígito menor que 6 y dígito verificador módulo 10. El RUC añade un establecimiento distinto de `000`.
- RUC de sociedad (tercer dígito 9) o de entidad pública (6): provincia y establecimiento. No se comprueba su dígito verificador para no rechazar RUC reales.

Un dato inválido responde `400` con el mensaje en `detail` y cada campo en `errores`. La migración V10 hizo único el RUC; V13 renombra la columna a `identificacion` y admite 10 o 13 dígitos. Secretaría verifica la entidad al revisar la solicitud (T02/T03). La administración del catálogo queda para otra entrega.

## Concurrencia y auditoría

El guardado bloquea la fila del trámite (`SELECT … FOR UPDATE`), compara la `version` enviada y, si hay cambios, incrementa la versión y actualiza `actualizado_en`. La creación de la entidad usa `ON CONFLICT (identificacion)` para que dos guardados simultáneos con la misma identificación no la dupliquen.

Cada guardado con cambios registra `EDITAR_BORRADOR` en `auditoria`, con rol efectivo `ESTUDIANTE`, en la misma transacción.

## Pendiente de reglas institucionales

No se valida aún que las fechas caigan dentro del período (RN14/RN17) ni un mínimo o máximo de horas (RN21). Se aplicarán como guardas de envío (T01) cuando se confirmen los valores.

## Criterios de aceptación

1. El dueño consulta y guarda su borrador; la versión se incrementa y el estado sigue en `BORRADOR`.
2. Otro estudiante recibe `404` al consultar o guardar.
3. Un guardado con versión anterior recibe `409 VERSION_DESACTUALIZADA` y no cambia datos.
4. Un trámite fuera de `BORRADOR` recibe `409 TRAMITE_NO_EDITABLE`.
5. Fechas invertidas, RUC o cédula inválidos u horas no positivas reciben `400` sin cambios.
6. Dos borradores con la misma identificación comparten una sola entidad, sin modificarla.
7. Cada guardado con cambios deja un evento `EDITAR_BORRADOR`.
