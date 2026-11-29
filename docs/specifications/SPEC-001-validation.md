
# SPEC-001 - Informe de implementación y validación

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-001 |
| Rama de implementación | feature/auth-database-schema |
| Base de datos | PostgreSQL 16 |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Herramienta de migración | Flyway |
| Herramientas de pruebas | JUnit y Testcontainers |
| Estado | Implementado y validado en desarrollo |

## 2. Alcance de la implementación

La implementación establece la infraestructura de base de
datos necesaria para el desarrollo del módulo de autenticación.

El alcance comprende:

- Migración de identificadores BIGINT a UUID.
- Conservación de los registros existentes.
- Migración de las relaciones mediante claves foráneas.
- Mapeo histórico de identificadores.
- Identificadores independientes para estudiantes.
- Incorporación de atributos de autenticación.
- Persistencia de refresh tokens.
- Parámetros configurables de seguridad.
- Revocación automática de refresh tokens.
- Restricciones e índices de base de datos.
- Pruebas automatizadas de integración.

## 3. Historial de migraciones

| Versión | Descripción | Checksum | Estado |
|---|---|---|---|
| V1 | Esquema inicial | 1748545568 | Exitosa |
| V2 | Migración de identificadores UUID | 1443182610 | Exitosa |
| V3 | Esquema de autenticación | -271329086 | Exitosa |

Las tres migraciones fueron aplicadas correctamente en
la base de datos del entorno local de desarrollo.

Los archivos de migraciones previamente aplicadas deben
permanecer inmutables.

Cualquier modificación posterior del esquema deberá
realizarse mediante una nueva migración de Flyway.

## 4. Migración de identificadores UUID

La migración V2 convierte los identificadores aplicables
de BIGINT a UUID, conservando los registros existentes
y sus relaciones.

### 4.1. Funcionalidades implementadas

- Claves primarias UUID.
- Claves foráneas UUID.
- Identificadores generados desde la aplicación.
- Mapeo histórico de identificadores.
- Identificadores independientes para estudiantes.
- Conservación de restricciones de negocio existentes.
- Conservación de mecanismos de inmutabilidad.

### 4.2. Validación manual

Se realizaron las siguientes pruebas:

- Migración sobre una base de datos vacía.
- Migración sobre una base de datos poblada.
- Conservación de 22 registros existentes.
- Validación de 20 mapeos históricos de identificadores.
- Verificación de integridad referencial.
- Verificación de restricciones de negocio.
- Verificación de mecanismos de inmutabilidad.
- Pruebas de reproducibilidad de la migración.
- Integración con Flyway.

Durante una ejecución inicial de la migración sobre una
base poblada se presentó un error.

Las ejecuciones posteriores y las pruebas de
reproducibilidad finalizaron correctamente.

La causa exacta del error inicial no pudo determinarse
de manera concluyente.

## 5. Esquema de autenticación

La migración V3 amplía el esquema existente para soportar
el futuro módulo de autenticación y gestión de sesiones.

### 5.1. Nuevos atributos de usuario

| Atributo | Descripción |
|---|---|
| debe_cambiar_password | Indica si el usuario debe cambiar su contraseña. |
| auth_origen | Identifica el proveedor de autenticación. |
| ultimo_acceso | Registra el último inicio de sesión exitoso. |

También se amplió la longitud del campo password_hash
a 255 caracteres para admitir distintos formatos de hash.

### 5.2. Nuevas tablas

| Tabla | Responsabilidad |
|---|---|
| refresh_token | Almacenar y gestionar los hashes de los tokens de renovación. |
| parametro_sistema | Almacenar los parámetros configurables del sistema. |

### 5.3. Restricciones de seguridad

- Los intentos fallidos no pueden ser negativos.
- Validación del proveedor de autenticación.
- Los hashes de contraseña no pueden estar vacíos.
- Los hashes de refresh tokens deben ser únicos.
- Validación del formato hexadecimal SHA-256.
- Validación de fechas de expiración.
- Validación de fechas de revocación.
- Integridad referencial entre usuarios y tokens.

### 5.4. Revocación automática de sesiones

Los refresh tokens se revocan automáticamente cuando:

1. Se modifica el hash de contraseña de un usuario.
2. Se desactiva una cuenta de usuario activa.

Este comportamiento se implementa mediante la función
revocar_sesiones_usuario() y el trigger
tg_usuario_revocar_sesiones de PostgreSQL.

La invalidación de los tokens de acceso y la gestión
de sesiones concurrentes requieren controles adicionales
en la capa de aplicación.

## 6. Parámetros de autenticación

| Código | Parámetro | Valor inicial |
|---|---|---:|
| P-09 | INTENTOS_BLOQUEO | 5 |
| P-10 | BLOQUEO_MIN | 15 |

Estos valores corresponden a los parámetros provisionales
establecidos en la especificación técnica del proyecto.

La estructura permite modificar estos valores sin
necesidad de cambiar el código fuente, una vez implementada
la lógica correspondiente en el backend.

## 7. Estrategia de pruebas automatizadas

Las pruebas automatizadas de base de datos utilizan:

- JUnit.
- Testcontainers.
- PostgreSQL 16.
- Flyway.
- JDBC.

Testcontainers permite crear instancias temporales de
PostgreSQL para ejecutar las pruebas en entornos aislados.

Flyway ejecuta las migraciones correspondientes y JUnit
comprueba los resultados mediante aserciones.

JDBC permite interactuar directamente con PostgreSQL
sin depender de las futuras entidades JPA.

Las pruebas no modifican la base de datos principal
del entorno de desarrollo.

## 8. Resultados de las pruebas automatizadas

| Clase de prueba | Pruebas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| UuidMigrationTest | 7 | 0 | 0 | 0 |
| AuthSchemaMigrationTest | 15 | 0 | 0 | 0 |
| FlywayMigrationTest | 9 | 0 | 0 | 0 |
| MaquinasEstadosTest | 2 | 0 | 0 | 0 |
| EstadoPasantiaTest | 7 | 0 | 0 | 0 |
| Total | 40 | 0 | 0 | 0 |

### 8.1. Comando de ejecución

Desde el directorio backend:

    mvn clean test

### 8.2. Resumen de resultados

- Nuevas pruebas de integración: 31.
- Pruebas preexistentes: 9.
- Total de pruebas ejecutadas: 40.
- Pruebas exitosas: 40.
- Pruebas fallidas: 0.
- Errores: 0.
- Pruebas omitidas: 0.
- Porcentaje de pruebas exitosas: 100 %.

Fuente de evidencia: reportes generados por Maven Surefire.

### 8.3. Ubicación de los reportes

    backend/target/surefire-reports/

Los reportes son generados automáticamente durante
la ejecución de las pruebas.

## 9. Respaldo y recuperación

Se realizaron respaldos de la base de datos principal
antes de aplicar las migraciones V2 y V3, según la
confirmación durante el proceso de implementación.

Los archivos de respaldo se almacenaron fuera del
repositorio Git para evitar su publicación accidental.

Las migraciones fueron previamente verificadas en
bases de datos aisladas antes de su aplicación en
el entorno principal de desarrollo.

## 10. Criterios de aceptación

| Criterio | Estado |
|---|---|
| Migración de identificadores UUID | Cumple |
| Mapeo histórico de identificadores | Cumple |
| Conservación representativa de datos | Cumple |
| Creación del esquema de autenticación | Cumple |
| Restricciones de refresh tokens | Cumple |
| Inicialización de parámetros de seguridad | Cumple |
| Revocación automática de refresh tokens | Cumple |
| Validación de migraciones con Flyway | Cumple |
| Pruebas automatizadas de integración | Cumple |
| Pruebas de regresión existentes | Cumple |

## 11. Limitaciones conocidas

La implementación actual proporciona la infraestructura
de persistencia necesaria para la autenticación, pero
no constituye un servicio de autenticación completo.

Las siguientes funcionalidades permanecen pendientes:

- Entidades de autenticación mediante JPA.
- Repositorios de autenticación.
- Interfaz AuthProvider.
- Servicio de autenticación local.
- Servicio de hash de contraseñas.
- Generación y validación de JWT.
- Invalidación de tokens de acceso.
- Rotación de refresh tokens.
- Pruebas de concurrencia en la gestión de sesiones.
- Endpoints REST de autenticación.
- Integración de autenticación con el frontend.
- Cobertura automatizada completa de conservación de datos.
- Auditoría de modificaciones de parámetros.
- Separación de privilegios de base de datos en producción.
- Validación del despliegue en producción.

El éxito de las pruebas actuales no implica una cobertura
del 100 % del código ni garantiza que el sistema esté
preparado para producción.

## 12. Conclusiones

Se implementó y validó la infraestructura de base de
datos necesaria para el módulo de autenticación del
Sistema de Gestión de Pasantías de la Facultad de
Química de la Universidad Central del Ecuador.

Las migraciones V2 y V3 fueron aplicadas correctamente
mediante Flyway, incorporando identificadores UUID,
restricciones de integridad, persistencia de sesiones
y parámetros configurables de seguridad.

Las 40 pruebas automatizadas finalizaron sin fallos,
errores ni omisiones, proporcionando evidencia de la
estabilidad del esquema en los escenarios evaluados.

La implementación establece una base de persistencia
para continuar con el desarrollo de los servicios de
autenticación, autorización y gestión de sesiones.
