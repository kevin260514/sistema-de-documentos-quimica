# SPEC-017 Notificaciones (RN31)

Cada cambio de estado del trámite avisa a quien debe actuar o a quien le interesa. El aviso queda en el sistema y además se envía por correo.

## Quién recibe cada aviso

| El trámite pasa a | Desde | Recibe | Asunto |
|---|---|---|---|
| ENVIADA | BORRADOR u OBSERVADA | Secretaría | Solicitud por revisar |
| APROBADA | ENVIADA | Estudiante | Solicitud aprobada |
| OBSERVADA | ENVIADA | Estudiante | Solicitud observada |
| EVIDENCIAS_ENVIADAS | APROBADA o EVIDENCIAS_OBSERVADAS | Secretaría | Evidencias por revisar |
| EVIDENCIAS_APROBADAS | EVIDENCIAS_ENVIADAS | Estudiante | Evidencias aprobadas |
| EVIDENCIAS_OBSERVADAS | EVIDENCIAS_ENVIADAS | Estudiante | Evidencias observadas |
| AVAL_PENDIENTE_FIRMA | EVIDENCIAS_APROBADAS | Subdecanato | Aval por firmar |
| EVIDENCIAS_APROBADAS | AVAL_PENDIENTE_FIRMA | Secretaría | Aval rechazado |
| FINALIZADA | AVAL_PENDIENTE_FIRMA | Estudiante | Aval firmado |

- **Secretaría y Subdecanato:** reciben el aviso todas las cuentas activas con ese rol.
- **Estudiante:** recibe el aviso el dueño del trámite.
- **Contenido del mensaje:** dice qué pasó y qué hacer. Los de Secretaría y del Subdecanato nombran al estudiante.

## Reglas

- **Mismo momento que el cambio:** el aviso se registra en la misma transacción que el cambio de estado. Si el cambio se deshace, no queda aviso; si se confirma, el aviso existe.
- **Correo diferido:** el correo no se envía dentro de esa transacción. Una tarea programada (`app.notificaciones.envio-cron`, cada minuto por defecto) toma los avisos con el correo pendiente y los envía. Así un servidor de correo caído no bloquea el trámite.
- **Reintentos:** un envío fallido se reintenta hasta `app.notificaciones.max-intentos` veces (5 por defecto) y después queda `FALLIDO`. El aviso en el sistema sigue disponible.
- **Envíos simultáneos:** la tarea bloquea las filas que toma (`FOR UPDATE SKIP LOCKED`), así que dos instancias no envían el mismo correo.
- **Contenido del correo:** asunto y mensaje del aviso, más el enlace a la aplicación (`app.notificaciones.url-aplicacion`).
- **Privacidad:** cada usuario solo ve y marca sus propios avisos.

## API

Para cualquier cuenta autenticada con la contraseña ya cambiada:

| Método y ruta | Uso |
|---|---|
| `GET /api/notificaciones?page&size` | Avisos del usuario, del más reciente al más antiguo, con `noLeidas` |
| `POST /api/notificaciones/{id}/lectura` | Marca un aviso como leído (`204`) |
| `POST /api/notificaciones/lectura` | Marca todos como leídos (`204`) |

Cada aviso trae `id`, `asunto`, `mensaje`, `tramite`, `rol` (el rol con el que se debe abrir el trámite), `leida` y `creadaEn`.

## Interfaz

- **Encabezado:** el enlace **Avisos** muestra cuántos hay sin leer y se actualiza cada minuto.
- **Página de avisos:** lista los avisos; **Abrir** marca el aviso como leído y lleva a la pantalla del trámite que corresponde al rol. También permite marcar todos como leídos.

## Demo local

`scripts/demo-backend.ps1` arranca también Mailpit. Los correos se ven en http://localhost:8025, sin enviarse a nadie.

## Criterios de aceptación

1. Cada transición de la tabla crea un aviso para cada destinatario, en la misma transacción.
2. La tarea de envío manda el correo de los avisos pendientes y los marca `ENVIADO`. Si falla, suma un intento y, al llegar al máximo, los marca `FALLIDO`.
3. Un usuario solo ve y marca sus avisos; el contador de no leídos baja al marcarlos.
4. Una cuenta inactiva no recibe avisos de su rol.
