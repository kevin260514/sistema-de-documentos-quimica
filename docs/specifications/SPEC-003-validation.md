
# SPEC-003 - Informe de implementación y validación

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-003 |
| Versión | 1.0 |
| Rama | feature/auth-provider |
| Dependencias | SPEC-001 y SPEC-002 |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Base de datos | PostgreSQL 16 |
| Seguridad | Spring Security |
| Fecha de validación | 29/11/2026 |
| Estado | Implementado y validado mediante pruebas |

## 2. Objetivo

Implementar y validar un proveedor de autenticación
local mediante una arquitectura extensible, aplicando
los principios SOLID, Clean Code y la metodología SDD.

La implementación permite verificar las credenciales
de usuarios registrados en PostgreSQL sin exponer
contraseñas ni hashes en los resultados de autenticación.

## 3. Componentes implementados

| Componente | Responsabilidad |
|---|---|
| AuthCredentials | Representación de credenciales de entrada. |
| AuthResult | Representación inmutable de la identidad verificada. |
| AuthProvider | Contrato de autenticación. |
| LocalAuthProvider | Verificación de credenciales locales. |
| InvalidCredentialsException | Representación genérica de errores de autenticación. |
| TimeConfig | Configuración del reloj utilizado por la aplicación. |

## 4. Arquitectura implementada

    ec.edu.uce.fq.pasantias
    |
    |-- auth
    |   |-- model
    |   |   |-- AuthCredentials.java
    |   |   |-- AuthResult.java
    |   |
    |   |-- provider
    |   |   |-- AuthProvider.java
    |   |   |-- LocalAuthProvider.java
    |   |
    |   |-- exception
    |       |-- InvalidCredentialsException.java
    |
    |-- config
        |-- TimeConfig.java

La implementación reutiliza las entidades y los
repositorios desarrollados en SPEC-002.

## 5. Funcionalidades implementadas

- Verificación de credenciales locales.
- Consulta de usuarios mediante correo electrónico.
- Normalización del correo electrónico.
- Conservación exacta de la contraseña recibida.
- Verificación mediante PasswordEncoder.
- Validación del estado activo de la cuenta.
- Validación del origen de autenticación.
- Validación temporal de bloqueos existentes.
- Recuperación de roles desde PostgreSQL.
- Conservación del cambio obligatorio de contraseña.
- Generación de resultados inmutables.
- Manejo genérico de credenciales inválidas.
- Mitigación parcial de enumeración de usuarios.

## 6. Decisiones arquitectónicas

### 6.1. Abstracción de proveedores

Se implementó la interfaz AuthProvider como contrato
común para los proveedores de autenticación.

LocalAuthProvider representa la implementación
disponible para el MVP.

La integración de otros proveedores podrá requerir
nuevos modelos de credenciales y modificaciones
controladas del esquema de base de datos.

### 6.2. Inyección de dependencias

LocalAuthProvider recibe mediante constructor:

- UsuarioRepository.
- PasswordEncoder.
- Clock.

Esto facilita el aislamiento de responsabilidades
y la implementación de pruebas unitarias.

### 6.3. Modelos inmutables

AuthCredentials utiliza una clase final con
atributos privados e inmutables.

AuthResult utiliza un record con validaciones
en su constructor compacto.

La colección de roles se protege mediante Set.copyOf().

### 6.4. Gestión temporal

Se utiliza Clock.systemUTC() como referencia
temporal del entorno de ejecución.

Las pruebas unitarias utilizan Clock.fixed()
para obtener resultados deterministas.

### 6.5. Gestión transaccional

La verificación de credenciales se ejecuta mediante
una transacción de solo lectura.

La actualización de intentos fallidos y del último
acceso permanece fuera del alcance de SPEC-003.

## 7. Consideraciones de seguridad

### 7.1. Verificación de contraseñas

Se utiliza PasswordEncoder.matches() para comparar
la contraseña recibida con el hash almacenado.

No se implementan algoritmos criptográficos propios.

### 7.2. Protección de información sensible

Los modelos AuthCredentials y AuthResult cuentan
con representaciones textuales protegidas.

AuthResult no contiene contraseñas originales,
hashes ni tokens de autenticación.

La protección mediante toString() no sustituye
los controles de serialización ni de logging.

### 7.3. Prevención de enumeración de usuarios

Se implementó un hash ficticio generado mediante
PasswordEncoder durante la inicialización del
proveedor.

Cuando un usuario no existe, se realiza igualmente
una operación de verificación de contraseña.

Esta medida reduce diferencias temporales, pero
no garantiza tiempos de respuesta idénticos.

### 7.4. Manejo de errores

Los siguientes escenarios producen una excepción
genérica InvalidCredentialsException:

- Usuario inexistente.
- Contraseña incorrecta.
- Cuenta desactivada.
- Cuenta bloqueada.
- Origen de autenticación incompatible.

No se proporciona información específica sobre
las causas del rechazo al consumidor externo.

## 8. Estrategia de pruebas

Se utilizaron:

- JUnit.
- Mockito.
- Spring Boot Test.
- Spring Security.
- Spring Data JPA.
- Hibernate.
- Flyway.
- Testcontainers.
- PostgreSQL 16.
- BCrypt.

Las pruebas unitarias comprueban la lógica aislada.

Las pruebas de integración comprueban el
funcionamiento real entre el proveedor,
el repositorio, PostgreSQL y PasswordEncoder.

## 9. Resultados de SPEC-003

| Clase | Pruebas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| AuthCredentialsTest | 12 | 0 | 0 | 0 |
| AuthResultTest | 13 | 0 | 0 | 0 |
| LocalAuthProviderTest | 16 | 0 | 0 | 0 |
| LocalAuthProviderIntegrationTest | 13 | 0 | 0 | 0 |
| Total | 54 | 0 | 0 | 0 |

### 9.1. Tiempos de ejecución

| Clase | Tiempo |
|---|---:|
| AuthCredentialsTest | 0.146 s |
| AuthResultTest | 0.106 s |
| LocalAuthProviderTest | 0.685 s |
| LocalAuthProviderIntegrationTest | 26.430 s |

Los tiempos corresponden a los reportes de
Maven Surefire de la ejecución local.

## 10. Resultados de regresión

| Clase | Pruebas | Fallos | Errores | Omitidas |
|---|---:|---:|---:|---:|
| UuidMigrationTest | 7 | 0 | 0 | 0 |
| AuthSchemaMigrationTest | 15 | 0 | 0 | 0 |
| FlywayMigrationTest | 9 | 0 | 0 | 0 |
| MaquinasEstadosTest | 2 | 0 | 0 | 0 |
| EstadoPasantiaTest | 7 | 0 | 0 | 0 |
| UsuarioRepositoryTest | 14 | 0 | 0 | 0 |
| RefreshTokenRepositoryTest | 20 | 0 | 0 | 0 |
| ParametroSistemaRepositoryTest | 16 | 0 | 0 | 0 |
| AuthCredentialsTest | 12 | 0 | 0 | 0 |
| AuthResultTest | 13 | 0 | 0 | 0 |
| LocalAuthProviderTest | 16 | 0 | 0 | 0 |
| LocalAuthProviderIntegrationTest | 13 | 0 | 0 | 0 |
| Total | 144 | 0 | 0 | 0 |

### 10.1. Resumen general

- Pruebas preexistentes: 90.
- Nuevas pruebas unitarias: 41.
- Nuevas pruebas de integración: 13.
- Total de nuevas pruebas: 54.
- Total de pruebas ejecutadas: 144.
- Pruebas exitosas: 144.
- Fallos: 0.
- Errores: 0.
- Pruebas omitidas: 0.
- Tasa de éxito: 100 %.

No se detectaron regresiones en los escenarios
cubiertos por las pruebas automatizadas.

### 10.2. Comando de ejecución

    mvn -f backend/pom.xml clean test

### 10.3. Ubicación de las evidencias

    backend/target/surefire-reports/

## 11. Validaciones realizadas

### 11.1. Modelos de autenticación

- Creación de credenciales válidas.
- Normalización del correo.
- Rechazo de entradas incompletas.
- Validación de longitud del correo.
- Conservación de la contraseña original.
- Protección de representaciones textuales.
- Inmutabilidad del resultado.
- Protección de la colección de roles.

### 11.2. Proveedor de autenticación

- Verificación de credenciales válidas.
- Rechazo de contraseñas incorrectas.
- Rechazo de usuarios inexistentes.
- Rechazo de cuentas desactivadas.
- Rechazo de cuentas bloqueadas.
- Autenticación después de expirar un bloqueo.
- Recuperación de roles.
- Conservación del cambio obligatorio de contraseña.
- Conservación del estado persistente del usuario.

### 11.3. Integración tecnológica

- Inicialización del contexto Spring.
- Inyección de dependencias.
- Consulta de usuarios mediante Spring Data JPA.
- Persistencia mediante Hibernate.
- Verificación criptográfica mediante BCrypt.
- Recuperación de roles desde PostgreSQL.
- Compatibilidad con las migraciones existentes
  en el entorno de pruebas.

## 12. Principios Clean Code y SOLID

### 12.1. Clean Code

- Nombres descriptivos.
- Métodos pequeños y específicos.
- Validaciones encapsuladas.
- Reutilización de código existente.
- Ausencia de dependencias innecesarias.
- Constantes para valores estructurales.
- Pruebas deterministas.
- Protección de información sensible.

### 12.2. SOLID

SRP:
Cada componente posee una responsabilidad definida.

OCP:
El contrato permite incorporar nuevas implementaciones.

LSP:
Los proveedores deberán respetar el contrato definido.

ISP:
AuthProvider mantiene una interfaz reducida.

DIP:
El proveedor depende de abstracciones inyectadas
mediante constructor.

## 13. Hallazgos técnicos

| ID | Hallazgo | Prioridad |
|---|---|---|
| H-01 | Configurar BCrypt con coste mínimo de 12. | Alta |
| H-02 | Validar la longitud de contraseñas en bytes. | Alta |
| H-03 | Implementar el registro de intentos fallidos. | Alta |
| H-04 | Implementar el bloqueo automático de cuentas. | Alta |
| H-05 | Gestionar las condiciones de carrera. | Alta |
| H-06 | Coordinar las transacciones ante errores de autenticación. | Alta |
| H-07 | Reforzar los controles de serialización de credenciales. | Media |
| H-08 | Gestionar hashes almacenados inválidos o incompatibles. | Alta |

Estos hallazgos deberán resolverse antes de habilitar
el inicio de sesión mediante endpoints públicos.

## 14. Limitaciones conocidas

SPEC-003 no constituye un módulo de autenticación
preparado para producción.

Permanecen pendientes:

- Configuración definitiva de BCrypt.
- Política de contraseñas.
- Validación de longitud compatible con BCrypt.
- Registro transaccional de intentos fallidos.
- Bloqueo automático de cuentas.
- Actualización del último acceso.
- Control de concurrencia.
- Generación y validación de JWT.
- Rotación de refresh tokens.
- Revocación efectiva de tokens de acceso.
- Protección CSRF.
- Endpoints REST de autenticación.
- Autorización mediante roles.
- Auditoría de eventos de autenticación.
- Integración con el frontend.

El éxito de las pruebas no implica una cobertura
del 100 % del código ni garantiza la ausencia
de vulnerabilidades.

## 15. Criterios de aceptación

| Criterio | Estado |
|---|---|
| Contrato AuthProvider implementado | Cumple |
| Proveedor local implementado | Cumple |
| Verificación de credenciales válidas | Cumple |
| Rechazo de credenciales inválidas | Cumple |
| Rechazo de cuentas desactivadas | Cumple |
| Rechazo de cuentas bloqueadas | Cumple |
| Recuperación de roles | Cumple |
| Resultado sin contraseñas ni hashes | Cumple |
| Inyección mediante constructor | Cumple |
| Pruebas unitarias | Cumple |
| Pruebas de integración | Cumple |
| Pruebas de regresión | Cumple |
| Auditoría final de cambios Git | Pendiente de revisión |
| Integración mediante Pull Request | Pendiente |

## 16. Conclusiones

Se implementó y validó el proveedor de autenticación
local del Sistema de Gestión de Pasantías de la
Facultad de Química de la Universidad Central
del Ecuador.

La arquitectura proporciona una abstracción de
autenticación que reutiliza la infraestructura de
persistencia desarrollada en las fases anteriores.

Se incorporaron 54 nuevas pruebas automatizadas,
alcanzando un total de 144 pruebas exitosas,
sin fallos, errores ni omisiones.

La implementación establece las bases para
desarrollar SPEC-004, correspondiente a la
seguridad de contraseñas, gestión de intentos
fallidos y bloqueo automático de cuentas.

La integración definitiva queda sujeta a la
revisión del Pull Request hacia dev.

