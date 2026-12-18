# Cambios

Este archivo sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa [versionado semántico](https://semver.org/lang/es/). Cada versión estable se publica en `main` con su etiqueta `vX.Y.Z`.

## [Sin publicar]

### Identidad de Ingeniería Química y bandejas con búsqueda (SPEC-022)

- Paleta y escudo de la Facultad de Ingeniería Química en toda la interfaz, con el escudo difuminado de fondo y botones de regreso visibles.
- Ruta del trámite: los pasos, en cuál está y a quién le toca actuar, para el estudiante, Secretaría y el Subdecanato.
- Bandeja de Secretaría con buscador, filtros por tarea con contador y días de espera.
- Avales del Subdecanato con buscador y filtros por estado: pendientes, firmados, rechazados, anulados o todos.
- Aval en PDF con membrete y escudo, texto justificado, raya de firma, número de página y el semestre del estudiante.

### Controles contra el fraude (SPEC-021)

- No se envía una solicitud con más horas de las que caben en sus días (8 por día por defecto, configurable con `PASANTIA_MAX_HORAS_DIARIAS`) ni con fechas que se cruzan con otra pasantía del mismo estudiante.
- Las evidencias se envían y el aval se genera solo desde la fecha de fin de la pasantía.
- Secretaría ve alertas en el expediente cuando un mismo PDF se subió como varios documentos o es idéntico al de otro estudiante.
- En el expediente, el enlace de regreso lleva a la búsqueda de trámites si se llegó desde ahí.
- Corregido el aviso de React por claves repetidas en la página del trámite del estudiante.

## [0.2.0] - 2026-12-13

### Identidad visual de la UCE

- Colores tomados del escudo: azul institucional en la barra y los botones principales, filete dorado, verde para lo finalizado y rojo para las acciones que no se deshacen.
- Tipografías Source Serif 4 (títulos) y Source Sans 3 (interfaz), incluidas en la aplicación para funcionar sin internet.
- Pantalla de ingreso nueva, etiqueta de color para el estado de cada trámite y monograma FQ como favicon.
- Los estilos de botones, campos y pestañas quedan en un solo lugar (`components/estilos.ts`); se quitaron las copias locales.
- Administración usa las mismas pestañas que Secretaría.
- El script `demo-frontend.ps1` reinstala las dependencias cuando cambia `package-lock.json`.

## [0.1.0] - 2026-12-13

Primera versión estable: el trámite de pasantía completo, desde la solicitud del estudiante hasta el aval firmado, con sus excepciones. **Datos ficticios únicamente**: los controles de producción (HTTPS verificado, respaldos, suplencias) están pendientes.

### Cuentas y seguridad

- Inicio de sesión con JWT de corta duración y renovación con refresh token rotativo; cierre de sesión y revocación al cambiar roles (SPEC-004 a SPEC-008).
- Bloqueo temporal tras intentos fallidos y cambio obligatorio de la contraseña temporal.
- Administración de cuentas: alta con rol inicial, edición de datos, estado, roles, restablecimiento de contraseña e historial auditado.
- Administración de carreras, períodos académicos y fichas de estudiante (SPEC-013).
- Auditoría de solo inserción con actor y rol efectivo en cada acción (RN30).

### Trámite del estudiante

- Borrador de la solicitud con la entidad receptora identificada por RUC o cédula (SPEC-009).
- Documentos de la solicitud en PDF, con nombre seguro y tamaño máximo (SPEC-010).
- Envío a Secretaría (T01) y reenvío tras una observación (T04) (SPEC-011, SPEC-014).
- Evidencias de la pasantía: subir, enviar y reenviar (T06, T10) (SPEC-015).
- Descarga del aval firmado.
- Cancelación del trámite con motivo (T17); después se puede empezar otro (SPEC-018).

### Secretaría

- Bandeja de lo que espera una acción y expediente completo del trámite (SPEC-012).
- Aprobar u observar la solicitud (T02, T03) y las evidencias (T08, T09).
- Generar el aval en PDF con numeración anual (T12), anularlo antes de la firma (T19, A04) y cancelar trámites (T17) (SPEC-016, SPEC-018).
- Búsqueda de todos los trámites enviados por estudiante, cédula, entidad, estado y período (SPEC-019).

### Subdecanato

- Avales pendientes de firma: descargar, firmar a mano y subir el escaneado (T13), o rechazar con motivo (T14) (SPEC-016, ADR 0002).

### Avisos y plazos

- Aviso en el sistema y por correo en cada cambio de estado, con bandeja de salida y reintentos (SPEC-017).
- Plazo de 15 días para corregir un trámite observado, aviso 3 días antes y vencimiento automático (T05, T11) (SPEC-020).

### Pendiente para próximas versiones

- Suplencias de Secretaría y Subdecanato (RN28) y doble autorización (T15, T18, A05).
- Plazo de entrega de evidencias (T07) y demás parámetros institucionales por confirmar con la Facultad.
- HTTPS verificado, respaldos cifrados y manuales de usuario.
- Firma electrónica PAdES (Fase 2).

[0.2.0]: https://github.com/kevin260514/sistema-de-documentos-quimica/releases/tag/v0.2.0
[0.1.0]: https://github.com/kevin260514/sistema-de-documentos-quimica/releases/tag/v0.1.0
