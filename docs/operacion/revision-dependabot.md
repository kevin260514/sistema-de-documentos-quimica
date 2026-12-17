# Revisión de Dependabot

Revisado el 16 de diciembre de 2026 en GitHub. El resumen anterior hablaba de 14 PR abiertos; actualmente hay 13. Los PR #1 y #3–#6 ya están cerrados y sus versiones posteriores aparecen en PR nuevos. No se deben reabrir los anteriores.

## Orden sugerido

Revisar y aceptar de uno en uno, siempre comprobando que el CI de la rama `dev` quede verde después de cada merge:

1. Parches del frontend: [#33 oxlint](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/33), [#34 react-router-dom](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/34), [#35 @hookform/resolvers](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/35), [#37 @tanstack/react-query](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/37). Ejecutar lint, build y pruebas del frontend.
2. Acciones de CI: [#28 checkout](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/28), [#25 setup-node](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/25), [#30 setup-java](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/30). Revisar cambios mayores de versión y confirmar que los cuatro trabajos del workflow corran con las nuevas acciones.
3. Contenedores: [#26 nginx](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/26) y [#29 Node](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/29). Construir las imágenes y recorrer la demo. Node 26 también debe ser compatible con Vite, Oxlint y la versión usada en CI.
4. Cambios del framework: [#2 Spring Boot 4.2](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/2) y [#65 springdoc 3.3](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/65). Tratar ambos en una rama de actualización y validar autenticación, migraciones, API y Swagger; springdoc 3.3 está construido para Boot 4.2.

## Mantener Java 21

- [#24 Maven con Java 27](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/24) no coincide con el JDK 21 de `backend/pom.xml`.
- [#27 imagen Temurin 25](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/27) cambiaría el runtime del backend sin que el proyecto haya acordado pasar a Java 25.
- [#36 @types/node 26](https://github.com/kevin260514/sistema-de-documentos-quimica/pull/36) tampoco coincide con Node 22 del contenedor base vigente.

Cerrar esos tres PR y conservar Java 21/Node 22 mientras no se apruebe explícitamente la actualización coordinada del toolchain. Si se decide actualizarlo, cambiar en conjunto Maven, imagen runtime, `pom.xml`, Node de CI, contenedor y tipos TypeScript, y repetir la demo completa.

## Estado de validación

Este documento es una clasificación para orientar la revisión, no una aprobación de merge. Los checks de GitHub deben verificarse en cada PR justo antes del merge. La implementación local de pruebas frontend está en la rama `test/frontend-vitest`; hasta que se publique y fusione no forma parte de los checks de `dev`.
