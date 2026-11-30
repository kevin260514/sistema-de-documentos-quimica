
# SPEC-005 - JWT Generation and Validation

## 1. Información general

| Atributo | Valor |
|---|---|
| Proyecto | Sistema de Gestión de Pasantías - FQ UCE |
| Especificación | SPEC-005 |
| Versión | 1.0 |
| Rama prevista | feature/jwt-security |
| Metodología | Specification-Driven Development |
| Dependencias | SPEC-001 a SPEC-004 |
| Backend | Spring Boot 4.1.2 |
| Lenguaje | Java 21 |
| Base de datos | PostgreSQL 16 |
| Estado | Especificación de desarrollo |
| Línea base de pruebas | 604 pruebas satisfactorias |

## 2. Objetivo

Implementar una infraestructura segura para generar,
firmar y validar tokens de acceso JWT.

La solución deberá reutilizar los mecanismos de
autenticación desarrollados en SPEC-004 y establecer
la infraestructura necesaria para proteger futuras
operaciones HTTP mediante Spring Security.

No se implementarán algoritmos criptográficos propios.

La generación y validación de tokens deberán utilizar
componentes establecidos de Spring Security y Nimbus.

## 3. Referencias de la documentación oficial

| Referencia | Requisito relacionado |
|---|---|
| RF1 | Autenticación local y gestión de sesiones. |
| CA-17 | Access token de 15 minutos y refresh token de 8 horas. |
| RNF-SEG-01 | Seguridad de credenciales y bloqueo de cuentas. |
| RNF-SEG-02 | Transporte seguro mediante HTTPS. |
| RNF-SEG-03 | Gestión segura de sesiones y revocación. |
| ADR-003 | HTTPS obligatorio en el entorno institucional. |
| ADR-004 | Autenticación local desacoplada mediante AuthProvider. |

La referencia principal corresponde al documento:

    Sistema_Gestion_Pasantias_FQ_UCE_v1.2_Consolidada.docx

SPEC-005 implementa una parte de los requisitos
relacionados con autenticación y sesiones.

El cumplimiento integral de RF1 y RNF-SEG-03 requiere
especificaciones adicionales.

## 4. Contexto actual

Las especificaciones anteriores proporcionan:

- Identificadores UUID.
- Migraciones Flyway V1 a V4.
- Persistencia de usuarios.
- Persistencia de roles.
- Infraestructura de refresh tokens.
- AuthCredentials.
- AuthResult.
- AuthProvider.
- LocalAuthProvider.
- AuthenticationService.
- AuthenticationTransactionService.
- PasswordPolicy.
- AuthParameterService.
- AuthenticationLockPolicy.
- BCrypt con coste 12.
- Bloqueo temporal de cuentas.
- Control de concurrencia.
- Fronteras transaccionales.
- Clock configurable.
- Spring Security en modo STATELESS.
- 604 pruebas automatizadas satisfactorias.

Actualmente no existe:

- JwtEncoder.
- JwtDecoder.
- JwtService.
- Validación de claims.
- Conversión de roles JWT a autoridades.
- Procesamiento de tokens Bearer.
- Endpoint funcional de inicio de sesión.

## 5. Alcance

### 5.1. Incluido

- Incorporación de OAuth2 Resource Server.
- Configuración criptográfica JWT.
- Validación de propiedades JWT.
- Gestión segura del secreto de firma.
- Generación de access tokens.
- Firma mediante HS256.
- Validación de firmas.
- Validación de expiración.
- Validación del instante de emisión.
- Validación de emisor y audiencia.
- Validación de identificadores UUID.
- Validación de claims obligatorios.
- Validación de roles.
- Identificación del tipo de token.
- Conversión de roles a autoridades Spring Security.
- Integración con SecurityFilterChain.
- Procesamiento de tokens Bearer.
- Pruebas unitarias.
- Pruebas criptográficas.
- Pruebas de integración.
- Pruebas arquitectónicas.
- Pruebas de regresión.

### 5.2. Excluido

- Endpoint público de login.
- Emisión de refresh tokens.
- Rotación de refresh tokens.
- Logout.
- Revocación inmediata de access tokens.
- Recuperación de contraseñas.
- Endpoint de cambio de contraseña.
- Autenticación multifactor.
- Autenticación institucional OIDC.
- Integración con el frontend.
- Gestión completa de sesiones.
- Rate limiting HTTP.
- Autorización funcional de los módulos de pasantías.
- Rotación de claves sin interrupción de sesiones.

Las funcionalidades excluidas deberán implementarse
en especificaciones posteriores.

No se habilitarán sesiones públicas completas hasta
resolver las dependencias de seguridad pendientes.

## 6. Decisiones arquitectónicas

### DA-001. Algoritmo de firma

Se utilizará HS256:

    HMAC using SHA-256

El algoritmo utiliza una clave simétrica para generar
y verificar la firma del token.

Justificación:

- El MVP utiliza un backend centralizado.
- El mismo backend emite y valida los tokens.
- Reduce la complejidad operativa inicial.
- Permite utilizar infraestructura criptográfica establecida.

La adopción de HS256 constituye una decisión técnica
de SPEC-005, no una exigencia explícita de la
documentación institucional v1.2.

La futura distribución de servicios deberá evaluar
la conveniencia de utilizar algoritmos asimétricos.

### DA-002. Infraestructura criptográfica

Se utilizarán:

- Spring Security.
- OAuth2 Resource Server.
- Spring Security OAuth2 JOSE.
- Nimbus JOSE + JWT.
- JwtEncoder.
- JwtDecoder.

No se implementarán manualmente operaciones de firma,
procesamiento Base64URL de JWT ni comparación de firmas.

### DA-003. Gestión del secreto

La clave de firma se obtendrá mediante:

    JWT_SECRET

El secreto deberá representar bytes aleatorios
criptográficamente seguros codificados mediante Base64.

La clave decodificada deberá contener al menos 32 bytes.

No se utilizarán:

- Contraseñas humanas como claves de firma.
- Secretos predeterminados.
- Secretos escritos directamente en Java.
- Secretos registrados en Git.
- Secretos incluidos en imágenes Docker.
- Secretos expuestos mediante logs.

### DA-004. Separación de responsabilidades

AuthenticationService continuará siendo responsable
de verificar las credenciales.

JwtService será responsable de generar tokens a partir
de un AuthResult previamente autenticado.

JwtService no deberá:

- Verificar contraseñas.
- Consultar directamente UsuarioRepository.
- Incrementar intentos fallidos.
- Modificar usuarios.
- Gestionar bloqueos de cuentas.

### DA-005. Identidad del usuario

El claim sub contendrá el UUID del usuario.

No se utilizará el correo electrónico como identificador
principal del JWT.

El correo no se incluirá inicialmente en el token,
para reducir la exposición de información personal.

### DA-006. Access tokens de corta duración

La vigencia del access token será de 15 minutos,
conforme a RNF-SEG-03 y CA-17.

El límite deberá validarse mediante la configuración
de la aplicación.

Cualquier modificación de esta duración deberá
documentarse y revisarse respecto a la línea base.

### DA-007. Validación explícita

La aplicación deberá verificar explícitamente:

- Algoritmo admitido.
- Firma.
- Tipo de token.
- Emisor.
- Audiencia.
- Expiración.
- Instante de emisión.
- Identidad.
- Identificador del token.
- Roles.
- Origen de autenticación.
- Indicador de cambio obligatorio de contraseña.

Una firma válida no será suficiente para aceptar
un token cuyo contenido incumpla el contrato.

### DA-008. Gestión temporal

El componente de generación utilizará Clock.

Los validadores temporales deberán utilizar una
fuente temporal compatible y controlable en pruebas.

Se utilizará UTC para los instantes de emisión
y expiración.

### DA-009. Autorización por defecto

Las operaciones no declaradas explícitamente como
públicas deberán requerir autenticación.

No se utilizarán permisos generales para habilitar
todos los futuros endpoints de autenticación.

### DA-010. Separación de tipos de tokens

Los access tokens y refresh tokens deberán mantener
contratos diferenciados.

SPEC-005 no generará refresh tokens.

Los futuros refresh tokens no deberán aceptarse
como credenciales Bearer de acceso.

## 7. Reglas de negocio

### RN-001. Emisión posterior a autenticación

Un access token solamente deberá emitirse después
de obtener un AuthResult válido mediante el flujo
de autenticación establecido.

No se generarán tokens como resultado de:

- Credenciales incorrectas.
- Usuarios inexistentes.
- Cuentas desactivadas.
- Cuentas temporalmente bloqueadas.
- Errores de infraestructura.

El futuro flujo HTTP deberá garantizar esta secuencia.

### RN-002. Vigencia

La duración del access token será de 15 minutos.

La expiración se calculará mediante:

    exp = iat + 900 segundos

Un token expirado deberá rechazarse.

### RN-003. Identidad

El claim sub deberá contener un UUID válido.

No se admitirán identificadores vacíos,
nulos o incompatibles.

### RN-004. Identificador del token

Cada token deberá contener un identificador único
generado mediante UUID:

    jti

El identificador permitirá distinguir tokens
emitidos para un mismo usuario.

La existencia de jti no implica revocación automática
ni protección completa contra reutilización.

### RN-005. Emisor

El claim iss deberá coincidir con el emisor
configurado por la aplicación.

El emisor inicial propuesto es:

    pasantias-fq

Los entornos deberán utilizar valores coherentes
con su estrategia de aislamiento.

### RN-006. Audiencia

El claim aud deberá identificar al backend autorizado
para procesar el token.

La audiencia inicial propuesta es:

    pasantias-fq-api

Los tokens destinados a otros sistemas deberán
rechazarse.

### RN-007. Roles

Los roles deberán obtenerse exclusivamente de AuthResult.

Los valores admitidos inicialmente son:

- ESTUDIANTE.
- SECRETARIO.
- SUBDECANO.
- ADMIN.

No deberán aceptarse roles desconocidos ni valores
con estructuras incompatibles.

La política de emisión deberá rechazar resultados
sin roles operativos, salvo que posteriormente se
defina un caso de negocio que lo justifique.

### RN-008. Origen de autenticación

El token conservará el origen de autenticación:

    auth_origin

El origen admitido inicialmente es:

    LOCAL

La incorporación de otros proveedores requerirá
una ampliación explícita del contrato.

### RN-009. Cambio obligatorio de contraseña

El token deberá conservar el atributo:

    password_change_required

Su valor deberá ser booleano.

Si el usuario requiere cambio obligatorio de contraseña,
los controles de seguridad deberán impedir el acceso
a recursos funcionales ordinarios.

La implementación futura deberá permitir únicamente
las operaciones necesarias para completar el cambio
de contraseña y cerrar sesión.

Mientras esas operaciones no existan, no se habilitará
el acceso funcional mediante tokens sujetos a esta
restricción.

### RN-010. Información sensible

El JWT no deberá contener:

- Contraseñas.
- Hashes de contraseñas.
- Secretos criptográficos.
- Refresh tokens.
- Cédula.
- Información personal innecesaria.
- Documentos de pasantías.

El contenido JWT está codificado y firmado,
no necesariamente cifrado.

### RN-011. Validación de firma

La firma deberá verificarse utilizando la clave
configurada y el algoritmo HS256.

Se rechazarán:

- Tokens sin firma.
- Algoritmo none.
- Algoritmos no autorizados.
- Firmas incorrectas.
- Tokens alterados.
- Tokens firmados con claves diferentes.

### RN-012. Token inválido

Una solicitud protegida que presente un token
inválido deberá ser rechazada.

La respuesta pública no deberá exponer:

- El secreto de firma.
- El token completo.
- Detalles criptográficos internos.
- Stack traces.
- Información sensible de configuración.

### RN-013. Transporte del access token

El mecanismo HTTP previsto será:

    Authorization: Bearer <access_token>

No se admitirán tokens de acceso enviados mediante:

- Parámetros de consulta.
- URL.
- Cookies de autenticación de acceso.

El uso de refresh tokens mediante cookies será
tratado separadamente.

### RN-014. Ausencia de sesiones HTTP

La aplicación mantendrá:

    SessionCreationPolicy.STATELESS

Spring Security no deberá depender de una sesión
HTTP persistente para validar access tokens.

### RN-015. Configuración inválida

Si la configuración JWT es inexistente o incompatible,
la aplicación deberá impedir su arranque normal.

No se utilizarán claves alternativas silenciosas.

### RN-016. Revocación y estado de usuarios

La validación criptográfica de un JWT no garantiza
que el usuario continúe activo ni que sus roles
permanezcan vigentes.

SPEC-005 no implementa revocación inmediata
de access tokens.

Antes de habilitar sesiones públicas deberán definirse
los controles necesarios para aplicar cambios de:

- Estado de activación.
- Contraseña.
- Roles.
- Cambio obligatorio de contraseña.
- Revocación de sesiones.

La duración de 15 minutos reduce la ventana de
vigencia de credenciales obsoletas, pero no elimina
este riesgo.

## 8. Configuración de la aplicación

### 8.1. Propiedades previstas

| Propiedad | Variable de entorno | Valor inicial |
|---|---|---|
| app.jwt.secret | JWT_SECRET | Obligatorio, sin valor predeterminado |
| app.jwt.expiracion-minutos | JWT_EXPIRACION_MINUTOS | 15 |
| app.jwt.issuer | JWT_ISSUER | pasantias-fq |
| app.jwt.audience | JWT_AUDIENCE | pasantias-fq-api |

### 8.2. Validación de propiedades

La configuración deberá verificar:

- Secreto presente.
- Secreto no vacío.
- Base64 válido.
- Longitud mínima de 32 bytes decodificados.
- Expiración compatible con la política.
- Emisor no vacío.
- Audiencia no vacía.

La validación de longitud no garantiza por sí sola
que la clave tenga suficiente entropía.

La generación de claves deberá utilizar una fuente
criptográficamente segura.

### 8.3. Separación de entornos

Los entornos de desarrollo, pruebas y producción
deberán utilizar secretos independientes.

Las pruebas automatizadas podrán utilizar claves
ficticias destinadas exclusivamente a testing.

Las claves de pruebas no deberán utilizarse en
entornos desplegados.

### 8.4. Protección de representaciones

AppProperties.Jwt no deberá incluir el secreto
en representaciones toString().

Los modelos relacionados con tokens deberán evitar
exponer sus valores completos en logs.

## 9. Contrato JWT

### 9.1. Encabezado

| Campo | Valor |
|---|---|
| alg | HS256 |
| typ | at+jwt |

El encabezado typ identifica el contrato específico
de access token utilizado por la aplicación.

No implica por sí solo conformidad completa con
un perfil OAuth2 de access tokens JWT.

### 9.2. Claims obligatorios

| Claim | Tipo | Descripción |
|---|---|---|
| sub | String | UUID del usuario. |
| iss | String | Emisor autorizado. |
| aud | Array de String | Audiencia autorizada. |
| iat | NumericDate | Instante de emisión. |
| exp | NumericDate | Instante de expiración. |
| jti | String | UUID del token. |
| roles | Array de String | Roles del usuario. |
| auth_origin | String | Origen de autenticación. |
| password_change_required | Boolean | Cambio obligatorio de contraseña. |

### 9.3. Ejemplo ilustrativo

```json
{
  "sub": "550e8400-e29b-41d4-a716-446655440000",
  "iss": "pasantias-fq",
  "aud": ["pasantias-fq-api"],
  "iat": 1795953600,
  "exp": 1795954500,
  "jti": "c85988e3-674f-4d56-a496-9df42e49bc82",
  "roles": ["ESTUDIANTE"],
  "auth_origin": "LOCAL",
  "password_change_required": false
}
```

Los identificadores anteriores son exclusivamente
ilustrativos.

### 9.4. Validación temporal

Se deberá comprobar:

- Presencia de iat.
- Presencia de exp.
- exp posterior a iat.
- Vigencia máxima de 15 minutos.
- Ausencia de emisiones futuras incompatibles.
- Expiración respecto al reloj de validación.
- Validez de nbf cuando esté presente.

La tolerancia temporal inicial propuesta será cero
segundos, dado que el MVP utiliza el mismo backend
como emisor y validador.

Cualquier tolerancia adicional deberá justificarse
por necesidades operativas.

### 9.5. Conversión de autoridades

| Rol JWT | Autoridad Spring Security |
|---|---|
| ESTUDIANTE | ROLE_ESTUDIANTE |
| SECRETARIO | ROLE_SECRETARIO |
| SUBDECANO | ROLE_SUBDECANO |
| ADMIN | ROLE_ADMIN |

No se deberán construir autoridades a partir de
valores arbitrarios que no hayan sido validados.

## 10. Requisitos funcionales

| ID | Requisito |
|---|---|
| RF-001 | Configurar OAuth2 Resource Server. |
| RF-002 | Configurar JwtEncoder. |
| RF-003 | Configurar JwtDecoder. |
| RF-004 | Generar access tokens firmados mediante HS256. |
| RF-005 | Utilizar AuthResult como fuente de identidad. |
| RF-006 | Incorporar UUID del usuario como subject. |
| RF-007 | Incorporar identificador único del token. |
| RF-008 | Incorporar emisor y audiencia. |
| RF-009 | Incorporar instante de emisión y expiración. |
| RF-010 | Aplicar vigencia de 15 minutos. |
| RF-011 | Incorporar roles. |
| RF-012 | Conservar origen de autenticación. |
| RF-013 | Conservar cambio obligatorio de contraseña. |
| RF-014 | Validar la firma criptográfica. |
| RF-015 | Rechazar tokens expirados. |
| RF-016 | Rechazar emisores incompatibles. |
| RF-017 | Rechazar audiencias incompatibles. |
| RF-018 | Rechazar algoritmos no autorizados. |
| RF-019 | Rechazar claims obligatorios inexistentes. |
| RF-020 | Validar estructura y valores de claims. |
| RF-021 | Convertir roles válidos a autoridades. |
| RF-022 | Procesar tokens Bearer. |
| RF-023 | Mantener seguridad STATELESS. |
| RF-024 | Validar la configuración durante el arranque. |
| RF-025 | Proteger recursos no públicos. |
| RF-026 | Evitar exposición del secreto y tokens completos. |
| RF-027 | Rechazar tipos de tokens incompatibles. |
| RF-028 | Impedir acceso ordinario cuando se requiera cambio de contraseña. |

## 11. Requisitos no funcionales

### RNF-001. Seguridad criptográfica

- Utilizar bibliotecas establecidas.
- Utilizar una clave de al menos 256 bits.
- Restringir explícitamente el algoritmo.
- Verificar firmas y claims.
- No desarrollar algoritmos propios.

### RNF-002. Confidencialidad

- No registrar secretos.
- No registrar tokens completos.
- No incorporar credenciales al JWT.
- Utilizar HTTPS en entornos institucionales.
- Mantener las claves fuera del repositorio.

### RNF-003. Mantenibilidad

- Aplicar Clean Code.
- Aplicar SOLID.
- Centralizar configuración.
- Separar generación, validación y autorización.
- Evitar duplicación de lógica.
- Utilizar nombres descriptivos.

### RNF-004. Testabilidad

- Inyección de dependencias mediante constructor.
- Utilización de Clock.
- Pruebas criptográficas reales.
- Pruebas de configuración.
- Pruebas de integración HTTP.
- Validación arquitectónica mediante ArchUnit.

### RNF-005. Compatibilidad

Las 604 pruebas de SPEC-004 deberán continuar
funcionando o adaptarse justificadamente cuando
cambien requisitos de configuración.

Las adaptaciones de secretos ficticios no deberán
reducir los controles de seguridad de producción.

### RNF-006. Disponibilidad

La validación criptográfica ordinaria no deberá
requerir verificar nuevamente la contraseña.

No deberá ejecutarse BCrypt para cada solicitud
HTTP autenticada mediante JWT.

No se establecerán objetivos de capacidad sin
pruebas de rendimiento correspondientes.

### RNF-007. Principio de mínimo privilegio

Los tokens deberán contener únicamente los claims
necesarios para identificar y autorizar al usuario.

La existencia de una autoridad no sustituye
las reglas de autorización específicas de cada
operación de negocio.

### RNF-008. Extensibilidad

La implementación deberá facilitar:

- Incorporación futura de refresh tokens.
- Incorporación futura de OIDC.
- Rotación de claves.
- Aplicación de políticas de revocación.
- Ampliación de controles RBAC.

## 12. Arquitectura propuesta

### 12.1. Organización de paquetes

    ec.edu.uce.fq.pasantias/
    |
    |-- auth/
    |   |
    |   |-- jwt/
    |   |   |-- JwtService.java
    |   |   |-- JwtClaimsValidator.java
    |   |   |-- JwtAuthorityConverter.java
    |   |
    |   |-- model/
    |   |   |-- AccessToken.java
    |   |   |-- AuthResult.java
    |   |
    |   |-- exception/
    |   |   |-- JwtConfigurationException.java
    |   |
    |   |-- provider/
    |   |-- persistence/
    |   |-- policy/
    |   |-- service/
    |
    |-- config/
        |-- AppProperties.java
        |-- JwtConfig.java
        |-- SecurityConfig.java
        |-- TimeConfig.java

La estructura representa el diseño inicial.

Los nombres podrán ajustarse durante la implementación
si existe una justificación técnica.

### 12.2. Diagrama de componentes

```mermaid
flowchart TD
    Caller["Internal authentication flow"]
    AS["AuthenticationService"]
    AR["AuthResult"]
    JS["JwtService"]
    JE["JwtEncoder"]
    JD["JwtDecoder"]
    JC["JwtConfig"]
    JP["AppProperties.Jwt"]
    JV["JwtClaimsValidator"]
    AC["JwtAuthorityConverter"]
    SC["SecurityFilterChain"]
    Clock["Clock"]
    Resources["Protected resources"]

    Caller --> AS
    AS --> AR
    Caller --> JS
    JS --> AR
    JS --> JE
    JS --> Clock
    JC --> JP
    JC --> JE
    JC --> JD
    JD --> JV
    JV --> Clock
    SC --> JD
    SC --> AC
    SC --> Resources
```

AuthenticationService no deberá depender directamente
de JwtService.

La futura capa de aplicación coordinará ambos servicios.

## 13. Responsabilidades de los componentes

### 13.1. JwtService

Responsable de generar access tokens.

Funciones:

- Recibir AuthResult.
- Obtener el instante actual.
- Calcular la expiración.
- Generar jti.
- Construir claims.
- Solicitar la firma a JwtEncoder.
- Devolver AccessToken.

No deberá consultar directamente repositorios.

### 13.2. JwtConfig

Responsable de configurar:

- Clave criptográfica.
- JwtEncoder.
- JwtDecoder.
- Algoritmo admitido.
- Validadores de tokens.

Deberá reutilizar la configuración validada.

### 13.3. JwtClaimsValidator

Responsable de verificar el contrato de claims.

Deberá validar:

- Identidad.
- Emisor.
- Audiencia.
- Identificador del token.
- Roles.
- Origen.
- Cambio obligatorio de contraseña.
- Coherencia temporal.

Podrá delegar validaciones estándar a los
validadores proporcionados por Spring Security.

### 13.4. JwtAuthorityConverter

Responsable de convertir los roles JWT previamente
validados en autoridades de Spring Security.

No deberá aceptar valores desconocidos.

No deberá ampliar los privilegios originales.

La restricción de cambio obligatorio de contraseña
deberá aplicarse efectivamente en la autorización,
no solamente mediante conversión de roles.

### 13.5. AccessToken

Modelo que representa el token emitido.

Atributos propuestos:

- tokenValue.
- issuedAt.
- expiresAt.
- tokenType.

Deberá evitar exponer tokenValue en toString().

### 13.6. AppProperties.Jwt

Responsable de representar la configuración externa:

- Secreto.
- Expiración.
- Emisor.
- Audiencia.

Deberá proporcionar una representación segura
que no revele el secreto.

### 13.7. SecurityConfig

Responsable de integrar:

- OAuth2 Resource Server.
- Validación JWT.
- Conversión de autoridades.
- Seguridad STATELESS.
- Protección de recursos.
- Tratamiento de solicitudes no autenticadas.
- Restricción de cambio obligatorio de contraseña.

La configuración deberá mantener BCrypt con coste 12.

### 13.8. AuthenticationService

Conservará las responsabilidades establecidas
en SPEC-004.

No generará tokens directamente.

No modificará su contrato AuthResult sin una
justificación técnica.

### 13.9. TimeConfig

Proporcionará Clock como dependencia temporal.

Se utilizará en generación y validación JWT
cuando corresponda.

## 14. Flujo de generación del token

```mermaid
sequenceDiagram
    participant C as Internal application flow
    participant AS as AuthenticationService
    participant JS as JwtService
    participant CLK as Clock
    participant JE as JwtEncoder

    C->>AS: Authenticate credentials

    alt Authentication rejected
        AS-->>C: Authentication exception
        Note over C: No access token issued
    else Authentication successful
        AS-->>C: AuthResult
        C->>JS: Generate access token
        JS->>CLK: Current instant
        CLK-->>JS: Issued at
        JS->>JS: Build validated claims
        JS->>JE: Encode and sign
        JE-->>JS: Signed JWT
        JS-->>C: AccessToken
    end
```

La emisión deberá ocurrir después de que
AuthenticationService haya completado correctamente
la operación transaccional de autenticación.

No se generarán tokens para resultados rechazados.

El controlador HTTP que coordinará este flujo
queda fuera del alcance de SPEC-005.

## 15. Flujo de validación del token

```mermaid
flowchart TD
    A["Protected HTTP request"]
    B{"Bearer token present?"}
    C["JwtDecoder"]
    D{"Valid signature and algorithm?"}
    E{"Valid claims and token type?"}
    F["Convert roles to authorities"]
    G{"Password change required?"}
    H["Apply authorization rules"]
    I{"Authorized?"}
    J["HTTP 401"]
    K["HTTP 403"]
    L["Protected resource"]

    A --> B
    B -->|No| J
    B -->|Yes| C
    C --> D
    D -->|No| J
    D -->|Yes| E
    E -->|No| J
    E -->|Yes| F
    F --> G
    G -->|Yes| K
    G -->|No| H
    H --> I
    I -->|No| K
    I -->|Yes| L
```

El diagrama representa recursos funcionales
ordinarios protegidos.

Las futuras operaciones específicas de cambio
de contraseña deberán disponer de reglas de
autorización explícitas.

## 16. Estrategia de seguridad HTTP

### 16.1. Recursos públicos

Se revisarán los recursos actualmente permitidos:

- /actuator/health/**
- /actuator/info
- /api/docs/**
- /api/swagger-ui/**
- /api/swagger-ui.html

La exposición de documentación y detalles de
infraestructura deberá evaluarse según el entorno.

### 16.2. Recursos de autenticación

La regla general:

    /api/auth/**

Deberá sustituirse por permisos explícitos cuando
se incorporen los endpoints correspondientes.

SPEC-005 no creará endpoints públicos funcionales
de autenticación.

### 16.3. Recursos protegidos

Las solicitudes sin autenticación válida deberán
rechazarse.

La autorización funcional de los módulos de
pasantías deberá implementarse posteriormente.

### 16.4. Respuestas HTTP

| Escenario | Resultado esperado |
|---|---|
| Solicitud protegida sin token | HTTP 401 |
| Token alterado | HTTP 401 |
| Token expirado | HTTP 401 |
| Token incompatible | HTTP 401 |
| Token válido sin permisos suficientes | HTTP 403 |
| Cambio obligatorio de contraseña en recurso ordinario | HTTP 403 |
| Token válido con permisos suficientes | Continuar procesamiento |

Las pruebas HTTP podrán utilizar controladores
disponibles exclusivamente en el contexto de testing.

No se introducirán endpoints de prueba en producción.

### 16.5. Protección CSRF

La autenticación Bearer mediante Authorization
no depende de cookies de acceso.

La incorporación futura de refresh tokens mediante
cookies requerirá revisar la estrategia CSRF.

No deberá considerarse la desactivación actual
de CSRF como una decisión definitiva para todos
los mecanismos futuros de autenticación.

## 17. Dependencias Maven

Se propone incorporar el starter OAuth2 Resource
Server compatible con Spring Boot 4.1.2.

La versión deberá administrarse mediante el
parent de Spring Boot.

Se verificará que las dependencias resueltas
incluyan:

- Spring Security OAuth2 Resource Server.
- Spring Security OAuth2 JOSE.
- Nimbus JOSE + JWT.

No se fijarán manualmente versiones transitivas
sin una justificación de compatibilidad.

Se evaluará la incorporación de las herramientas
de pruebas específicas de Spring Security.

El nombre exacto del starter y las APIs disponibles
deberán verificarse antes de modificar pom.xml.

## 18. Impacto sobre PostgreSQL

SPEC-005 no requiere inicialmente nuevas tablas
ni nuevas migraciones.

Se conservarán las migraciones:

- V1__esquema_inicial.sql.
- V2__migracion_identificadores_uuid.sql.
- V3__esquema_autenticacion.sql.
- V4__limites_operativos_autenticacion.sql.

Los access tokens no se almacenarán en PostgreSQL
durante esta especificación.

La tabla refresh_token se conservará sin cambios.

La futura estrategia de revocación podrá requerir
cambios de persistencia, los cuales deberán
documentarse mediante otra especificación.

## 19. Estrategia de pruebas

### 19.1. Pruebas de configuración

- Secreto inexistente.
- Secreto vacío.
- Base64 inválido.
- Clave inferior a 32 bytes.
- Clave compatible.
- Expiración incompatible.
- Emisor vacío.
- Audiencia vacía.
- Representaciones que no expongan secretos.

### 19.2. Pruebas de generación JWT

- Generación desde AuthResult.
- Algoritmo HS256.
- Tipo de token.
- Subject UUID.
- Emisor.
- Audiencia.
- Instante de emisión.
- Expiración de 15 minutos.
- Identificadores jti diferentes.
- Conservación de roles.
- Conservación del origen.
- Conservación del cambio obligatorio de contraseña.
- Ausencia de credenciales sensibles.

### 19.3. Pruebas de validación criptográfica

- Token correctamente firmado.
- Firma alterada.
- Payload alterado.
- Encabezado alterado.
- Clave incorrecta.
- Algoritmo none.
- Algoritmos incompatibles.
- Token malformado.
- Tipo de token incompatible.

### 19.4. Pruebas de validación de claims

- Subject inexistente.
- Subject incompatible.
- Emisor inexistente.
- Emisor incorrecto.
- Audiencia inexistente.
- Audiencia incorrecta.
- Expiración inexistente.
- Token expirado.
- Emisión futura.
- Expiración anterior a emisión.
- Vigencia superior a la política.
- jti inválido.
- Roles inexistentes.
- Roles vacíos.
- Roles desconocidos.
- Tipos de datos incompatibles.
- Origen de autenticación inválido.
- Indicador obligatorio de contraseña inexistente.
- Indicador obligatorio de contraseña no booleano.

### 19.5. Pruebas temporales

Se utilizarán relojes controlados para verificar:

- Emisión.
- Vigencia.
- Instante inmediatamente anterior a la expiración.
- Instante exacto de expiración.
- Instante posterior a la expiración.
- Coherencia entre generación y validación.

Las pruebas no deberán depender innecesariamente
del tiempo real ni de pausas artificiales.

### 19.6. Pruebas de autoridades

- Conversión de cada rol permitido.
- Conversión de múltiples roles.
- Rechazo de roles desconocidos.
- Ausencia de escalamiento de privilegios.
- Restricción efectiva de cambio de contraseña.

### 19.7. Pruebas HTTP

- Solicitud pública permitida.
- Solicitud protegida sin token.
- Solicitud protegida con token válido.
- Solicitud con token inválido.
- Solicitud con token expirado.
- Acceso autorizado según rol.
- Acceso rechazado según rol.
- Rechazo por cambio obligatorio de contraseña.
- Ausencia de sesiones HTTP de autenticación.

Las pruebas deberán incluir tokens realmente
firmados y procesados por el JwtDecoder configurado.

No será suficiente simular todas las autenticaciones
mediante mocks del contexto de seguridad.

### 19.8. Pruebas arquitectónicas

Se evaluarán las siguientes restricciones:

- JwtService no depende de repositorios.
- JwtService no depende de PasswordEncoder.
- JwtService no modifica usuarios.
- AuthenticationService no depende de JwtService.
- JwtClaimsValidator no modifica datos persistentes.
- JwtAuthorityConverter no consulta directamente
  la base de datos.
- Los modelos JWT no dependen de servicios.
- La configuración criptográfica permanece
  centralizada.

### 19.9. Pruebas de regresión

Línea base:

    604 pruebas satisfactorias

Comando previsto:

    mvn -f backend/pom.xml clean verify

Los resultados finales se documentarán mediante
Maven Surefire.

No se asignará anticipadamente una cantidad
definitiva de pruebas nuevas.

## 20. Criterios de aceptación

| ID | Criterio |
|---|---|
| CA-001 | OAuth2 Resource Server está configurado. |
| CA-002 | La clave JWT es obligatoria. |
| CA-003 | Se rechazan claves incompatibles. |
| CA-004 | JwtEncoder genera tokens HS256. |
| CA-005 | JwtDecoder verifica firmas válidas. |
| CA-006 | Los tokens alterados son rechazados. |
| CA-007 | Los algoritmos no autorizados son rechazados. |
| CA-008 | El subject contiene un UUID válido. |
| CA-009 | Cada token contiene jti válido. |
| CA-010 | El emisor se valida correctamente. |
| CA-011 | La audiencia se valida correctamente. |
| CA-012 | Los tokens tienen vigencia de 15 minutos. |
| CA-013 | Los tokens expirados son rechazados. |
| CA-014 | Los claims obligatorios se validan. |
| CA-015 | Los roles desconocidos son rechazados. |
| CA-016 | Los roles válidos se convierten en autoridades. |
| CA-017 | El origen de autenticación se conserva. |
| CA-018 | El cambio obligatorio de contraseña se conserva. |
| CA-019 | Los recursos ordinarios aplican la restricción de cambio de contraseña. |
| CA-020 | No se exponen contraseñas ni hashes. |
| CA-021 | No se exponen secretos de firma. |
| CA-022 | Los recursos protegidos requieren autenticación. |
| CA-023 | Los permisos insuficientes generan rechazo. |
| CA-024 | Spring Security conserva el modo STATELESS. |
| CA-025 | La generación utiliza Clock. |
| CA-026 | La validación temporal es verificable mediante pruebas. |
| CA-027 | Las migraciones históricas permanecen inalteradas. |
| CA-028 | No se implementan algoritmos criptográficos propios. |
| CA-029 | La regresión del backend es satisfactoria. |
| CA-030 | El tipo de access token se valida explícitamente. |
| CA-031 | Las restricciones arquitectónicas son satisfactorias. |
| CA-032 | No se habilitan sesiones públicas incompletas. |
| CA-033 | La aplicación rechaza configuraciones JWT inválidas durante el arranque. |
| CA-034 | Se documentan las limitaciones de revocación y vigencia de roles. |

## 21. Matriz de trazabilidad preliminar

| Requisito oficial | Implementación prevista | Cobertura |
|---|---|---|
| RF1 | JwtService y SecurityConfig | Parcial |
| CA-17 | Access token de 15 minutos | Parcial |
| RNF-SEG-01 | Reutilización de SPEC-004 | Parcial |
| RNF-SEG-02 | Compatibilidad con transporte HTTPS | Parcial |
| RNF-SEG-03 | Generación y validación de JWT | Parcial |
| ADR-004 | Separación de AuthProvider y JwtService | Relacionada |

La emisión de refresh tokens, logout, revocación,
protección del transporte y autorización funcional
requieren actividades adicionales.

No se declarará cumplimiento integral de estos
requisitos únicamente por completar SPEC-005.

## 22. Riesgos técnicos

| ID | Riesgo | Prioridad | Mitigación |
|---|---|---|---|
| RT-001 | Secreto criptográfico débil | Alta | Generación criptográfica y validación. |
| RT-002 | Exposición del secreto | Alta | Variables externas y representaciones redactadas. |
| RT-003 | Algoritmos incompatibles | Alta | Restricción explícita a HS256. |
| RT-004 | Tokens alterados | Alta | Validación criptográfica. |
| RT-005 | Tokens expirados aceptados | Alta | Validación temporal. |
| RT-006 | Escalamiento de privilegios | Alta | Validación y conversión controlada de roles. |
| RT-007 | Confusión entre tipos de tokens | Alta | Validación de typ y contratos separados. |
| RT-008 | Claims incompletos | Alta | Validadores explícitos. |
| RT-009 | Reutilización de tokens robados | Alta | HTTPS y vigencia reducida. |
| RT-010 | Access tokens vigentes después de desactivar usuarios | Alta | Estrategia de revocación pendiente. |
| RT-011 | Roles JWT desactualizados | Alta | Control de vigencia y estado pendiente. |
| RT-012 | Acceso antes del cambio obligatorio de contraseña | Alta | Restricción efectiva de autorización. |
| RT-013 | Incompatibilidad de dependencias | Media | Gestión de versiones de Spring Boot. |
| RT-014 | Regresión de pruebas existentes | Media | Suite completa de regresión. |
| RT-015 | Exposición de tokens mediante logs | Alta | Representaciones seguras. |
| RT-016 | Uso de claves de pruebas en producción | Alta | Separación de entornos. |
| RT-017 | Rotación abrupta de claves | Alta | Procedimiento operativo pendiente. |
| RT-018 | Confusión entre autenticación y autorización | Alta | Separación de responsabilidades y pruebas HTTP. |

## 23. Limitaciones previstas

- HS256 utiliza la misma clave para emitir y verificar.
- Un componente que posea la clave puede generar tokens.
- La firma no cifra el contenido del JWT.
- La validación criptográfica no comprueba por sí sola
  el estado actual del usuario.
- Los tokens pueden reutilizarse mientras sean válidos.
- jti no constituye un mecanismo de revocación.
- No se implementa una lista de tokens revocados.
- No se implementa rotación de refresh tokens.
- No se habilitan sesiones públicas completas.
- No se realizan pruebas de rendimiento bajo carga.

Estas limitaciones deberán permanecer documentadas
hasta su resolución en las especificaciones
correspondientes.

## 24. Plan de implementación

1. Aprobar la especificación técnica.
2. Crear la rama feature/jwt-security.
3. Verificar dependencias compatibles.
4. Actualizar pom.xml.
5. Ampliar AppProperties.
6. Actualizar application.yml.
7. Validar el secreto criptográfico.
8. Adaptar configuración de pruebas.
9. Implementar AccessToken.
10. Implementar JwtConfig.
11. Implementar JwtService.
12. Implementar validadores de claims.
13. Implementar JwtAuthorityConverter.
14. Actualizar SecurityConfig.
15. Aplicar restricciones de cambio de contraseña.
16. Implementar pruebas unitarias.
17. Implementar pruebas criptográficas.
18. Implementar pruebas HTTP.
19. Implementar restricciones arquitectónicas.
20. Ejecutar regresión completa.
21. Validar Docker.
22. Actualizar documentación.
23. Consolidar evidencias.
24. Organizar commits.
25. Crear Pull Request hacia dev.

## 25. Definition of Done

### 25.1. Implementación

- [ ] Dependencias configuradas.
- [ ] Propiedades JWT validadas.
- [ ] Secreto criptográfico protegido.
- [ ] JwtEncoder implementado.
- [ ] JwtDecoder implementado.
- [ ] Generación de access tokens implementada.
- [ ] Validación de claims implementada.
- [ ] Conversión de autoridades implementada.
- [ ] Spring Security integrado.
- [ ] Restricción de cambio de contraseña implementada.

### 25.2. Validación

- [ ] Pruebas unitarias satisfactorias.
- [ ] Pruebas criptográficas satisfactorias.
- [ ] Pruebas HTTP satisfactorias.
- [ ] Pruebas arquitectónicas satisfactorias.
- [ ] Regresión completa satisfactoria.
- [ ] Auditoría técnica realizada.
- [ ] Entorno Docker validado.

### 25.3. Documentación

- [ ] Especificación actualizada.
- [ ] Decisiones arquitectónicas documentadas.
- [ ] Diagramas actualizados.
- [ ] Riesgos y limitaciones registrados.
- [ ] SPEC-005-validation.md elaborado.

### 25.4. Integración

- [ ] Commits organizados.
- [ ] Rama publicada en GitHub.
- [ ] Pull Request creado.
- [ ] Pull Request revisado.
- [ ] Cambios integrados en dev.

SPEC-005 se considerará cerrada únicamente cuando
se completen las actividades correspondientes a
su alcance.

## 26. Entregables

- SPEC-005-jwt.md.
- Configuración criptográfica JWT.
- Servicio de generación de access tokens.
- Validadores de tokens.
- Conversión de autoridades.
- Integración con Spring Security.
- Pruebas automatizadas.
- SPEC-005-validation.md.
- Commits organizados.
- Pull Request hacia dev.

## 27. Próxima especificación

Propuesta:

    SPEC-006 - Refresh Token and Session Management

La siguiente especificación deberá considerar:

- Refresh tokens criptográficamente aleatorios.
- Duración de 8 horas.
- Almacenamiento exclusivo del hash.
- Rotación de tokens.
- Revocación de tokens.
- Control de reutilización.
- Cookies HttpOnly.
- Cookies Secure.
- SameSite=Strict.
- Estrategia CSRF.
- Coordinación con cambios de contraseña.
- Coordinación con desactivación de usuarios.
- Estrategia de invalidación de sesiones activas.

El alcance definitivo deberá contrastarse con la
documentación oficial v1.2 antes de comenzar
su implementación.
