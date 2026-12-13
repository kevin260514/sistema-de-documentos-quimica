# SPEC-016 Aval de la pasantía (T12, T13, T14; A01, A02, A03)

Con las evidencias aprobadas, Secretaría genera el aval en PDF. El Subdecanato lo imprime, lo firma a mano y sube el escaneo, y el trámite termina. Si el aval tiene un error, el Subdecanato lo rechaza con un motivo y Secretaría genera otro. La forma de firmar está en el [ADR 0002](../decisiones/0002-firma-manuscrita-escaneada.md).

## Transiciones

| Evento | Quién | Trámite | Aval |
|---|---|---|---|
| T12 / A01 | Secretaría | EVIDENCIAS_APROBADAS → AVAL_PENDIENTE_FIRMA | nuevo, PENDIENTE_FIRMA |
| T13 / A02 | Subdecanato | AVAL_PENDIENTE_FIRMA → FINALIZADA | FIRMADO |
| T14 / A03 | Subdecanato | AVAL_PENDIENTE_FIRMA → EVIDENCIAS_APROBADAS | RECHAZADO, con motivo |

T19 y A04 (Secretaría anula un aval en firma) y A05 (anular un aval firmado) quedan fuera de esta especificación.

## Reglas

- **Número único por año:** `AVAL-FQ-2026-001`. `contador_aval` bloquea la fila del año al incrementarla, así que dos avales simultáneos no repiten número y un rollback no deja huecos. La fecha y el año son los de Quito.
- **Texto configurable:** sale de la plantilla activa de mayor versión (`plantilla_documento`, tipo `AVAL`), con campos `{{numero}}`, `{{fecha}}`, `{{estudiante}}`, `{{cedula}}`, `{{carrera}}`, `{{entidad}}`, `{{identificacion_entidad}}`, `{{fecha_inicio}}`, `{{fecha_fin}}`, `{{horas}}` y `{{periodo}}`. Un campo desconocido es un error: no se emite un aval incompleto. La redacción inicial es **provisional**.
- **PDF:** A4 con Helvetica estándar, generado sin dependencias externas (`PdfDeTexto`). El sistema guarda el PDF generado (`ruta_borrador`, `hash_borrador`) y el escaneo firmado (`ruta_firmado`, `hash_firmado`), cada uno con su SHA-256.
- **Consistencia archivo y base:** si la transacción no se confirma, el PDF ya escrito se descarta.
- **Un aval vigente:** un trámite tiene a lo sumo un aval en firma o firmado (`ux_aval_uno_vigente`). Los rechazados quedan en el historial con su motivo, quién lo resolvió y cuándo (`resuelto_por`, `resuelto_en`).
- **Control de versiones:** cada acción lleva la versión del trámite que vio el usuario. Si otro la cambió antes, responde `409 VERSION_DESACTUALIZADA`. Si el trámite no está en el estado que la acción exige, responde `409 AVAL_NO_GENERABLE` o `409 AVAL_NO_PENDIENTE`.
- **Escaneo firmado:** debe ser un PDF dentro del tamaño máximo de archivo. Rechazar exige un motivo.
- **Auditoría:** `GENERAR_AVAL` (SECRETARIO), `FIRMAR_AVAL` y `RECHAZAR_AVAL` (SUBDECANO).

## API

| Método y ruta | Rol | Uso |
|---|---|---|
| `POST /api/secretaria/solicitudes/{id}/aval` `{ "version" }` | SECRETARIO | Genera el aval |
| `GET /api/secretaria/solicitudes/{id}/avales/{aval}/archivo` | SECRETARIO | Descarga el escaneo firmado si existe; si no, el PDF generado |
| `GET /api/subdecano/avales?page&size` | SUBDECANO | Avales en firma, el más antiguo primero |
| `GET /api/subdecano/tramites/{id}` | SUBDECANO | Expediente; `404` si el trámite no tiene avales |
| `GET /api/subdecano/tramites/{id}/documentos/{documento}/archivo` | SUBDECANO | Descarga un documento o una evidencia |
| `GET /api/subdecano/tramites/{id}/avales/{aval}/archivo` | SUBDECANO | Descarga el aval |
| `POST /api/subdecano/tramites/{id}/aval/firma` (multipart `archivo`, `version`) | SUBDECANO | Sube el escaneo firmado |
| `POST /api/subdecano/tramites/{id}/aval/rechazo` `{ "version", "motivo" }` | SUBDECANO | Rechaza el aval |
| `GET /api/pasantias/mias/{id}/aval/archivo` | ESTUDIANTE | Descarga el aval firmado del trámite propio |

- **Expediente:** agrega `avales`, del más reciente al más antiguo, con `numero`, `estado`, `generadoEn`, `resueltoEn` y `motivo`.
- **Bandeja de Secretaría:** cada fila trae `tarea` (`REVISAR_SOLICITUD`, `REVISAR_EVIDENCIAS` o `GENERAR_AVAL`) y `desde`, la fecha en que el trámite llegó a esa tarea. Sustituyen a `etapa` y `enviadaEn` de SPEC-015.

## Interfaz

- **Secretaría:** la bandeja muestra la columna Pendiente. En un trámite con las evidencias aprobadas, el expediente ofrece **Generar aval**, con confirmación; si el último aval fue rechazado, muestra su motivo.
- **Subdecanato:** ve la bandeja de avales pendientes. En el expediente descarga el aval y sube el escaneo firmado, o lo rechaza con un motivo.
- **Estudiante:** ve en qué punto está su aval; con el trámite finalizado, descarga el aval firmado.

## Criterios de aceptación

1. Generar el aval de un trámite con las evidencias aprobadas lo deja en `AVAL_PENDIENTE_FIRMA`, con un número `AVAL-FQ-AAAA-NNN` consecutivo en el año y un PDF con los datos del estudiante.
2. No se genera un aval sin las evidencias aprobadas, con otro aval en firma o con una versión desactualizada.
3. Firmar con un PDF deja el trámite en `FINALIZADA` y el aval en `FIRMADO`, y el estudiante lo descarga. Un archivo que no es PDF no cambia nada.
4. Rechazar exige un motivo, devuelve el trámite a `EVIDENCIAS_APROBADAS` y permite generar un aval nuevo con el siguiente número.
5. Solo el rol SUBDECANO usa `/api/subdecano`, y solo ve los trámites que tienen algún aval.
