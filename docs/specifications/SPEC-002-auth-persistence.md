
# SPEC-002 - Persistencia de autenticación mediante JPA

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-002 |
| Versión | 1.0 |
| Rama | feature/auth-persistence |
| Dependencia | SPEC-001 |
| Estado | En desarrollo |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Base de datos | PostgreSQL 16 |
| Persistencia | Spring Data JPA / Hibernate |

## 2. Objetivo

Implementar la capa de persistencia necesaria para el
módulo de autenticación, mediante entidades JPA y
repositorios compatibles con el esquema de base de
datos definido en SPEC-001.

La implementación deberá respetar las restricciones,
relaciones y tipos de datos existentes en PostgreSQL.

## 3. Alcance

### 3.1. Incluido

- Entidad Usuario.
- Enumerador AuthOrigen.
- Reutilización del enumerador Rol.
- Mapeo de la colección de roles del usuario.
- Entidad RefreshToken.
- Entidad ParametroSistema.
- Repositorio UsuarioRepository.
- Repositorio RefreshTokenRepository.
- Repositorio ParametroSistemaRepository.
- Pruebas automatizadas de persistencia.
- Validación del esquema mediante Hibernate.
- Pruebas de regresión.
- Documentación de resultados.

### 3.2. Excluido

- Implementación del inicio de sesión.
- Generación y validación de JWT.
- Implementación de AuthProvider.
- Servicios de hash de contraseñas.
- Rotación de refresh tokens.
- Controladores REST.
- Integración con el frontend.
- Resolución de suplencias.
- Autorización efectiva de operaciones.
- Modificaciones del esquema de base de datos.

## 4. Dependencias

La implementación depende de SPEC-001 y de las
migraciones existentes:

- V1__esquema_inicial.sql
- V2__migracion_identificadores_uuid.sql
- V3__esquema_autenticacion.sql

Los archivos de migraciones existentes no podrán
ser modificados.

## 5. Arquitectura de paquetes

    ec.edu.uce.fq.pasantias
    |
    |-- usuario
    |   |-- Rol.java
    |   |-- AuthOrigen.java
    |   |-- Usuario.java
    |   |-- UsuarioRepository.java
    |
    |-- auth
    |   |-- persistence
    |       |-- RefreshToken.java
    |       |-- RefreshTokenRepository.java
    |
    |-- parametro
        |-- ParametroSistema.java
        |-- ParametroSistemaRepository.java

Se mantendrá la organización modular por funcionalidad
existente en el proyecto.

## 6. Entidad Usuario

Tabla asociada: usuario.

### 6.1. Atributos

| Atributo Java | Tipo Java | Columna |
|---|---|---|
| id | UUID | id |
| cedula | String | cedula |
| nombres | String | nombres |
| apellidos | String | apellidos |
| correo | String | correo |
| passwordHash | String | password_hash |
| activo | boolean | activo |
| intentosFallidos | short | intentos_fallidos |
| bloqueadoHasta | Instant | bloqueado_hasta |
| creadoEn | Instant | creado_en |
| debeCambiarPassword | boolean | debe_cambiar_password |
| authOrigen | AuthOrigen | auth_origen |
| ultimoAcceso | Instant | ultimo_acceso |
| roles | Set de Rol | usuario_rol |

### 6.2. Reglas de persistencia

- El identificador será UUID generado en Java.
- La cédula será única.
- El correo se consultará sin distinguir mayúsculas.
- El hash de contraseña no deberá estar vacío.
- Los intentos fallidos no podrán ser negativos.
- El proveedor inicial será LOCAL.
- El cambio de contraseña será obligatorio por defecto.
- Los roles se almacenarán como cadenas.
- No se persistirán roles operativos del workflow.

## 7. Enumerador AuthOrigen

El enumerador representará el proveedor de identidad.

Valor admitido en el MVP:

- LOCAL

La incorporación de nuevos proveedores requerirá una
ampliación de la implementación y del esquema físico.

## 8. Gestión de roles

Se reutilizará el enumerador existente Rol:

- ESTUDIANTE
- SECRETARIO
- SUBDECANO
- ADMIN

Los roles se persistirán mediante ElementCollection
en la tabla usuario_rol.

El enumerador RolOperativo permanecerá independiente,
debido a su responsabilidad en las máquinas de estados.

El rol SISTEMA no podrá asignarse a cuentas de usuario.

La resolución del rol operativo se implementará en
una tarea posterior.

## 9. Entidad RefreshToken

Tabla asociada: refresh_token.

### 9.1. Atributos

| Atributo Java | Tipo Java |
|---|---|
| id | UUID |
| usuario | Usuario |
| tokenHash | String |
| emitidoEn | Instant |
| expiraEn | Instant |
| revocadoEn | Instant |
| ip | String |

### 9.2. Reglas

- Cada token estará asociado a un usuario.
- Se almacenará exclusivamente el hash SHA-256.
- No se almacenarán tokens originales.
- El hash será único.
- La expiración será posterior a la emisión.
- La revocación no podrá preceder a la emisión.
- La relación con Usuario utilizará carga diferida.
- No se permitirá la eliminación en cascada del usuario.

Un token será considerado temporalmente válido si:

- No se encuentra revocado.
- Su fecha de expiración es posterior al instante actual.

La validez completa de una sesión también dependerá
del estado del usuario y de las reglas del futuro
servicio de autenticación.

## 10. Entidad ParametroSistema

Tabla asociada: parametro_sistema.

### 10.1. Atributos

| Atributo Java | Tipo Java |
|---|---|
| clave | String |
| valor | String |
| descripcion | String |
| actualizadoPor | Usuario |
| actualizadoEn | Instant |

### 10.2. Reglas

- La clave será el identificador primario.
- El valor podrá ser nulo cuando el esquema lo permita.
- El usuario responsable de la modificación será opcional.
- Los parámetros de autenticación respetarán las
  restricciones definidas en PostgreSQL.

Parámetros iniciales:

- INTENTOS_BLOQUEO: 5.
- BLOQUEO_MIN: 15.

La auditoría de modificaciones se implementará
posteriormente en la capa de servicios.

## 11. Repositorios

### 11.1. UsuarioRepository

Responsabilidades:

- Buscar usuarios por UUID.
- Buscar usuarios por correo sin distinguir mayúsculas.
- Verificar la existencia de un correo.
- Verificar la existencia de una cédula.
- Recuperar usuarios junto con sus roles cuando sea necesario.
- Persistir modificaciones de usuarios.

### 11.2. RefreshTokenRepository

Responsabilidades:

- Buscar tokens por su hash.
- Recuperar sesiones asociadas a un usuario.
- Consultar tokens no revocados y no expirados.
- Persistir tokens.
- Proporcionar operaciones de revocación.

La rotación y la coordinación transaccional de sesiones
se implementarán en el servicio de autenticación.

### 11.3. ParametroSistemaRepository

Responsabilidades:

- Consultar parámetros mediante su clave.
- Recuperar parámetros existentes.
- Persistir modificaciones autorizadas desde los
  futuros servicios de administración.

## 12. Requisitos técnicos

- Utilizar Jakarta Persistence.
- Utilizar Spring Data JPA.
- Mantener Hibernate con ddl-auto: validate.
- No generar ni modificar tablas mediante Hibernate.
- Utilizar identificadores UUID generados en Java.
- Utilizar Instant para marcas temporales.
- Utilizar EnumType.STRING para enumeradores.
- Mantener relaciones de carga diferida.
- Evitar operaciones de cascada innecesarias.
- Evitar dependencias circulares.
- No incorporar Lombok.
- No exponer hashes de contraseña o tokens mediante DTO.
- No incluir información sensible en logs.
- Mantener las transacciones en la capa correspondiente.

## 13. Consideraciones de seguridad

El esquema de autenticación no constituye por sí mismo
un sistema de autenticación completo.

Las entidades no deberán implementar directamente
la generación de JWT ni la autenticación de usuarios.

Los repositorios deberán utilizar consultas
parametrizadas.

Los hashes de contraseña y tokens no deberán aparecer
en métodos toString, respuestas HTTP ni registros.

La revocación automática de tokens implementada
mediante triggers deberá considerarse al sincronizar
el contexto de persistencia de Hibernate.

## 14. Estrategia de pruebas

Se utilizarán:

- JUnit.
- Testcontainers.
- PostgreSQL 16.
- Flyway.
- Spring Data JPA.
- Hibernate.

Las pruebas deberán ejecutarse sobre una base
de datos aislada.

## 15. Criterios de aceptación

| ID | Criterio |
|---|---|
| CA-01 | Hibernate valida correctamente el esquema V3. |
| CA-02 | Se puede persistir y recuperar un usuario. |
| CA-03 | El identificador de usuario es UUID. |
| CA-04 | Los roles se almacenan y recuperan correctamente. |
| CA-05 | La búsqueda por correo ignora mayúsculas. |
| CA-06 | Se verifica la existencia de cédulas y correos. |
| CA-07 | Se puede persistir y recuperar un refresh token. |
| CA-08 | Los tokens expirados se excluyen de consultas de sesiones vigentes. |
| CA-09 | Los tokens revocados se excluyen de consultas de sesiones vigentes. |
| CA-10 | Se pueden consultar los parámetros P-09 y P-10. |
| CA-11 | Las restricciones de PostgreSQL permanecen operativas. |
| CA-12 | Las migraciones V1, V2 y V3 permanecen inalteradas. |
| CA-13 | Las 40 pruebas existentes continúan funcionando. |
| CA-14 | Las nuevas pruebas finalizan sin errores. |
| CA-15 | La documentación técnica se encuentra actualizada. |

## 16. Definición de terminado

La tarea se considerará completada cuando:

- Las entidades JPA estén implementadas.
- Los repositorios estén implementados.
- Hibernate valide el esquema existente.
- Las pruebas de persistencia sean exitosas.
- Las pruebas anteriores no presenten regresiones.
- No existan modificaciones ajenas al alcance.
- Los resultados estén documentados.
- Los commits estén organizados por responsabilidad.
- El Pull Request hacia dev haya sido revisado e integrado.

## 17. Riesgos identificados

| Riesgo | Mitigación |
|---|---|
| Incompatibilidad de tipos Java y PostgreSQL | Validación de Hibernate y pruebas reales. |
| Duplicidad de enumeradores | Reutilización de Rol existente. |
| Carga innecesaria de relaciones | FetchType.LAZY. |
| Exposición de información sensible | Encapsulamiento y DTO posteriores. |
| Estado desactualizado tras triggers | Control del contexto de persistencia. |
| Alteración accidental de migraciones | Flyway y auditoría de Git. |
| Condiciones de carrera en sesiones | Controles transaccionales en tareas posteriores. |

## 18. Resultado esperado

Una capa de persistencia estable y verificable,
compatible con el esquema PostgreSQL V3, que permita
desarrollar posteriormente los servicios de
autenticación y autorización.

La implementación no deberá alterar el comportamiento
actual de los módulos de pasantías ni de las
máquinas de estados.
