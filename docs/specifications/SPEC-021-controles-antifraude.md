# SPEC-021 Controles contra el fraude

En una prueba con datos ficticios, el sistema dejó pasar tres cosas:

- Evidencias y un aval fechados antes de que empezara la pasantía: el aval del 13 de diciembre certificaba del 17 al 19.
- 5 horas en 2 días sin control.
- El mismo PDF subido como todos los documentos.

Esta especificación cierra lo que el sistema puede comprobar por sí solo y avisa a Secretaría de lo que requiere criterio humano.

## Reglas que impiden enviar

Se calculan con los faltantes de siempre (`faltantesParaEnviar`). El estudiante los ve antes de enviar, y el envío responde `422` con la misma lista.

- **Horas imposibles (solicitud):** las horas no pueden superar los días de la pasantía, contando el primero y el último, por el máximo diario. El máximo es 8 por defecto. No hay mínimo, porque quien estudia y hace la pasantía a la vez puede dedicarle pocas horas al día.
  - Mensaje: "Horas: como máximo 16 para 2 días de pasantía (8 por día)".
- **Fechas que se cruzan (solicitud):** el período no puede compartir días con otra pasantía del mismo estudiante.
  - No cuentan los borradores ni los trámites cancelados o vencidos, porque esas pasantías no se realizaron.
  - Mensaje: "Las fechas se cruzan con tu pasantía del … al … en {entidad}".
- **Pasantía en curso (evidencias):** las evidencias se envían desde la fecha de fin, porque antes no hay informe final ni certificado que presentar.
  - Mensaje: "Podrás enviar las evidencias desde el {fecha}, cuando termine la pasantía".

Las fechas se comparan con el día de hoy en Ecuador (`America/Guayaquil`), igual que las del aval.

## Aval

Generar el aval de una pasantía cuya fecha de fin aún no llega responde `409` con `codigo` `PASANTIA_EN_CURSO`. Es la segunda barrera: cubre los trámites que ya tenían las evidencias aprobadas antes de este cambio.

## Alertas para Secretaría

El expediente (`GET /api/secretaria/solicitudes/{id}`) trae `alertas`. La pantalla las muestra antes de las acciones, bajo el título "Revisa estos documentos antes de decidir".

- `MISMO_ARCHIVO`: un mismo PDF se subió como dos o más documentos del trámite.
- `ARCHIVO_DE_OTRO_ESTUDIANTE`: un documento es idéntico a uno del trámite enviado de otro estudiante. La alerta nombra al estudiante y el período.

Notas:

- Las alertas no bloquean nada. Dos archivos se consideran iguales si tienen el mismo SHA-256, que ya se guardaba al subir. Si hay una explicación válida, solo una persona puede juzgarla.
- Solo se compara la versión vigente de cada documento. Un archivo corregido deja de alertar.
- Los borradores de otros estudiantes no se comparan, porque siguen siendo privados.
- Tampoco alerta volver a presentar un archivo propio de un trámite anterior.

## Configuración

| Propiedad | Variable de entorno | Valor por defecto |
|---|---|---|
| `app.tramite.max-horas-diarias` | `PASANTIA_MAX_HORAS_DIARIAS` | 8 (entre 1 y 24) |

## Migración V20

Crea el índice `ix_documento_hash`, que permite buscar los archivos idénticos sin recorrer toda la tabla de documentos.

## Fuera de alcance

- **Documentos alterados:** el sistema no puede saber si un PDF fue editado. El certificado de la entidad sigue requiriendo la revisión de Secretaría.
- **Archivos casi iguales:** el hash solo detecta copias exactas. Un PDF vuelto a guardar o con un cambio mínimo no se detecta.

## Pruebas

1. Más horas de las que caben no se envían; pocas horas al día sí.
2. Las fechas cruzadas con una pasantía finalizada impiden enviar. Si esa pasantía se cancela, ya no.
3. Las fechas de otro estudiante no importan.
4. Las evidencias de una pasantía en curso no se envían. Una vez terminada, sí.
5. El aval de una pasantía en curso responde `PASANTIA_EN_CURSO` y no cambia el trámite.
6. Alertas:
   - Avisa del mismo archivo en varios documentos y del archivo idéntico al de otro estudiante.
   - No avisa por versiones anteriores, borradores ajenos ni archivos propios de un trámite anterior.
