
# SPEC-003 - Proveedor de autenticación local

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-003 |
| Versión | 1.0 |
| Rama | feature/auth-provider |
| Dependencias | SPEC-001 y SPEC-002 |
| Estado | En desarrollo |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Seguridad | Spring Security |
| Base de datos | PostgreSQL 16 |

## 2. Objetivo

Implementar una abstracción de autenticación que
permita verificar las credenciales de los usuarios
mediante un proveedor de autenticación local.

La arquitectura deberá permitir la incorporación
posterior de otros proveedores sin modificar
innecesariamente los servicios consumidores.

## 3. Alcance

### 3.1. Incluido

- Definición de la interfaz AuthProvider.
- Implementación de LocalAuthProvider.
- Modelo de entrada AuthCredentials.
- Modelo de resultado AuthResult.
- Manejo de credenciales inválidas.
- Integración con UsuarioRepository.
- Integración con PasswordEncoder.
- Verificación del estado de la cuenta.
- Recuperación de los roles asignados.
- Prevención de enumeración de usuarios.
- Pruebas unitarias.
- Pruebas de integración.
- Pruebas de regresión.
- Documentación técnica.

### 3.2. Excluido

- Generación y validación de JWT.
- Emisión y rotación de refresh tokens.
- Controladores REST.
- Integración con el frontend.
- Registro público de usuarios.
- Recuperación de contraseñas.
- Autenticación institucional externa.
- Implementación definitiva del bloqueo automático.
- Autorización de operaciones del workflow.
- Modificaciones del esquema PostgreSQL.

## 4. Dependencias

La implementación reutilizará los siguientes
componentes existentes:

- Usuario.
- UsuarioRepository.
- Rol.
- AuthOrigen.
- PasswordEncoder.
- SecurityConfig.

No deberán duplicarse las entidades ni los
repositorios implementados en SPEC-002.

Las migraciones V1, V2 y V3 permanecerán inalteradas.

## 5. Arquitectura de paquetes

    ec.edu.uce.fq.pasantias
    |
    |-- auth
        |-- persistence
        |   |-- RefreshToken.java
        |   |-- RefreshTokenRepository.java
        |
        |-- provider
        |   |-- AuthProvider.java
        |   |-- LocalAuthProvider.java
        |
        |-- model
        |   |-- AuthCredentials.java
        |   |-- AuthResult.java
        |
        |-- exception
            |-- InvalidCredentialsException.java

La organización mantiene una estructura modular
por funcionalidad.

## 6. Interfaz AuthProvider

### 6.1. Responsabilidad

Definir el contrato que deberán cumplir los
proveedores de autenticación admitidos por
el sistema.

### 6.2. Operaciones previstas

- Identificar el origen de autenticación.
- Verificar las credenciales recibidas.
- Devolver un resultado de autenticación.
- Rechazar credenciales inválidas.

### 6.3. Restricciones

La interfaz no deberá depender directamente
de PostgreSQL, Hibernate, JWT ni controladores REST.

No deberá contener detalles particulares de
la implementación de autenticación local.

## 7. Modelo AuthCredentials

Representará los datos necesarios para verificar
la identidad de un usuario.

### 7.1. Atributos

| Atributo | Tipo |
|---|---|
| correo | String |
| password | String |

### 7.2. Reglas

- El correo será obligatorio.
- La contraseña será obligatoria.
- El correo podrá normalizarse para su búsqueda.
- La contraseña no deberá normalizarse ni recortarse.
- La contraseña no deberá aparecer en logs.
- Las credenciales no deberán persistirse.
- La contraseña deberá permanecer en memoria
  únicamente durante el tiempo necesario.

El modelo no deberá generar representaciones
textuales que expongan la contraseña.

## 8. Modelo AuthResult

Representará el resultado de una verificación
exitosa de credenciales.

### 8.1. Atributos previstos

| Atributo | Tipo |
|---|---|
| usuarioId | UUID |
| correo | String |
| roles | Set de Rol |
| authOrigen | AuthOrigen |
| debeCambiarPassword | boolean |

### 8.2. Reglas

- El resultado deberá ser inmutable.
- Los roles deberán protegerse de modificaciones.
- No deberá incluir la contraseña original.
- No deberá incluir el hash de contraseña.
- No deberá incluir refresh tokens.
- No deberá generar JWT.

El resultado no constituye por sí mismo una sesión
autorizada ni un token de acceso.

## 9. LocalAuthProvider

### 9.1. Responsabilidad

Verificar las credenciales de los usuarios que
utilizan autenticación local.

### 9.2. Dependencias

- UsuarioRepository.
- PasswordEncoder.
- Clock para evaluación temporal.

Las dependencias deberán recibirse mediante
inyección por constructor.

### 9.3. Flujo funcional

1. Recibir las credenciales.
2. Validar los datos de entrada.
3. Consultar al usuario por correo.
4. Comprobar la contraseña mediante PasswordEncoder.
5. Verificar el origen de autenticación.
6. Verificar que la cuenta se encuentre activa.
7. Verificar que la cuenta no se encuentre bloqueada.
8. Recuperar los roles asignados.
9. Construir el resultado de autenticación.

La implementación deberá evitar diferencias
innecesarias de comportamiento que permitan
identificar cuentas existentes.

## 10. Verificación de contraseñas

La verificación se realizará mediante la interfaz
PasswordEncoder proporcionada por Spring Security.

No se implementarán algoritmos criptográficos
propios.

No se compararán contraseñas mediante igualdad
directa de cadenas.

El proveedor utilizará PasswordEncoder.matches()
para comprobar una contraseña frente al hash
almacenado.

La configuración definitiva de BCrypt deberá
utilizar un coste mínimo de 12, conforme a la
especificación del sistema.

La configuración actualmente existente deberá
revisarse antes de habilitar la autenticación
en un entorno operativo.

## 11. Estado de las cuentas

El proveedor deberá verificar las siguientes
condiciones:

- La cuenta existe.
- La cuenta está activa.
- El origen de autenticación es LOCAL.
- La cuenta no presenta un bloqueo vigente.
- La contraseña coincide con el hash almacenado.

Una cuenta que no cumpla las condiciones deberá
ser rechazada.

La exigencia de cambio de contraseña se incluirá
en el resultado para que los futuros servicios
apliquen las restricciones correspondientes.

## 12. Gestión de errores

Se utilizará una excepción de autenticación
específica para representar el rechazo de
credenciales.

La respuesta pública futura deberá evitar
revelar si:

- El correo no existe.
- La contraseña es incorrecta.
- La cuenta está desactivada.
- La cuenta está bloqueada.

Las causas internas podrán gestionarse mediante
mecanismos de auditoría autorizados, sin registrar
contraseñas ni hashes sensibles.

## 13. Prevención de enumeración de usuarios

El proveedor deberá reducir las diferencias
observables entre usuarios existentes y no
existentes.

Se contemplará una verificación equivalente de
contraseña mediante un hash ficticio cuando
no exista el usuario consultado.

El hash ficticio deberá prepararse de forma
controlada utilizando el PasswordEncoder
configurado.

Esta medida reduce diferencias temporales, pero
no garantiza una ejecución de tiempo constante
en todo el proceso de autenticación.

## 14. Gestión transaccional

El proveedor será responsable de verificar
credenciales y recuperar la identidad.

La actualización de intentos fallidos, el bloqueo
automático y el registro del último acceso deberán
coordinarse desde la futura capa de servicios.

La implementación deberá evitar condiciones de
carrera y pérdidas de actualizaciones cuando
existan solicitudes concurrentes.

Estos mecanismos se completarán en SPEC-004.

No se habilitará un endpoint público de inicio
de sesión hasta disponer de dichos controles.

## 15. Principios de calidad

### 15.1. Clean Code

- Nombres descriptivos.
- Métodos pequeños y comprensibles.
- Responsabilidades claramente definidas.
- Eliminación de código duplicado.
- Ausencia de dependencias innecesarias.
- Validaciones explícitas.
- Manejo controlado de excepciones.

### 15.2. SOLID

- SRP: separar contratos, modelos y proveedores.
- OCP: permitir incorporar nuevos proveedores.
- LSP: respetar el contrato de AuthProvider.
- ISP: interfaces específicas y reducidas.
- DIP: depender de abstracciones.

### 15.3. Seguridad

- No almacenar contraseñas en texto plano.
- No registrar credenciales en logs.
- No exponer hashes de contraseña.
- No implementar criptografía personalizada.
- Utilizar mensajes públicos genéricos.
- No confiar en roles proporcionados por el cliente.

## 16. Estrategia de pruebas

### 16.1. Pruebas unitarias

Se utilizarán JUnit y Mockito para comprobar
el comportamiento del proveedor de autenticación.

Se evaluarán los siguientes escenarios:

- Credenciales válidas.
- Contraseña incorrecta.
- Usuario inexistente.
- Usuario desactivado.
- Usuario bloqueado.
- Bloqueo expirado.
- Credenciales incompletas.
- Recuperación de roles.
- Cambio obligatorio de contraseña.
- Protección de datos sensibles.
- Inmutabilidad del resultado.

### 16.2. Pruebas de integración

Se utilizarán Spring Boot, Testcontainers,
PostgreSQL y Flyway.

Las pruebas deberán comprobar la integración
real entre:

- LocalAuthProvider.
- UsuarioRepository.
- PasswordEncoder.
- Hibernate.
- PostgreSQL.

Se reutilizará la infraestructura de pruebas
implementada en SPEC-002 cuando sea apropiado.

## 17. Criterios de aceptación

| ID | Criterio |
|---|---|
| CA-01 | Existe una interfaz AuthProvider. |
| CA-02 | LocalAuthProvider implementa el contrato. |
| CA-03 | Las credenciales válidas son verificadas. |
| CA-04 | Las contraseñas incorrectas son rechazadas. |
| CA-05 | Los usuarios inexistentes son rechazados. |
| CA-06 | Los usuarios desactivados son rechazados. |
| CA-07 | Los usuarios bloqueados son rechazados. |
| CA-08 | Se recuperan los roles desde PostgreSQL. |
| CA-09 | Se conserva la exigencia de cambio de contraseña. |
| CA-10 | El resultado no contiene información sensible. |
| CA-11 | Las dependencias se inyectan por constructor. |
| CA-12 | Las pruebas unitarias son exitosas. |
| CA-13 | Las pruebas de integración son exitosas. |
| CA-14 | Las pruebas anteriores no presentan regresiones. |
| CA-15 | Las migraciones existentes permanecen inalteradas. |
| CA-16 | No se habilitan endpoints públicos de autenticación. |
| CA-17 | Los resultados se encuentran documentados. |

## 18. Riesgos identificados

| Riesgo | Mitigación |
|---|---|
| Exposición de contraseñas | Evitar logs y representaciones textuales sensibles. |
| Enumeración de usuarios | Errores genéricos y verificación equivalente. |
| Dependencia de un proveedor | Contrato AuthProvider. |
| Autenticación de cuentas inactivas | Validación explícita del estado. |
| Condiciones de carrera | Coordinación transaccional en SPEC-004. |
| Exposición de hashes | Modelo de resultado independiente. |
| Configuración criptográfica insuficiente | Revisar el coste de BCrypt. |
| Acceso prematuro al sistema | No habilitar endpoints públicos. |

## 19. Definición de terminado

La tarea se considerará completada cuando:

- El contrato AuthProvider esté implementado.
- LocalAuthProvider funcione correctamente.
- Los modelos de entrada y resultado estén definidos.
- Las credenciales inválidas sean rechazadas.
- Las restricciones de estado de cuenta sean respetadas.
- No se exponga información sensible.
- Las pruebas unitarias e integración sean exitosas.
- Las pruebas anteriores no presenten regresiones.
- Las migraciones permanezcan inalteradas.
- Los resultados estén documentados.
- Los commits estén organizados por responsabilidad.
- El Pull Request hacia dev haya sido integrado.

## 20. Resultado esperado

Un proveedor de autenticación local extensible,
verificable y compatible con la infraestructura
de persistencia existente.

La implementación establecerá la base para
incorporar posteriormente el bloqueo automático
de cuentas, la gestión de sesiones, la generación
de JWT y los endpoints de autenticación.
