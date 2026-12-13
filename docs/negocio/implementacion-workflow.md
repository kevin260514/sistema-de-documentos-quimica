# Implementación inicial del workflow

La matriz estructural está implementada y sus transiciones quedan pendientes de conectar con los casos de uso.

La pantalla Mis trámites ya consulta los expedientes propios del estudiante, incluido su estado y la observación vigente. El acceso requiere sesión y rol de estudiante. También permite crear un borrador para el período activo. El estudiante completa el borrador (entidad receptora, tutores, fechas y horas) y lo guarda por partes, sin cambiar su estado ([SPEC-009](../specifications/SPEC-009-editar-borrador.md)). También adjunta los documentos de la solicitud en PDF, con versiones; los tipos son configurables y la lista inicial es provisional ([SPEC-010](../specifications/SPEC-010-documentos-solicitud.md)). Con el borrador completo, el estudiante lo envía a Secretaría (T01); desde entonces no puede modificarlo ([SPEC-011](../specifications/SPEC-011-enviar-solicitud.md)). Secretaría revisa las solicitudes enviadas desde su bandeja y las aprueba (T02) u observa con comentario (T03) ([SPEC-012](../specifications/SPEC-012-revision-secretaria.md)). Si la solicitud queda observada, el estudiante ve el comentario, corrige datos o documentos y la reenvía (T04, [SPEC-014](../specifications/SPEC-014-reenvio-tras-observacion.md)). Con la solicitud aprobada, el estudiante sube y envía sus evidencias, y Secretaría las aprueba u observa con el mismo ciclo (T06, T08, T09 y T10, [SPEC-015](../specifications/SPEC-015-evidencias.md)). El administrador mantiene las carreras, los períodos académicos y la ficha (carrera y nivel) de cada estudiante, requisitos para crear un borrador ([SPEC-013](../specifications/SPEC-013-datos-academicos.md)). Consulta el [contrato de la API](../api/mis-tramites.md) y la [guía de entrega](entrega-avance-pasantias.md).

- T01–T14, T16, T17 y T19: matriz estructural de estados y roles.
- T15/T18 y A05: denegadas hasta implementar casos de uso excepcionales.
- A01–A04: matriz estructural. A01 usa origen nulo exclusivamente para creación.
- RolOperativo debe derivarse de identidad autenticada y suplencia vigente, jamás de un campo enviado por cliente.
- Ninguna matriz autoriza por sí sola operaciones HTTP ni cambia datos. Antes de integrarla: propiedad RN3, elegibilidad RN5, RN6, plazos RN14/RN17, horas RN21, aval vigente RN22, doble control RN27, suplencias RN28, auditoría RN30 y notificaciones RN31.
- T13/A02, T14/A03, T19/A04 y T15/A05 deben ejecutarse atómicamente, con control de concurrencia y persistencia.
- Pruebas JUnit exhaustivas para la matriz estructural; ejecutar Maven/CI antes de merge. No constituyen cobertura completa de CA-14.
- Pendiente: inventario de migraciones existentes, esquema Flyway, guardas, servicios de aplicación, autorización y pruebas de integración.
