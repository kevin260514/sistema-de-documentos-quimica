
# SPEC-002 - Informe de implementación y validación

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-002 |
| Versión | 1.0 |
| Rama | feature/auth-persistence |
| Dependencia | SPEC-001 |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Base de datos | PostgreSQL 16 |
| Persistencia | Spring Data JPA / Hibernate |
| Estado | Implementado, pendiente de revisión del PR |

## 2. Objetivo

Implementar y validar la capa de persistencia del
módulo de autenticación, garantizando la compatibilidad
entre las entidades Java y el esquema PostgreSQL
establecido mediante las migraciones de SPEC-001.

## 3. Componentes implementados

### 3.1. Entidades y enumeradores

| Componente | Responsabilidad |
|---|---|
| AuthOrigen | Representación del proveedor de autenticación. |
| Usuario | Persistencia de usuarios y atributos de autenticación. |
| RefreshToken | Persistencia y estado de los tokens de renovación. |
| ParametroSistema | Persistencia de parámetros configurables. |
| Rol | Enumerador existente reutilizado para los roles de usuario. |

### 3.2. Repositorios

| Componente | Responsabilidad |
|---|---|
| UsuarioRepository | Consultas y persistencia de usuarios. |
| RefreshTokenRepository | Consultas y revocación de sesiones. |
| ParametroSistemaRepository | Acceso a parámetros configurables. |

### 3.3. Componentes de pruebas

- JpaIntegrationTestSupport.java
- UsuarioRepositoryTest.java
- RefreshTokenRepositoryTest.java
- ParametroSistemaRepositoryTest.java

## 4. Arquitectura implementada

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

La implementación mantiene una organización modular
por funcionalidad y separa la persistencia de los
futuros servicios de autenticación.

## 5. Decisiones arquitectónicas

- Generación de UUID desde Java.
- Uso de Instant para marcas temporales.
- Reutilización del enumerador Rol.
- Separación entre Rol y RolOperativo.
- Persistencia de roles mediante ElementCollection.
- Carga diferida mediante FetchType.LAZY.
- Recuperación selectiva de roles mediante EntityGraph.
- Consultas parametrizadas.
- Ausencia de operaciones de cascada innecesarias.
- Encapsulamiento mediante atributos privados.
- Operaciones de dominio con nombres descriptivos.
- Ausencia de dependencias adicionales como Lombok.
- Flyway como gestor exclusivo del esquema.
- Hibernate configurado para validar el esquema.

## 6. Validación del esquema

Las entidades implementadas corresponden a las
siguientes tablas:

- usuario
- usuario_rol
- refresh_token
- parametro_sistema

Se comprobó mediante Git que las migraciones V1,
V2 y V3 no presentan modificaciones respecto a dev.

La validación del esquema mediante Hibernate forma
parte de las pruebas de integración de Spring Boot.

## 7. Estrategia de pruebas

Las pruebas utilizan las siguientes tecnologías:

- JUnit.
- Spring Boot Test.
- Spring Data JPA.
- Hibernate.
- PostgreSQL 16.
- Testcontainers.
- Flyway.

Se implementó una clase de configuración compartida
para reutilizar el contenedor de PostgreSQL y las
propiedades del entorno de pruebas.

Las pruebas se ejecutan dentro de transacciones
que realizan rollback al finalizar cada escenario.

Los datos empleados son ficticios y no corresponden
a usuarios reales.

## 8. Inventario de pruebas automatizadas

| Clase | Cantidad prevista |
|---|---:|
| UuidMigrationTest | 7 |
| AuthSchemaMigrationTest | 15 |
| FlywayMigrationTest | 9 |
| MaquinasEstadosTest | 2 |
| EstadoPasantiaTest | 7 |
| UsuarioRepositoryTest | 14 |
| RefreshTokenRepositoryTest | 20 |
| ParametroSistemaRepositoryTest | 16 |
| Total | 90 |

### 8.1. Resumen

- Pruebas preexistentes: 40.
- Nuevas pruebas de SPEC-002: 50.
- Total previsto: 90.

La ejecución fue reportada como correcta durante
el proceso de desarrollo.

Los resultados definitivos deberán contrastarse con
los reportes generados por Maven Surefire antes de
aprobar el Pull Request.

### 8.2. Comando de ejecución

Desde la raíz del repositorio:

    mvn -f backend/pom.xml clean test

### 8.3. Ubicación de evidencias

    backend/target/surefire-reports/

## 9. Escenarios de validación

### 9.1. Persistencia de usuarios

- Creación y recuperación mediante UUID.
- Valores iniciales de autenticación.
- Búsqueda por cédula.
- Búsqueda por correo sin distinguir mayúsculas.
- Verificación de existencia de usuarios.
- Persistencia de múltiples roles.
- Recuperación selectiva de roles.
- Rechazo de cédulas duplicadas.
- Rechazo de correos duplicados.
- Desactivación de usuarios.
- Persistencia de intentos fallidos.

### 9.2. Persistencia de refresh tokens

- Creación y recuperación de tokens.
- Búsqueda mediante hash.
- Consulta de sesiones por usuario.
- Consulta de tokens vigentes.
- Exclusión de tokens expirados.
- Exclusión de tokens revocados.
- Exclusión de tokens con emisión futura.
- Revocación masiva de sesiones.
- Idempotencia de la revocación.
- Validación de fechas.
- Rechazo de hashes duplicados.
- Validación del formato del hash.

### 9.3. Integración con triggers

Se incorporaron pruebas para comprobar la revocación
automática de refresh tokens cuando:

- Se modifica el hash de contraseña.
- Se desactiva una cuenta.

También se comprueba que una actualización de datos
personales no provoque una revocación injustificada.

### 9.4. Persistencia de parámetros

- Recuperación de parámetros iniciales.
- Creación de parámetros generales.
- Actualización de valores.
- Registro del usuario responsable.
- Actualización de descripciones.
- Validación de valores numéricos.
- Rechazo de valores fuera de rango.
- Validación de valores nulos.
- Validación de fechas de actualización.

## 10. Principios de calidad

### 10.1. Clean Code

Se aplicaron los siguientes criterios:

- Nombres descriptivos.
- Métodos con responsabilidades específicas.
- Validaciones encapsuladas.
- Reutilización de métodos auxiliares.
- Reducción de duplicación innecesaria.
- Ausencia de código ajeno al alcance.
- Uso de constantes estructurales.
- Pruebas organizadas mediante el patrón AAA.

### 10.2. SOLID

La implementación separa las responsabilidades de
las entidades, repositorios y futuros servicios.

Se utilizan interfaces de repositorio para facilitar
la inversión de dependencias.

La aplicación completa de los principios SOLID
deberá revisarse conforme se incorporen nuevos
servicios y casos de uso.

## 11. Hallazgos técnicos

| ID | Hallazgo | Prioridad |
|---|---|---|
| H-01 | Control de concurrencia de intentos fallidos. | Alta |
| H-02 | Sincronización del contexto JPA con triggers. | Alta |
| H-03 | Prevención de exposición de hashes mediante serialización. | Alta |
| H-04 | Control de operaciones de eliminación. | Media |
| H-05 | Validación centralizada de parámetros. | Media |

Estos hallazgos deberán abordarse durante la
implementación de las capas de servicios y seguridad.

## 12. Limitaciones conocidas

La implementación actual no constituye un módulo
de autenticación funcional completo.

Permanecen pendientes:

- Interfaz AuthProvider.
- Proveedor de autenticación local.
- Servicio de hash de contraseñas.
- Configuración definitiva de BCrypt.
- Gestión transaccional de intentos fallidos.
- Bloqueo automático de cuentas.
- Generación y validación de JWT.
- Rotación de refresh tokens.
- Control de concurrencia.
- Protección CSRF para endpoints basados en cookies.
- Controladores REST.
- DTO de autenticación.
- Autorización mediante roles.
- Auditoría de eventos de autenticación.
- Integración con el frontend.

Las pruebas de persistencia no garantizan por sí
mismas la seguridad del sistema ni una cobertura
del 100 % del código.

## 13. Auditoría de Git

Se verificó que:

- La implementación se desarrolló en la rama
  feature/auth-persistence.
- La rama fue creada desde dev.
- Los cambios corresponden al alcance de SPEC-002.
- No se detectaron modificaciones en las migraciones
  existentes.
- Los nuevos componentes se mantienen separados de
  las funcionalidades de pasantías y workflow.

## 14. Conclusiones

Se implementó la capa de persistencia del módulo
de autenticación mediante Spring Data JPA e Hibernate.

Las entidades y repositorios proporcionan una base
para gestionar usuarios, roles, refresh tokens y
parámetros configurables.

Se incorporaron 50 nuevos escenarios de pruebas,
alcanzando un inventario previsto de 90 pruebas
automatizadas junto con las pruebas preexistentes.

La implementación establece las bases necesarias
para desarrollar el proveedor de autenticación
local y los servicios de seguridad del sistema.

La aprobación definitiva queda sujeta a la revisión
de evidencias y del Pull Request hacia dev.
