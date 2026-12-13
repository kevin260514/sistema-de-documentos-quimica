# SPEC-018 Cancelar un trámite (T17) y anular un aval en firma (T19, A04)

Dos correcciones que antes solo se podían hacer en la base de datos.

## Cancelar un trámite (T17)

El estudiante desiste de su pasantía, o Secretaría cancela un trámite que no seguirá. El trámite queda en **CANCELADA**, que es un estado final.

- **Desde qué estados:** BORRADOR, ENVIADA, OBSERVADA, APROBADA y EVIDENCIAS_OBSERVADAS, según la matriz estructural. Con las evidencias en revisión o aprobadas, o con el aval en firma, primero hay que resolver eso.
- **Quién:** el estudiante, sobre su propio trámite, y Secretaría, sobre los trámites que se enviaron alguna vez.
- **Motivo obligatorio:** se guarda con quién canceló y cuándo (`cancelada_por`, `cancelada_en`, `motivo_cancelacion`), y el estudiante lo ve en el detalle.
- **Nuevo trámite:** un trámite cancelado ya no cuenta como activo (RN6), así que el estudiante puede crear otro.
- **Visibilidad:** Secretaría solo ve los trámites que se enviaron alguna vez (`enviada_en`). Un borrador cancelado sigue siendo privado del estudiante.
- **Auditoría:** `CANCELAR_TRAMITE`, con el rol de quien canceló.

## Anular un aval en firma (T19, A04)

Secretaría detecta un error en el aval que generó antes de que el Subdecanato lo firme y lo anula con un motivo.

- **Efecto:** el aval queda ANULADO y el trámite vuelve a EVIDENCIAS_APROBADAS, listo para generar otro aval con el número siguiente.
- **Igual que un rechazo (T14):** cambia solo quién lo decide. Se audita como `ANULAR_AVAL`.

## Avisos (SPEC-017)

Los avisos ahora saben quién hizo el cambio:

| Transición | Quién la hace | Recibe |
|---|---|---|
| → CANCELADA desde un trámite enviado | Estudiante | Secretaría: "Trámite cancelado" |
| → CANCELADA | Secretaría | Estudiante: "Trámite cancelado" |
| BORRADOR → CANCELADA | Estudiante | Nadie |
| AVAL_PENDIENTE_FIRMA → EVIDENCIAS_APROBADAS | Subdecanato | Secretaría: "Aval rechazado" |
| AVAL_PENDIENTE_FIRMA → EVIDENCIAS_APROBADAS | Secretaría | Subdecanato: "Aval anulado" |

## API

| Método y ruta | Rol | Respuesta |
|---|---|---|
| `POST /api/pasantias/mias/{id}/cancelacion` `{ "version", "motivo" }` | ESTUDIANTE | Detalle del trámite |
| `POST /api/secretaria/solicitudes/{id}/cancelacion` `{ "version", "motivo" }` | SECRETARIO | Expediente |
| `POST /api/secretaria/solicitudes/{id}/aval/anulacion` `{ "version", "motivo" }` | SECRETARIO | Expediente |

- **Errores:** sin motivo, `400`. Si el estado no lo permite, `409` con `TRAMITE_NO_CANCELABLE` o `AVAL_NO_PENDIENTE`. Si la versión es vieja, `409 VERSION_DESACTUALIZADA`.
- **Detalle del trámite:** agrega `cancelacion` (`{ motivo, canceladaEn, porSecretaria }`), que es `null` si no está cancelado.

## Interfaz

- **Estudiante:** sección **Cancelar trámite**, con el motivo y una confirmación. En un trámite cancelado ve el motivo, y en Mis trámites puede crear uno nuevo.
- **Secretaría:** en el expediente, **Cancelar trámite** cuando el estado lo permite y **Anular aval** cuando el aval está en firma.

## Criterios de aceptación

1. El estudiante cancela su trámite con un motivo: queda CANCELADA, con auditoría y aviso a Secretaría si ya lo había enviado, y puede crear un trámite nuevo.
2. Secretaría cancela un trámite enviado y el estudiante recibe el aviso. No puede cancelar un borrador: no lo ve.
3. No se cancela sin motivo, desde un estado que no lo permite, ni con una versión desactualizada.
4. Secretaría anula el aval en firma: el aval queda ANULADO, el trámite vuelve a EVIDENCIAS_APROBADAS, el Subdecanato recibe el aviso y se puede generar otro aval.
