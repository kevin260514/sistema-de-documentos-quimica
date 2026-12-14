# SPEC-020 Plazo para corregir y vencimiento (T05, T11)

Hasta ahora un trámite observado podía quedarse así para siempre. Desde esta versión el estudiante tiene un plazo para corregir y reenviar. Si no lo hace, el trámite vence:

- T05: `OBSERVADA → VENCIDA`.
- T11: `EVIDENCIAS_OBSERVADAS → VENCIDA`.

En ambas transiciones el actor es SISTEMA.

## Reglas

- **Plazo:** 15 días naturales desde que Secretaría observa la etapa. Se guarda en el trámite (`plazo_correccion`) al observar. Si la configuración cambia después, los plazos ya dados no se mueven.
- **Aviso previo:** cuando faltan 3 días o menos, el estudiante recibe una sola vez el aviso "Plazo por vencer" con la fecha y la hora límite. Se registra en `plazo_avisado_en`.
- **Vencimiento:** al cumplirse el plazo, el trámite pasa a `VENCIDA`, que es un estado final. El estudiante recibe el aviso "Trámite vencido" y puede crear un trámite nuevo, porque uno vencido ya no cuenta como activo (RN6). La auditoría registra `VENCER_TRAMITE` con el rol SISTEMA y sin usuario.
- **Reenvío fuera de plazo:** se rechaza con `409 PLAZO_VENCIDO` aunque la tarea aún no haya pasado. La comprobación va en el mismo UPDATE que envía, así que no hay carreras entre la tarea y el estudiante.
- **Salir de observado:** al reenviar o cancelar, el plazo se borra. En `VENCIDA` se conserva para mostrar cuándo venció.
- **Coherencia en la base:** la restricción `ck_pasantia_plazo_correccion` exige plazo en los estados observados y lo prohíbe fuera de ellos, salvo en `VENCIDA`.

## Tarea programada

Corre cada hora, al minuto 5 (hora de Ecuador). Primero avisa los plazos próximos y luego vence los cumplidos, por lotes. Toma las filas con `FOR UPDATE SKIP LOCKED`, así que dos instancias del backend no procesan el mismo trámite.

## Configuración

| Propiedad | Variable de entorno | Valor por defecto |
|---|---|---|
| `app.plazos.dias-correccion` | `PLAZO_DIAS_CORRECCION` | 15 |
| `app.plazos.dias-aviso` | `PLAZO_DIAS_AVISO` | 3 |
| `app.plazos.cron` | `PLAZOS_CRON` | `0 5 * * * *`; `-` la desactiva |

## Migración V18

- Agrega `plazo_correccion` y `plazo_avisado_en`, la restricción de coherencia y un índice parcial para la tarea.
- **Trámites ya observados:** reciben 15 días desde su última observación. Para que ninguno venza sin aviso al desplegar, el plazo nunca queda a menos de 3 días.

## API

El detalle del trámite (`/api/pasantias/mias/{id}`) y el expediente de Secretaría incluyen `plazoCorreccion`. Trae la fecha límite si el trámite está observado, la fecha en que venció si está en `VENCIDA`, y `null` en cualquier otro estado.

## Pantallas

- **Estudiante:** ve la fecha límite junto a la observación. Si el trámite venció, se le indica cuándo y que puede crear otro.
- **Secretaría:** ve en el expediente hasta cuándo tiene el estudiante para corregir, o cuándo venció.

## Fuera de alcance

T07 (`APROBADA → VENCIDA`, por no subir evidencias a tiempo) sigue sin aplicarse. Depende de un plazo institucional para la entrega de evidencias que aún no está definido.

## Pruebas

1. Observar abre un plazo de 15 días que el estudiante ve en el detalle.
2. Con 3 días o menos se avisa una sola vez; con 4 días todavía no.
3. Al cumplirse el plazo el trámite vence: avisa, audita con SISTEMA y el estudiante puede crear otro trámite.
4. Las evidencias observadas también vencen (T11).
5. Reenviar a tiempo borra el plazo; reenviar tarde responde `PLAZO_VENCIDO`.
6. Cancelar un trámite observado borra su plazo.
