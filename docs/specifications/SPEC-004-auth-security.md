
# SPEC-004 - Password Security, Failed Authentication Attempts and Account Lockout

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-004 |
| Versión | 1.0 |
| Rama | feature/auth-security |
| Metodología | Specification-Driven Development |
| Dependencias | SPEC-001, SPEC-002 y SPEC-003 |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Base de datos | PostgreSQL 16 |
| Gestión de migraciones | Flyway |
| Estado | Implementada, con regresión satisfactoria y pendiente de integración en dev |

## 2. Objetivo

Implementar los mecanismos de seguridad necesarios para gestionar contraseñas, intentos fallidos de autenticación y bloqueos temporales de cuentas.

La solución debe garantizar la consistencia de los datos, la seguridad transaccional y la correcta gestión de solicitudes concurrentes.

Adicionalmente, establece límites operativos para reducir el riesgo de esperas prolongadas y proporciona una base para la futura implementación de JWT.

## 3. Contexto actual

Las especificaciones anteriores proporcionaron:

- Identificadores UUID.
- Migraciones mediante Flyway.
- Entidad Usuario.
- UsuarioRepository.
- ParametroSistemaRepository.
- AuthCredentials.
- AuthResult.
- AuthProvider.
- LocalAuthProvider.
- InvalidCredentialsException.
- PasswordEncoder.
- Clock configurable.
- 144 pruebas automatizadas satisfactorias.

SPEC-004 amplía esta infraestructura mediante:

- Política centralizada de contraseñas.
- Validación estructural de hashes BCrypt.
- Gestión transaccional de autenticaciones.
- Registro persistente de intentos fallidos.
- Bloqueos temporales de cuentas.
- Parámetros operativos dinámicos.
- Control de concurrencia.
- Límites de espera para bloqueos.
- Restricciones arquitectónicas automatizadas.
- Migración V4 de Flyway.

La regresión acumulada del backend registra 604 pruebas satisfactorias.

## 4. Alcance

### 4.1. Incluido

- Configuración de BCrypt con coste 12.
- Política de creación y cambio de contraseñas.
- Validación de longitud en bytes UTF-8.
- Validación de hashes BCrypt almacenados.
- Compatibilidad con hashes existentes.
- Mitigación temporal mediante hash ficticio.
- Consulta dinámica de parámetros de autenticación.
- Registro persistente de intentos fallidos.
- Bloqueo temporal automático.
- Gestión de bloqueos expirados.
- Registro del último acceso.
- Restablecimiento de intentos fallidos.
- Control de concurrencia mediante bloqueo pesimista.
- Coordinación transaccional.
- Configuración local de lock_timeout.
- Timeout transaccional de autenticación.
- Restricciones operativas mediante Flyway V4.
- Validación arquitectónica mediante ArchUnit.
- Pruebas unitarias.
- Pruebas de integración.
- Pruebas criptográficas.
- Pruebas de concurrencia.
- Pruebas de migraciones.
- Pruebas de regresión.

### 4.2. Excluido

- Generación de JWT.
- Validación de JWT.
- Emisión de refresh tokens.
- Rotación de refresh tokens.
- Endpoints REST públicos de autenticación.
- Logout.
- Recuperación de contraseñas mediante correo.
- Autenticación multifactor.
- Autenticación institucional externa.
- Integración con el frontend.
- Autorización de endpoints por roles.
- Aplicación del flujo de cambio obligatorio de contraseña.
- Detección de contraseñas comprometidas.
- Actualización automática del coste de hashes existentes.
- Rate limiting de solicitudes HTTP.

Estas funcionalidades deberán implementarse en especificaciones posteriores, según sus dependencias y requisitos.

## 5. Reglas de negocio

### RN-001. Almacenamiento seguro de contraseñas

Las contraseñas de autenticación local deben almacenarse exclusivamente mediante hashes generados con BCrypt.

El coste configurado para nuevos hashes es 12.

No se permite:

- Almacenar contraseñas en texto plano.
- Utilizar algoritmos criptográficos propios.
- Registrar contraseñas en logs.
- Exponer hashes en respuestas públicas.

La infraestructura criptográfica se proporciona mediante BCryptPasswordEncoder de Spring Security.

### RN-002. Política de contraseñas nuevas

Las contraseñas nuevas deben cumplir la política centralizada en PasswordPolicy.

| Atributo | Valor |
|---|---|
| Longitud mínima | 15 puntos de código Unicode |
| Longitud máxima | 72 bytes UTF-8 |
| Espacios | Permitidos |
| Caracteres Unicode | Permitidos |
| Composición arbitraria obligatoria | No |
| Normalización automática | No |
| Truncamiento | No |

El mínimo de 15 puntos de código constituye una decisión técnica adoptada durante SPEC-004.

La política diferencia entre:

- Validación de contraseñas nuevas.
- Validación de límites técnicos durante la autenticación.

Las credenciales existentes no se rechazan únicamente por incumplir la longitud mínima establecida para nuevas contraseñas.

La detección de contraseñas comunes o comprometidas queda pendiente.

### RN-003. Longitud máxima compatible con BCrypt

La contraseña no debe superar los 72 bytes codificados en UTF-8.

La aplicación debe verificar:

- Que la contraseña no sea nula.
- Que la contraseña no esté vacía.
- Que su representación Unicode pueda codificarse correctamente en UTF-8.
- Que no supere el límite técnico de BCrypt.

No se permite recortar, truncar ni normalizar la contraseña.

Estas validaciones se realizan antes de ejecutar operaciones criptográficas.

### RN-004. Compatibilidad con hashes existentes

El proveedor local admite hashes BCrypt con las siguientes características:

| Atributo | Valor |
|---|---|
| Versiones admitidas | 2a, 2b y 2y |
| Coste mínimo verificable | 4 |
| Coste máximo verificable | 14 |
| Coste de generación | 12 |
| Validación estructural | Obligatoria |
| Longitud del hash | 60 caracteres |

El coste mínimo verificable no representa la política de generación de nuevas contraseñas.

Se admiten hashes anteriores para conservar la compatibilidad con credenciales existentes.

La validación comprueba:

- Prefijo BCrypt.
- Versión admitida.
- Formato del coste.
- Rango operativo del coste.
- Longitud.
- Alfabeto BCrypt Base64.
- Caracteres finales canónicos del salt y del hash.

El límite máximo de coste 14 constituye una decisión operativa para limitar el consumo criptográfico derivado de hashes almacenados incompatibles con la política del sistema.

La validación estructural no garantiza que todos los hashes sintácticamente válidos estén libres de corrupción.

No se realiza rehash automático durante SPEC-004.

Una actualización posterior deberá considerar los triggers existentes de revocación de refresh tokens.

### RN-005. Intentos fallidos

Cuando una cuenta existente, activa, de origen LOCAL y sin bloqueo vigente reciba una contraseña incorrecta, se incrementará su contador de intentos fallidos, siempre que el hash almacenado sea compatible.

El incremento deberá persistirse aunque la autenticación termine siendo rechazada.

Los errores de infraestructura y los formatos inválidos no constituyen intentos fallidos contabilizables.

### RN-006. Umbral de bloqueo

El número máximo de intentos fallidos consecutivos se obtiene dinámicamente del parámetro:

    INTENTOS_BLOQUEO

| Atributo | Valor |
|---|---:|
| Código | P09 |
| Valor inicial | 5 |
| Valor mínimo permitido | 3 |
| Valor máximo permitido | 10 |

El umbral no se encuentra codificado directamente dentro de la lógica del servicio de autenticación.

Al alcanzar o superar el umbral configurado se establece un bloqueo temporal.

### RN-007. Duración del bloqueo

La duración del bloqueo se obtiene dinámicamente del parámetro:

    BLOQUEO_MIN

| Atributo | Valor |
|---|---:|
| Código | P10 |
| Valor inicial | 15 minutos |
| Valor mínimo permitido | 5 minutos |
| Valor máximo permitido | 60 minutos |

La fecha de expiración del bloqueo se calcula mediante:

    bloqueadoHasta = ahora + duracionBloqueo

El instante actual se obtiene mediante Clock.

### RN-008. Cuenta bloqueada

Una cuenta con un bloqueo vigente no puede autenticarse, aunque presente la contraseña correcta.

Los intentos realizados durante el bloqueo:

- No incrementan el contador.
- No extienden el plazo.
- No registran accesos exitosos.
- No modifican las credenciales almacenadas.

### RN-009. Expiración del bloqueo

Cuando el instante actual sea igual o posterior a bloqueadoHasta, el bloqueo se considera expirado.

Ante una nueva contraseña incorrecta contabilizable:

- Se elimina el bloqueo expirado.
- Se restablece el contador.
- Se registra el nuevo intento fallido.

Ante una autenticación exitosa:

- Se elimina el bloqueo expirado.
- Se restablecen los intentos fallidos.
- Se registra el último acceso.

No se requiere un proceso programado para desbloquear cuentas.

Un bloqueo expirado puede permanecer almacenado hasta una operación de autenticación que actualice válidamente el estado de la cuenta.

### RN-010. Autenticación exitosa

Cuando una cuenta activa, de origen LOCAL y sin bloqueo vigente presente credenciales correctas:

- Se restablecen los intentos fallidos.
- Se elimina cualquier bloqueo expirado.
- Se actualiza ultimoAcceso.
- Se conservan los roles.
- Se conserva debeCambiarPassword.
- Se devuelve AuthResult.

No se generan tokens durante esta operación.

### RN-011. Cuenta desactivada

Las cuentas desactivadas no pueden autenticarse.

No se incrementan sus intentos fallidos.

No se actualiza su último acceso.

La autenticación tampoco modifica su estado de activación.

### RN-012. Usuario inexistente

Las credenciales de usuarios inexistentes se rechazan mediante una excepción genérica.

LocalAuthProvider utiliza un hash BCrypt ficticio para reducir las diferencias temporales asociadas a usuarios inexistentes.

El hash ficticio se genera durante la construcción del proveedor.

No se crean:

- Registros de usuarios.
- Contadores de intentos asociados a usuarios inexistentes.
- Bloqueos persistentes para cuentas inexistentes.

La mitigación temporal no garantiza tiempos de respuesta idénticos entre todos los escenarios de autenticación.

### RN-013. Hash inválido

Si el hash almacenado es inválido o incompatible:

- Se rechaza la autenticación.
- No se expone el hash almacenado.
- No se incrementan los intentos por un error de hash.
- Se utiliza la verificación criptográfica ficticia cuando corresponde.
- Se registran advertencias internas sin incluir credenciales ni hashes.

Las causas técnicas de rechazo no deben exponerse en futuras respuestas HTTP públicas.

Los errores de infraestructura no deben confundirse con credenciales incorrectas.

### RN-014. Cambio obligatorio de contraseña

AuthResult conserva el atributo debeCambiarPassword.

La autenticación no modifica automáticamente dicho atributo.

Las restricciones de acceso asociadas a este estado deberán implementarse antes de habilitar sesiones públicas.

### RN-015. Respuestas genéricas

AuthenticationService convierte los resultados internos de rechazo en InvalidCredentialsException.

El mensaje genérico es:

    Credenciales invalidas

Las causas específicas de rechazo permanecen dentro del flujo interno.

No se convierten indiscriminadamente los errores de infraestructura en InvalidCredentialsException.

### RN-016. Configuración inválida

La autenticación deberá interrumpirse si los parámetros de seguridad:

- No existen.
- Contienen valores nulos.
- Presentan formatos incompatibles.
- Exceden los rangos permitidos.

No se utilizarán valores alternativos silenciosos.

Los errores de configuración no deberán incrementar los intentos fallidos.

### RN-017. Timeout de bloqueo pesimista

Las transacciones de autenticación disponen de un lock_timeout de 5000 milisegundos.

Si PostgreSQL no puede adquirir un bloqueo dentro del límite correspondiente:

- Se interrumpe la operación.
- Se propaga el error de infraestructura.
- Se revierte la transacción.
- No se incrementan los intentos fallidos.
- No se registra un acceso exitoso.

### RN-018. Aislamiento de configuración

La configuración de lock_timeout se aplica localmente a la transacción activa.

No modifica globalmente PostgreSQL.

Al finalizar la transacción, PostgreSQL restablece la configuración anterior.

## 6. Parámetros del sistema

### 6.1. Parámetros dinámicos

| Código | Clave | Inicial | Mínimo | Máximo |
|---|---|---:|---:|---:|
| P09 | INTENTOS_BLOQUEO | 5 | 3 | 10 |
| P10 | BLOQUEO_MIN | 15 | 5 | 60 |

Los parámetros se recuperan mediante ParametroSistemaRepository y AuthParameterService.

AuthParameterService valida:

- Existencia de ambos parámetros.
- Existencia del valor.
- Formato numérico ASCII.
- Conversión segura a entero.

AuthParameters valida los rangos operativos y representa la configuración de autenticación mediante un objeto inmutable.

### 6.2. Constantes operativas

| Constante | Valor | Componente |
|---|---:|---|
| BCRYPT_COST | 12 | SecurityConfig |
| MAXIMO_COSTE_BCRYPT | 14 | LocalAuthProvider |
| LONGITUD_MINIMA | 15 | PasswordPolicy |
| MAXIMO_BYTES_BCRYPT | 72 | PasswordPolicy |
| LOCK_TIMEOUT_MS | 5000 | AuthenticationLockPolicy |
| TRANSACTION_TIMEOUT_SECONDS | 15 | AuthenticationLockPolicy |

Estas constantes corresponden a decisiones técnicas de implementación.

P09 y P10 son parámetros dinámicos almacenados en PostgreSQL.

Los límites técnicos restantes no se administran actualmente mediante parametro_sistema.

## 7. Requisitos funcionales

| ID | Requisito |
|---|---|
| RF-001 | Configurar BCrypt con coste mínimo de 12. |
| RF-002 | Validar contraseñas nuevas mediante una política centralizada. |
| RF-003 | Validar la longitud UTF-8 de las contraseñas. |
| RF-004 | Obtener parámetros desde PostgreSQL. |
| RF-005 | Registrar intentos fallidos consecutivos. |
| RF-006 | Bloquear cuentas al alcanzar el umbral. |
| RF-007 | Rechazar autenticaciones durante bloqueos vigentes. |
| RF-008 | Restablecer el contador al procesar un nuevo intento contabilizable después de expirar un bloqueo. |
| RF-009 | Restablecer el contador después de un acceso exitoso. |
| RF-010 | Actualizar el último acceso exitoso. |
| RF-011 | Gestionar hashes inválidos. |
| RF-012 | Mantener respuestas de rechazo genéricas. |
| RF-013 | Garantizar la consistencia ante concurrencia. |
| RF-014 | Conservar la información de roles. |
| RF-015 | Conservar el cambio obligatorio de contraseña. |
| RF-016 | Validar estructuralmente los hashes BCrypt. |
| RF-017 | Validar los rangos operativos de P09 y P10. |
| RF-018 | Interrumpir la autenticación ante configuraciones inválidas. |
| RF-019 | Limitar la espera de adquisición de bloqueos. |
| RF-020 | Propagar los errores de infraestructura. |
| RF-021 | Restaurar la configuración local después de finalizar la transacción. |
| RF-022 | Impedir que el coordinador participe en transacciones externas. |
| RF-023 | Conservar el estado del usuario ante un timeout de bloqueo. |

## 8. Requisitos no funcionales

### RNF-001. Seguridad

- No almacenar contraseñas en texto plano.
- No exponer hashes.
- No registrar credenciales en logs.
- No truncar contraseñas.
- Utilizar componentes criptográficos establecidos.
- Mantener errores de autenticación genéricos.
- Rechazar configuraciones incompatibles.
- Limitar el coste criptográfico aceptado.

### RNF-002. Mantenibilidad

- Aplicar Clean Code.
- Aplicar principios SOLID.
- Utilizar nombres descriptivos.
- Evitar duplicación de lógica.
- Evitar dependencias innecesarias.
- Separar responsabilidades.
- Verificar restricciones arquitectónicas mediante ArchUnit.

### RNF-003. Consistencia

Las actualizaciones de autenticación deben mantener un estado coherente en PostgreSQL.

Los intentos fallidos contabilizables deben persistirse antes de comunicar el rechazo.

Los errores técnicos deben provocar rollback según las reglas transaccionales aplicables.

### RNF-004. Concurrencia

Las solicitudes simultáneas de autenticación sobre una misma cuenta no deben provocar:

- Pérdida de incrementos.
- Sobrescritura incorrecta de contadores.
- Bloqueos inconsistentes.
- Restablecimientos indebidos.
- Decisiones de autenticación basadas en estados obsoletos de la fila protegida.

Las futuras operaciones de modificación de credenciales deberán respetar la misma estrategia de coordinación.

### RNF-005. Testabilidad

- Inyección de dependencias mediante constructor.
- Utilización de Clock para obtener el instante actual.
- Pruebas unitarias mediante JUnit y Mockito.
- Pruebas de integración mediante Spring Boot y Testcontainers.
- Verificación con PostgreSQL real.
- Pruebas arquitectónicas mediante ArchUnit.

### RNF-006. Compatibilidad

Las 144 pruebas anteriores deben conservar su propósito o actualizarse justificadamente cuando cambien los contratos internos.

No se eliminarán pruebas únicamente para ocultar fallos de implementación.

Las modificaciones del contrato AuthProvider justifican la adaptación de las pruebas correspondientes.

### RNF-007. Disponibilidad operativa

| Control | Valor |
|---|---:|
| Lock timeout | 5 segundos |
| Transaction timeout | 15 segundos |

El lock timeout limita cada espera individual de adquisición de bloqueo en PostgreSQL.

El timeout transaccional es administrado por Spring y los recursos transaccionales compatibles.

Estos límites no constituyen una garantía de duración máxima de una solicitud HTTP ni interrumpen necesariamente operaciones de CPU como BCrypt.

La capacidad bajo carga deberá evaluarse antes de habilitar la autenticación pública.

### RNF-008. Observabilidad

Los errores internos deben poder diagnosticarse sin exponer:

- Contraseñas.
- Hashes almacenados.
- Tokens.
- Secretos.
- Información sensible de autenticación.

La observabilidad centralizada y las métricas de autenticación quedan pendientes.

## 9. Arquitectura implementada

### 9.1. Organización de paquetes

    ec.edu.uce.fq.pasantias/
    |
    |-- auth/
    |   |
    |   |-- exception/
    |   |   |-- AuthConfigurationException.java
    |   |   |-- InvalidCredentialsException.java
    |   |   |-- InvalidPasswordException.java
    |   |
    |   |-- model/
    |   |   |-- AuthCredentials.java
    |   |   |-- AuthParameters.java
    |   |   |-- AuthResult.java
    |   |   |-- AuthenticationOutcome.java
    |   |   |-- AuthenticationStatus.java
    |   |
    |   |-- persistence/
    |   |   |-- RefreshToken.java
    |   |   |-- RefreshTokenRepository.java
    |   |
    |   |-- policy/
    |   |   |-- PasswordPolicy.java
    |   |
    |   |-- provider/
    |   |   |-- AuthProvider.java
    |   |   |-- LocalAuthProvider.java
    |   |
    |   |-- service/
    |       |-- AuthenticationService.java
    |       |-- AuthenticationTransactionService.java
    |       |-- AuthenticationLockPolicy.java
    |       |-- AuthParameterService.java
    |
    |-- usuario/
    |   |-- Usuario.java
    |   |-- UsuarioRepository.java
    |   |-- AuthOrigen.java
    |   |-- Rol.java
    |
    |-- parametro/
    |   |-- ParametroSistema.java
    |   |-- ParametroSistemaRepository.java
    |
    |-- config/
        |-- SecurityConfig.java
        |-- TimeConfig.java

### 9.2. Diagrama de componentes

```mermaid
flowchart TD
    Client["Internal application caller"]
    AS["AuthenticationService"]
    ATS["AuthenticationTransactionService"]
    ALP["AuthenticationLockPolicy"]
    APS["AuthParameterService"]
    AP["AuthProvider"]
    LAP["LocalAuthProvider"]
    PP["PasswordPolicy"]
    PE["PasswordEncoder"]
    UR["UsuarioRepository"]
    PSR["ParametroSistemaRepository"]
    JDBC["JdbcTemplate"]
    U["Usuario"]
    DB[("PostgreSQL 16")]

    Client --> AS
    AS --> ATS
    ATS --> ALP
    ATS --> APS
    ATS --> AP
    ATS --> UR
    ATS --> U
    LAP -. implements .-> AP
    LAP --> PP
    LAP --> PE
    ALP --> JDBC
    APS --> PSR
    UR --> DB
    PSR --> DB
    JDBC --> DB
```

### 9.3. Decisiones arquitectónicas

| ID | Decisión | Justificación |
|---|---|---|
| DA-001 | Separar coordinador y servicio transaccional | Persistir los intentos antes de comunicar rechazos. |
| DA-002 | Utilizar AuthProvider como contrato | Desacoplar la evaluación de credenciales. |
| DA-003 | Utilizar AuthenticationOutcome | Representar resultados sin provocar rollback involuntario. |
| DA-004 | Utilizar PESSIMISTIC_WRITE | Serializar modificaciones concurrentes de una cuenta. |
| DA-005 | Introducir PasswordPolicy | Centralizar restricciones de contraseñas. |
| DA-006 | Utilizar AuthParameters | Representar parámetros mediante un objeto inmutable. |
| DA-007 | Introducir Flyway V4 | Garantizar los rangos operativos en PostgreSQL. |
| DA-008 | Utilizar AuthenticationLockPolicy | Separar la configuración SQL de la lógica de negocio. |
| DA-009 | Utilizar lock_timeout local | Evitar modificaciones globales en PostgreSQL. |
| DA-010 | Incorporar ArchUnit | Verificar restricciones de dependencias. |
| DA-011 | Utilizar Clock | Permitir pruebas temporales deterministas. |
| DA-012 | Posponer el rehash automático | Evitar efectos no coordinados sobre revocación de sesiones. |

## 10. Responsabilidades de los componentes

### 10.1. PasswordPolicy

Responsable de validar contraseñas nuevas y límites técnicos.

Operaciones principales:

    validarNuevaPassword(String password)
    validarLimitesTecnicos(String password)

No consulta PostgreSQL.

No genera hashes.

No administra intentos fallidos.

### 10.2. AuthParameterService

Responsable de recuperar y validar los parámetros de autenticación.

Consulta INTENTOS_BLOQUEO y BLOQUEO_MIN mediante ParametroSistemaRepository.

Devuelve AuthParameters.

Interrumpe la operación ante configuraciones incompatibles.

### 10.3. LocalAuthProvider

Responsable de:

- Validar técnicamente las credenciales.
- Validar hashes BCrypt almacenados.
- Verificar contraseñas mediante PasswordEncoder.
- Evaluar el estado de la cuenta.
- Aplicar verificación criptográfica ficticia.
- Construir resultados internos de autenticación.

No consulta directamente los repositorios.

No modifica el estado persistente del usuario.

No administra transacciones.

No genera tokens.

### 10.4. AuthenticationService

Responsable de coordinar la autenticación.

Invoca AuthenticationTransactionService.

Una vez finalizada correctamente la transacción:

- Devuelve AuthResult ante un resultado exitoso.
- Lanza InvalidCredentialsException ante un rechazo esperado.

Los errores de infraestructura se propagan.

Utiliza Propagation.NEVER para impedir su ejecución dentro de una transacción externa.

### 10.5. AuthenticationTransactionService

Responsable de ejecutar las operaciones transaccionales de autenticación.

Funciones:

- Validar los límites técnicos de entrada.
- Aplicar la política de tiempos de espera.
- Recuperar parámetros operativos.
- Adquirir el bloqueo pesimista.
- Obtener el instante actual mediante Clock.
- Invocar AuthProvider.
- Procesar el resultado.
- Registrar intentos fallidos.
- Gestionar bloqueos expirados.
- Registrar accesos exitosos.

Utiliza Propagation.REQUIRES_NEW.

El timeout transaccional configurado es de 15 segundos.

### 10.6. UsuarioRepository

Responsable de proporcionar las consultas de usuarios.

Operaciones de concurrencia:

    findByCorreoForUpdate(String correo)
    findByIdForUpdate(UUID id)

Ambas utilizan LockModeType.PESSIMISTIC_WRITE y requieren una transacción activa.

### 10.7. Usuario

Responsable de mantener las invariantes relacionadas con su estado.

Se reutilizan los métodos existentes:

    registrarIntentoFallido()
    bloquearHasta(Instant instante)
    desbloquear()
    estaBloqueado(Instant instante)
    registrarAccesoExitoso(Instant instante)

La entidad conserva las reglas fundamentales del estado del usuario.

### 10.8. AuthenticationLockPolicy

Responsable de establecer los límites operativos de espera.

Utiliza JdbcTemplate para ejecutar:

    SELECT set_config('lock_timeout', ?, true)

El valor parametrizado es:

    5000ms

El argumento true establece que la configuración es local a la transacción.

La política utiliza Propagation.MANDATORY para exigir una transacción activa.

No modifica la configuración global de PostgreSQL.

### 10.9. AuthProvider

Define el contrato interno de evaluación de credenciales.

Operaciones:

    AuthOrigen getOrigen()

    boolean validarCredenciales(
        AuthCredentials credentials
    )

    AuthenticationOutcome evaluarCredenciales(
        AuthCredentials credentials,
        Usuario usuario,
        Instant ahora
    )

AuthenticationTransactionService depende de la interfaz y no directamente de LocalAuthProvider.

### 10.10. AuthenticationOutcome

Representa un resultado interno de autenticación.

Invariantes:

- SUCCESS requiere un AuthResult.
- Los estados de rechazo no contienen AuthResult.
- El estado no puede ser nulo.

Los resultados esperados se devuelven sin lanzar excepciones dentro del servicio transaccional.

### 10.11. AuthenticationStatus

Estados internos:

| Estado | Descripción |
|---|---|
| SUCCESS | Credenciales correctas y cuenta habilitada. |
| INVALID_CREDENTIALS | Contraseña incorrecta. |
| INVALID_PASSWORD_FORMAT | Formato técnico incompatible. |
| USER_NOT_FOUND | Usuario inexistente. |
| ACCOUNT_DISABLED | Cuenta desactivada. |
| ACCOUNT_LOCKED | Bloqueo vigente. |
| ACCOUNT_NEWLY_LOCKED | Umbral de bloqueo alcanzado. |
| INVALID_AUTH_ORIGIN | Origen de autenticación incompatible. |
| INVALID_PASSWORD_HASH | Hash inválido o incompatible. |

Estos estados no constituyen códigos de respuesta HTTP públicos.

### 10.12. AuthParameters

Objeto inmutable que representa:

- intentosBloqueo.
- bloqueoMinutos.

Valida los rangos permitidos y permite obtener la duración del bloqueo.

### 10.13. SecurityConfig

Responsable de configurar la infraestructura de Spring Security.

Incluye:

- BCryptPasswordEncoder con coste 12.
- Gestión de sesiones STATELESS.
- Desactivación de autenticación HTTP Basic.
- Desactivación de formulario de autenticación.
- Configuración provisional de endpoints permitidos.

La validación JWT continúa pendiente.

La configuración CSRF permanece provisional y deberá revisarse antes de incorporar credenciales mediante cookies.

### 10.14. TimeConfig

Proporciona Clock como dependencia administrada por Spring.

La implementación de producción utiliza UTC.

Las pruebas pueden utilizar relojes fijos para evaluar escenarios temporales reproducibles.

## 11. Flujo de autenticación

### 11.1. Flujo general

1. AuthenticationService recibe AuthCredentials.
2. Spring verifica que no exista una transacción externa.
3. AuthenticationTransactionService inicia una transacción independiente.
4. AuthProvider valida los límites técnicos de entrada.
5. AuthenticationLockPolicy configura lock_timeout.
6. AuthParameterService recupera y valida P09 y P10.
7. UsuarioRepository consulta el usuario por correo y adquiere el bloqueo pesimista.
8. Se obtiene el instante actual mediante Clock.
9. AuthProvider evalúa las credenciales y el estado de la cuenta.
10. El servicio transaccional procesa AuthenticationOutcome.
11. Se actualiza el estado del usuario cuando corresponde.
12. Se confirma la transacción.
13. AuthenticationService devuelve AuthResult o lanza InvalidCredentialsException.

Si las credenciales tienen un formato técnico inválido, el servicio retorna el rechazo antes de configurar lock_timeout o consultar los parámetros y el usuario.

Si ocurre un error de infraestructura, se interrumpe la operación y se aplica rollback.

### 11.2. Diagrama de secuencia

```mermaid
sequenceDiagram
    participant C as Internal caller
    participant AS as AuthenticationService
    participant ATS as AuthenticationTransactionService
    participant LP as AuthenticationLockPolicy
    participant AP as AuthParameterService
    participant UR as UsuarioRepository
    participant P as AuthProvider
    participant DB as PostgreSQL

    C->>AS: autenticar(credentials)
    AS->>ATS: autenticar(credentials)
    Note over ATS,DB: Independent transaction

    ATS->>P: validarCredenciales(credentials)

    alt Invalid technical format
        P-->>ATS: false
        ATS-->>AS: INVALID_PASSWORD_FORMAT
        AS-->>C: InvalidCredentialsException
    else Valid technical format
        P-->>ATS: true
        ATS->>LP: aplicar()
        LP->>DB: Set local lock_timeout
        ATS->>AP: obtenerParametros()
        AP->>DB: Read P09 and P10
        DB-->>AP: Parameters
        AP-->>ATS: AuthParameters
        ATS->>UR: findByCorreoForUpdate()
        UR->>DB: Query with pessimistic lock

        alt Infrastructure error
            DB-->>ATS: Database error
            Note over ATS,DB: ROLLBACK
            ATS-->>AS: Propagate exception
            AS-->>C: Infrastructure exception
        else Query completed
            DB-->>UR: User or empty result
            UR-->>ATS: User or null
            ATS->>P: evaluarCredenciales()
            P-->>ATS: AuthenticationOutcome
            ATS->>ATS: Process authentication outcome
            Note over ATS,DB: Persist changes and COMMIT
            ATS-->>AS: AuthenticationOutcome

            alt Success
                AS-->>C: AuthResult
            else Expected rejection
                AS-->>C: InvalidCredentialsException
            end
        end
    end
```

El diagrama representa los principales escenarios y simplifica las operaciones internas de Spring y Hibernate.

Los errores en la configuración de la política o de los parámetros también interrumpen la transacción.

### 11.3. Procesamiento de resultados

| Estado | Modifica intentos | Modifica bloqueo | Actualiza acceso |
|---|---|---|---|
| SUCCESS | Restablece | Elimina bloqueo expirado | Sí |
| INVALID_CREDENTIALS | Incrementa | Según umbral o expiración | No |
| ACCOUNT_NEWLY_LOCKED | Incrementado al alcanzar el umbral | Establece bloqueo | No |
| ACCOUNT_LOCKED | No | No | No |
| ACCOUNT_DISABLED | No | No | No |
| USER_NOT_FOUND | No | No | No |
| INVALID_PASSWORD_FORMAT | No | No | No |
| INVALID_AUTH_ORIGIN | No | No | No |
| INVALID_PASSWORD_HASH | No | No | No |
| Error de infraestructura | No persiste cambios | No persiste cambios | No |

ACCOUNT_NEWLY_LOCKED se produce como resultado del procesamiento transaccional de INVALID_CREDENTIALS.

### 11.4. Flujo de bloqueo de cuenta

```mermaid
flowchart TD
    A["Evaluated authentication"]
    B{"Authentication status"}
    C["Register successful access"]
    D["Reset expired lock if applicable"]
    E["Increment failed attempts"]
    F{"Threshold reached?"}
    G["Set temporary lock"]
    H["Return invalid credentials"]
    I["Return newly locked"]
    J["Return original rejection"]
    K["Return success"]
    L["Commit transaction"]

    A --> B
    B -->|SUCCESS| C
    B -->|INVALID_CREDENTIALS| D
    B -->|Other rejection| J
    C --> K
    D --> E
    E --> F
    F -->|Yes| G
    F -->|No| H
    G --> I
    H --> L
    I --> L
    J --> L
    K --> L
```

## 12. Estrategia transaccional

### 12.1. Fronteras transaccionales

| Componente | Propagación | Responsabilidad |
|---|---|---|
| AuthenticationService | NEVER | Coordinación externa a una transacción. |
| AuthenticationTransactionService | REQUIRES_NEW | Transacción independiente de autenticación. |
| AuthenticationLockPolicy | MANDATORY | Configuración dentro de la transacción activa. |
| AuthParameterService | REQUIRED | Participación en la transacción existente cuando corresponde. |

AuthParameterService declara readOnly = true.

Cuando participa en una transacción de escritura ya existente, esta declaración no convierte automáticamente la transacción exterior en una transacción de solo lectura.

### 12.2. Persistencia de intentos fallidos

Los rechazos esperados se representan mediante AuthenticationOutcome.

El servicio transaccional devuelve dicho resultado sin lanzar InvalidCredentialsException.

Una vez confirmado el estado persistente, AuthenticationService puede comunicar el rechazo mediante la excepción genérica.

### 12.3. Prevención de rollback accidental

La separación de componentes evita depender de llamadas internas de una misma instancia para activar proxies transaccionales de Spring.

Propagation.NEVER impide que el coordinador se ejecute dentro de una transacción externa que pueda interferir en el flujo diseñado.

### 12.4. Manejo de errores técnicos

Los errores de infraestructura no se transforman en rechazos ordinarios de autenticación.

Los errores de ejecución no controlados provocan rollback conforme al contrato transaccional de Spring.

No se contabilizan como contraseñas incorrectas.

### 12.5. Configuración local de PostgreSQL

AuthenticationLockPolicy establece:

    lock_timeout = 5000ms

La configuración se aplica mediante set_config con alcance local.

JdbcTemplate y JPA participan en la transacción administrada por Spring utilizando el mismo DataSource.

La integración se verifica mediante pruebas que comparan pg_backend_pid() y observan la configuración desde JDBC y JPA.

### 12.6. Timeout transaccional

AuthenticationTransactionService establece un timeout de 15 segundos.

No debe interpretarse como una interrupción automática de todas las instrucciones Java ni como un plazo máximo garantizado de una solicitud HTTP.

## 13. Estrategia de concurrencia

### 13.1. Bloqueo pesimista

Se utiliza:

    LockModeType.PESSIMISTIC_WRITE

La fila del usuario se protege antes de evaluar y modificar su estado de autenticación.

Las solicitudes concurrentes que requieren el mismo bloqueo deben esperar a que la transacción anterior lo libere o finalizar mediante timeout.

### 13.2. Control de tiempos de espera

| Control | Valor |
|---|---:|
| Lock timeout | 5000 ms |
| Transaction timeout | 15 segundos |

No se modifican globalmente:

- statement_timeout.
- idle_in_transaction_session_timeout.
- deadlock_timeout.
- max_connections.
- Configuración de HikariCP.

### 13.3. Contención real

```mermaid
sequenceDiagram
    participant A as Transaction A
    participant DB as PostgreSQL
    participant B as Authentication transaction B

    A->>DB: Acquire user row lock
    DB-->>A: Lock acquired
    B->>DB: Set local lock_timeout
    B->>DB: Request same row lock
    Note over B,DB: Lock wait approximately 5 seconds
    DB-->>B: SQLState 55P03
    Note over B,DB: ROLLBACK
    A->>DB: Release lock
    Note over DB: Authentication state preserved
```

SQLState 55P03 corresponde a lock_not_available.

Las pruebas de contención verifican el error, la conservación del estado del usuario y la recuperación posterior del servicio.

### 13.4. Consideraciones operativas

La verificación BCrypt se ejecuta mientras la transacción mantiene el bloqueo del usuario existente.

Esta decisión favorece la consistencia, pero puede aumentar la duración de las transacciones.

El diseño deberá evaluarse bajo carga antes de habilitar endpoints públicos.

Las futuras operaciones de:

- Cambio de contraseña.
- Restablecimiento de contraseña.
- Desactivación de cuentas.
- Modificación de roles.
- Revocación de sesiones.

Deberán respetar una estrategia de concurrencia compatible.

## 14. Impacto sobre la base de datos

### 14.1. Tablas relacionadas

- usuario.
- usuario_rol.
- parametro_sistema.
- refresh_token.

SPEC-004 no introduce nuevas tablas.

### 14.2. Campos utilizados

| Campo | Finalidad |
|---|---|
| password_hash | Almacenamiento del hash BCrypt. |
| activo | Estado de activación. |
| intentos_fallidos | Contador de rechazos contabilizables. |
| bloqueado_hasta | Expiración del bloqueo. |
| ultimo_acceso | Última autenticación exitosa. |
| debe_cambiar_password | Cambio obligatorio de contraseña. |
| auth_origen | Origen de autenticación. |

### 14.3. Migraciones Flyway

| Versión | Archivo |
|---|---|
| V1 | V1__esquema_inicial.sql |
| V2 | V2__migracion_identificadores_uuid.sql |
| V3 | V3__esquema_autenticacion.sql |
| V4 | V4__limites_operativos_autenticacion.sql |

Las migraciones V1, V2 y V3 deben permanecer inalteradas.

La auditoría de Git no detectó diferencias en las migraciones históricas respecto a la rama dev local.

### 14.4. Migración V4

La migración V4 introduce restricciones operativas sobre parametro_sistema.

Objetivos:

- Verificar la existencia de P09 y P10.
- Verificar la compatibilidad de los valores existentes.
- Restringir INTENTOS_BLOQUEO al rango de 3 a 10.
- Restringir BLOQUEO_MIN al rango de 5 a 60.
- Mantener la validación numérica.
- Preservar parámetros compatibles.
- No modificar silenciosamente configuraciones inválidas.

La restricción actualizada se denomina:

    ck_parametro_sistema_auth_valor

Si la configuración existente resulta incompatible, la migración debe fallar en lugar de corregir automáticamente los datos.

La existencia de las filas obligatorias se comprueba durante la migración y durante la recuperación de parámetros.

La restricción CHECK sobre los valores no impide por sí sola que un administrador elimine posteriormente una fila de configuración.

### 14.5. Compatibilidad con refresh tokens

Se conserva la infraestructura de refresh_token introducida anteriormente.

Los triggers existentes asociados a cambios de password_hash y desactivación de usuarios permanecen inalterados.

No se emiten ni rotan refresh tokens durante SPEC-004.

La actualización automática de hashes queda pendiente para evitar efectos no coordinados sobre la revocación de sesiones.

## 15. Estrategia de pruebas

### 15.1. Tecnologías utilizadas

| Tecnología | Responsabilidad |
|---|---|
| JUnit | Ejecución de pruebas automatizadas. |
| Mockito | Simulación de dependencias. |
| Spring Boot Test | Integración de componentes. |
| Testcontainers | PostgreSQL temporal para pruebas. |
| PostgreSQL 16 | Persistencia y concurrencia real. |
| ArchUnit | Validación arquitectónica. |
| Maven Surefire | Ejecución y generación de reportes. |
| Flyway | Validación de migraciones. |

### 15.2. Pruebas unitarias

Se evalúan:

- Política de contraseñas.
- Longitudes mínimas y máximas.
- Codificación UTF-8.
- Conservación de espacios.
- Compatibilidad Unicode.
- Validación de parámetros.
- Resultados internos de autenticación.
- Intentos fallidos.
- Umbral y duración de bloqueo.
- Expiración de bloqueo.
- Accesos exitosos.
- Cuentas desactivadas.
- Hashes inválidos.
- Propagación de errores.
- Orden de ejecución.
- Configuración de tiempos de espera.

### 15.3. Pruebas criptográficas

BCryptCompatibilityTest verifica la compatibilidad con operaciones criptográficas reales.

Se evalúan:

- Versiones BCrypt admitidas.
- Costes compatibles.
- Generación de salts.
- Contraseñas Unicode.
- Conservación de espacios.
- Límite de 72 bytes.
- Rechazo de formatos no canónicos.

Estas pruebas complementan las verificaciones realizadas mediante Mockito.

### 15.4. Pruebas de integración

Se evalúan:

- Persistencia de intentos fallidos.
- Persistencia de bloqueos.
- Actualización del último acceso.
- Recuperación de parámetros desde PostgreSQL.
- Configuración real de BCrypt.
- Fronteras transaccionales.
- Configuración compartida por JDBC y JPA.
- Restauración observable de lock_timeout.
- Propagación MANDATORY.
- Aislamiento entre transacciones.
- Recuperación después de un timeout.

Las pruebas de restauración observan la configuración después de finalizar las transacciones, pero no garantizan en todos los casos la reutilización de la misma conexión física del pool.

### 15.5. Pruebas de concurrencia

Se evalúan:

- Solicitudes concurrentes sobre una cuenta.
- Incrementos simultáneos.
- Consistencia del umbral de bloqueo.
- Conservación del bloqueo vigente.
- Accesos correctos e incorrectos concurrentes.
- Independencia de transacciones.
- Contención real de bloqueos.
- Timeout de PostgreSQL.
- Conservación del estado ante errores de adquisición.
- Recuperación posterior del servicio.

### 15.6. Pruebas de migraciones

Se evalúan:

- Compatibilidad de migraciones históricas.
- Aplicación de V4.
- Conservación de valores compatibles.
- Límites mínimos y máximos.
- Rechazo de configuraciones incompatibles.
- Rechazo de parámetros obligatorios inexistentes.
- Rollback de migraciones fallidas.
- Validación posterior de Flyway.

Las operaciones de limpieza de esquemas se limitan a bases temporales de pruebas administradas mediante Testcontainers.

### 15.7. Pruebas arquitectónicas

AuthenticationArchitectureTest verifica restricciones relacionadas con:

- Dependencias entre proveedores y servicios.
- Independencia de los proveedores respecto a repositorios.
- Ausencia de gestión transaccional en proveedores.
- Dependencia del servicio transaccional respecto a AuthProvider.
- Separación del coordinador respecto a persistencia.
- Independencia de los modelos respecto a servicios.
- Uso controlado del servicio transaccional.

Estas pruebas representan restricciones arquitectónicas específicas, no una verificación exhaustiva de toda la arquitectura del sistema.

### 15.8. Inventario de clases de pruebas

    architecture/
        AuthenticationArchitectureTest.java

    auth/model/
        AuthCredentialsTest.java
        AuthParametersTest.java
        AuthResultTest.java
        AuthenticationOutcomeTest.java

    auth/policy/
        PasswordPolicyTest.java

    auth/provider/
        BCryptCompatibilityTest.java
        LocalAuthProviderIntegrationTest.java
        LocalAuthProviderOutcomeTest.java
        LocalAuthProviderTest.java

    auth/service/
        AuthenticationConcurrencyIntegrationTest.java
        AuthenticationLockPolicyIntegrationTest.java
        AuthenticationLockPolicyTest.java
        AuthenticationLockTimeoutIntegrationTest.java
        AuthenticationServiceIntegrationTest.java
        AuthenticationServiceTest.java
        AuthenticationTransactionServiceTest.java
        AuthParameterServiceTest.java

    database/
        AuthOperationalLimitsMigrationTest.java
        AuthSchemaMigrationTest.java
        FlywayMigrationTest.java
        UuidMigrationTest.java

    domain/workflow/
        MaquinasEstadosTest.java

    pasantia/
        EstadoPasantiaTest.java

    persistence/
        ParametroSistemaRepositoryTest.java
        RefreshTokenRepositoryTest.java
        UsuarioRepositoryConcurrencyTest.java
        UsuarioRepositoryTest.java

JpaIntegrationTestSupport proporciona infraestructura compartida para las pruebas de integración.

### 15.9. Regresión completa

Comando de regresión:

    mvn -f backend/pom.xml clean verify

Reportes:

    backend/target/surefire-reports/TEST-*.xml

Resultados consolidados proporcionados mediante la lectura de los reportes XML:

| Indicador | Resultado |
|---|---:|
| Pruebas ejecutadas | 604 |
| Pruebas satisfactorias | 604 |
| Fallos | 0 |
| Errores | 0 |
| Omitidas | 0 |
| Porcentaje de éxito | 100% |

### 15.10. Evolución de las pruebas

| Indicador | Valor |
|---|---:|
| Pruebas al cierre de SPEC-003 | 144 |
| Pruebas registradas en SPEC-004 | 604 |
| Incremento neto | 460 |
| Crecimiento porcentual | 319.44% |

Los resultados constituyen evidencia de los escenarios automatizados evaluados.

No garantizan ausencia absoluta de vulnerabilidades, cobertura completa del código ni capacidad ilimitada bajo carga.

El resultado final del empaquetado y las evidencias de ejecución deberán conservarse en SPEC-004-validation.md cuando estén disponibles.

## 16. Criterios de aceptación

| ID | Criterio |
|---|---|
| CA-001 | BCrypt utiliza un coste mínimo de 12 para nuevos hashes. |
| CA-002 | Las contraseñas nuevas cumplen la política definida. |
| CA-003 | No se aceptan contraseñas superiores al límite UTF-8 de BCrypt. |
| CA-004 | Los parámetros se recuperan desde PostgreSQL. |
| CA-005 | Los intentos fallidos se conservan después del rechazo. |
| CA-006 | La cuenta se bloquea al alcanzar el umbral configurado. |
| CA-007 | Un bloqueo vigente impide la autenticación. |
| CA-008 | Los intentos durante el bloqueo no extienden su duración. |
| CA-009 | Un bloqueo expirado permite iniciar un nuevo ciclo. |
| CA-010 | Un acceso exitoso restablece los intentos. |
| CA-011 | El último acceso se actualiza correctamente. |
| CA-012 | Las cuentas desactivadas son rechazadas. |
| CA-013 | Los hashes inválidos se gestionan de forma segura. |
| CA-014 | Las solicitudes concurrentes mantienen la consistencia. |
| CA-015 | No se exponen contraseñas ni hashes. |
| CA-016 | Las pruebas unitarias son exitosas. |
| CA-017 | Las pruebas de integración son exitosas. |
| CA-018 | Las pruebas de concurrencia son exitosas. |
| CA-019 | No existen regresiones injustificadas. |
| CA-020 | Las migraciones históricas permanecen inalteradas. |
| CA-021 | No se habilitan endpoints públicos funcionales de autenticación. |
| CA-022 | Los hashes BCrypt incompatibles son rechazados. |
| CA-023 | Los parámetros respetan los rangos operativos de V4. |
| CA-024 | Una configuración inválida interrumpe la autenticación. |
| CA-025 | La espera de bloqueo está limitada mediante lock_timeout. |
| CA-026 | Los errores de bloqueo no incrementan los intentos fallidos. |
| CA-027 | JDBC y JPA comparten la configuración transaccional. |
| CA-028 | La configuración local no afecta a otras transacciones. |
| CA-029 | El coordinador rechaza transacciones externas. |
| CA-030 | El sistema recupera su funcionamiento después de liberar el bloqueo. |
| CA-031 | Las restricciones arquitectónicas automatizadas son satisfactorias. |

### 16.1. Estado de validación

La regresión consolidada registra:

- 604 pruebas ejecutadas.
- 0 fallos.
- 0 errores.
- 0 pruebas omitidas.

La matriz detallada de trazabilidad entre criterios, clases de prueba y evidencias se documentará en SPEC-004-validation.md.

Los criterios de aceptación no deben considerarse exhaustivamente auditados únicamente por el resultado agregado de Surefire.

## 17. Riesgos técnicos

| ID | Riesgo | Prioridad | Mitigación |
|---|---|---|---|
| RT-001 | Rollback de intentos fallidos | Alta | Separación transaccional. |
| RT-002 | Pérdida de incrementos concurrentes | Alta | Bloqueo pesimista. |
| RT-003 | Truncamiento de contraseñas | Alta | Validación UTF-8. |
| RT-004 | Hashes incompatibles | Alta | Validación estructural y rechazo seguro. |
| RT-005 | Configuración inválida | Alta | Validación de parámetros y Flyway V4. |
| RT-006 | Enumeración de usuarios | Alta | Errores genéricos y mitigación temporal. |
| RT-007 | Bloqueo abusivo de cuentas | Alta | Evaluar rate limiting antes de habilitar endpoints. |
| RT-008 | Consumo excesivo de CPU | Alta | Límite operativo del coste BCrypt. |
| RT-009 | Revocación inesperada de sesiones | Alta | Posponer rehash automático. |
| RT-010 | Esperas prolongadas por bloqueos | Alta | Lock timeout de cinco segundos. |
| RT-011 | Transacciones prolongadas | Alta | Timeout transaccional de quince segundos. |
| RT-012 | Saturación del pool de conexiones | Alta | Evaluación de capacidad pendiente. |
| RT-013 | Dependencias arquitectónicas incorrectas | Media | Pruebas mediante ArchUnit. |
| RT-014 | Configuraciones históricas incompatibles | Alta | Validación previa de Flyway V4. |
| RT-015 | Eliminación posterior de parámetros obligatorios | Media | Validación en tiempo de ejecución. |
| RT-016 | Diferencias temporales entre rechazos | Alta | Hash ficticio y evaluación futura de tiempos. |
| RT-017 | Contraseñas comunes o comprometidas | Alta | Implementar validación adicional antes de habilitar los flujos públicos de contraseñas. |
| RT-018 | Cambios concurrentes futuros de credenciales | Alta | Aplicar una estrategia de coordinación compatible. |

### 17.1. Limitaciones conocidas

- La mitigación temporal no elimina completamente la enumeración mediante análisis de tiempos.
- BCrypt puede mantener recursos transaccionales ocupados durante su ejecución.
- El timeout transaccional no interrumpe necesariamente operaciones de CPU.
- No se han establecido resultados de rendimiento bajo carga.
- No se ha realizado un dimensionamiento específico de HikariCP.
- No existe rate limiting HTTP implementado.
- No existe detección de contraseñas comprometidas.
- No existe actualización automática de hashes.
- No se ha incorporado generación ni validación JWT.
- Los estados internos de rechazo todavía no poseen un contrato HTTP definitivo.
- La configuración de seguridad HTTP y CSRF requiere revisión antes de habilitar sesiones públicas.
- Las pruebas automatizadas no sustituyen una auditoría integral de seguridad.

## 18. Definition of Done

### 18.1. Implementación

- [x] Política centralizada de contraseñas.
- [x] Configuración de BCrypt.
- [x] Validación de hashes existentes.
- [x] Gestión de intentos fallidos.
- [x] Bloqueo temporal de cuentas.
- [x] Gestión de bloqueos expirados.
- [x] Registro del último acceso.
- [x] Validación de parámetros operativos.
- [x] Migración V4.
- [x] Control de concurrencia.
- [x] Fronteras transaccionales.
- [x] Política de tiempos de espera.
- [x] Restricciones arquitectónicas automatizadas.

### 18.2. Validación

- [x] Pruebas unitarias implementadas.
- [x] Pruebas de integración implementadas.
- [x] Pruebas de concurrencia implementadas.
- [x] Pruebas de migraciones implementadas.
- [x] Regresión automatizada registrada.
- [x] Inventario de cambios revisado.
- [x] Hallazgos de formato identificados.
- [x] Correcciones de formato realizadas según confirmación del desarrollador.
- [ ] Evidencias finales consolidadas.
- [ ] Validación del entorno Docker de desarrollo.
- [ ] Revisión final de archivos preparados para commit.

### 18.3. Documentación

- [x] Actualización de la especificación técnica.
- [x] Documentación de decisiones arquitectónicas.
- [x] Documentación de riesgos y limitaciones.
- [x] Diagramas actualizados.
- [x] Resultados agregados de regresión registrados.
- [ ] SPEC-004-validation.md finalizado.

### 18.4. Integración

- [ ] Commits organizados.
- [ ] Push de feature/auth-security.
- [ ] Pull Request creado hacia dev.
- [ ] Pull Request revisado.
- [ ] Cambios integrados en dev.

SPEC-004 no se considera formalmente cerrada hasta completar las actividades de validación, documentación e integración pendientes.

## 19. Entregables

| Entregable | Estado |
|---|---|
| SPEC-004-auth-security.md | Actualizado |
| Componentes de seguridad | Implementados |
| Migración Flyway V4 | Implementada |
| Pruebas automatizadas | Implementadas |
| Regresión de pruebas | 604 pruebas satisfactorias |
| SPEC-004-validation.md | Pendiente |
| Validación Docker | Pendiente |
| Commits organizados | Pendiente |
| Pull Request hacia dev | Pendiente |
| Integración en dev | Pendiente |

## 20. Próxima especificación

SPEC-005 - JWT Generation and Validation.

La implementación de JWT deberá reutilizar el flujo de autenticación desarrollado en SPEC-004.

Consideraciones para la siguiente especificación:

- Evaluar Spring Security OAuth2 Resource Server.
- Utilizar componentes criptográficos establecidos.
- Gestionar secretos mediante variables de entorno.
- Definir claims y tiempos de expiración.
- Validar firma y vigencia de los tokens.
- Conservar los roles de AuthResult.
- Considerar el cambio obligatorio de contraseña.
- Definir el contrato de errores HTTP.
- Mantener la separación de responsabilidades.
- No duplicar la lógica de autenticación.
- Conservar las pruebas de regresión existentes.

La generación y validación de JWT no implica por sí sola que el sistema esté listo para habilitar autenticación pública.

Antes de dicha habilitación deberán resolverse los controles adicionales de seguridad, gestión de sesiones, autorización, rate limiting y protección de credenciales que correspondan.

SPEC-005 deberá comenzar después del cierre formal e integración de SPEC-004 en dev.
