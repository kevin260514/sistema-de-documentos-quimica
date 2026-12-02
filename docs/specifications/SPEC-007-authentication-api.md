

\# SPEC-007 - Authentication API and Session Security



\## 1. Specification Information



| Attribute | Description |

|-----------|-------------|

| Specification | SPEC-007 |

| Project | Internship Management System - Faculty of Chemistry |

| Institution | Universidad Central del Ecuador |

| Component | Backend Authentication and Session Security |

| Version | 1.0 |

| Branch | feature/authentication-api |

| Dependency | SPEC-006 |

| Status | Implemented - Final validation pending |



\## 2. Objective



Provide a secure authentication API based on the existing

authentication, JWT and refresh token infrastructure.



The implementation establishes the security foundation

required by subsequent functional modules of the

Internship Management System.



The solution prioritizes security, transactional

consistency, maintainability, separation of responsibilities

and automated verification.



\## 3. Technology Stack



| Technology | Responsibility |

|------------|----------------|

| Java 21 | Backend programming language |

| Spring Boot | Application infrastructure |

| Spring Security | Authentication and authorization |

| Spring Data JPA | Persistence abstraction |

| PostgreSQL 16 | Relational database |

| Flyway | Database migration management |

| JWT | Access token representation |

| BCrypt | Password hashing |

| SHA-256 | Refresh token hashing |

| Maven | Build and dependency management |

| JUnit 5 | Automated testing |

| Mockito | Unit testing and dependency simulation |

| Testcontainers | PostgreSQL integration testing |

| ArchUnit | Architecture verification |

| Docker Compose | Container orchestration |

| Nginx | Reverse proxy and HTTPS termination |



\## 4. Functional Scope



The authentication module provides:



\- User authentication using email and password.

\- Access token generation.

\- Refresh token issuance.

\- Session renewal.

\- Refresh token rotation.

\- Refresh token reuse detection.

\- Individual session logout.

\- Global session logout.

\- Authenticated user information.

\- Mandatory password change.

\- Configurable failed authentication attempts.

\- Temporary account lockout.

\- Automatic session revocation.

\- Expired refresh token cleanup.



User registration, administrative user management and

password recovery are outside the scope of SPEC-007.



\## 5. API Endpoints



All authentication endpoints use the following base path:



&#x20;   /api/auth



| Method | Endpoint | Authorization |

|--------|----------|---------------|

| GET | /csrf | Public |

| POST | /login | Public with CSRF protection |

| POST | /refresh | Refresh cookie and CSRF protection |

| POST | /logout | Bearer JWT and CSRF protection |

| POST | /logout-all | Bearer JWT and CSRF protection |

| POST | /change-password | Bearer JWT and CSRF protection |

| GET | /me | Bearer JWT |



Public authentication endpoints remain subject to

the authentication API enablement configuration.



State-changing requests require an explicitly

authorized Origin header.



\### 5.1. CSRF Token



GET /api/auth/csrf



Provides the CSRF token required by authentication

requests that modify application state.



Response:



&#x20;   {

&#x20;       "headerName": "X-CSRF-TOKEN",

&#x20;       "token": "<csrf-token>"

&#x20;   }



\### 5.2. Login



POST /api/auth/login



Request:



&#x20;   {

&#x20;       "correo": "user@example.com",

&#x20;       "password": "<password>"

&#x20;   }



Successful authentication returns HTTP 200.



The access token is included in the response body.

The refresh token is delivered through a secure cookie.



\### 5.3. Session Response



Login and session renewal return the following structure:



&#x20;   {

&#x20;       "accessToken": "<access-token>",

&#x20;       "tokenType": "Bearer",

&#x20;       "expiresAt": "<expiration-timestamp>",

&#x20;       "usuarioId": "<user-uuid>",

&#x20;       "roles": \["ESTUDIANTE"],

&#x20;       "debeCambiarPassword": false

&#x20;   }



Refresh tokens and password hashes are never included

in the JSON response.



\### 5.4. Session Renewal



POST /api/auth/refresh



The refresh token is obtained from the authentication

cookie.



The operation validates the session and rotates the

refresh token before returning a new access token.



The original absolute session expiration is preserved.



\### 5.5. Individual Logout



POST /api/auth/logout



Revokes the session associated with the authenticated

JWT session identifier.



Returns HTTP 204 and clears the refresh token cookie.



\### 5.6. Global Logout



POST /api/auth/logout-all



Revokes all sessions associated with the authenticated

user.



Returns HTTP 204 and clears the refresh token cookie.



\### 5.7. Password Change



POST /api/auth/change-password



Request:



&#x20;   {

&#x20;       "actual": "<current-password>",

&#x20;       "nueva": "<new-password>"

&#x20;   }



The operation validates the current password and applies

the centralized password policy.



A successful password change revokes existing sessions

and clears the refresh token cookie.



Returns HTTP 204 on success.



The user must authenticate again using the new password.



\### 5.8. Authenticated User Information



GET /api/auth/me



Response:



&#x20;   {

&#x20;       "usuarioId": "<user-uuid>",

&#x20;       "roles": \["ESTUDIANTE"],

&#x20;       "debeCambiarPassword": false

&#x20;   }



\### 5.9. HTTP Response Codes



| Status | Description |

|--------|-------------|

| 200 | Successful authentication or information retrieval |

| 204 | Successful operation without response body |

| 400 | Invalid request or password policy violation |

| 401 | Invalid credentials or authentication session |

| 403 | Forbidden request or security policy violation |



Authentication errors must not disclose unnecessary

information about account existence or internal

security state.



\## 6. Software Architecture



The implementation preserves the existing modular

backend architecture.



\### 6.1. Presentation Layer



AuthenticationController exposes the REST endpoints

and delegates application operations to services.



Responsibilities:



\- HTTP request validation.

\- Response construction.

\- Authentication cookie management.

\- HTTP status handling.

\- Generic authentication error responses.



Business rules must not be implemented directly

inside REST controllers.



\### 6.2. Application Services



AuthenticationService:



\- Coordinates credential authentication.

\- Translates authentication outcomes into application

&#x20; responses and exceptions.



AuthenticationTransactionService:



\- Executes transactional credential authentication.

\- Coordinates account state changes.

\- Registers failed authentication attempts.

\- Applies account lockout rules.



SessionService:



\- Coordinates login and session renewal.

\- Coordinates JWT issuance.

\- Manages individual and global logout.

\- Maintains transactional session consistency.



RefreshTokenTransactionService:



\- Manages refresh token rotation.

\- Validates refresh token state.

\- Detects token reuse.

\- Coordinates session revocation.



PasswordChangeService:



\- Validates the authenticated user and session.

\- Verifies the current password.

\- Delegates password policy validation.

\- Updates the stored password hash.

\- Coordinates password change transactions.



RefreshTokenCleanupService:



\- Removes expired refresh token records.

\- Executes scheduled database maintenance.



\### 6.3. Security Components



JwtService:



\- Generates cryptographically signed access tokens.

\- Does not access persistence repositories.



JwtClaimsValidator:



\- Validates JWT claims and temporal restrictions.



JwtAuthorityConverter:



\- Converts validated role claims into Spring Security

&#x20; authorities.



SessionAccessValidator:



\- Validates the current user and session state.

\- Prevents access through revoked or invalid sessions.



PasswordPolicy:



\- Centralizes password validation rules.

\- Separates new password requirements from technical

&#x20; BCrypt restrictions.



AuthHttpSecurity:



\- Configures CORS restrictions.

\- Configures CSRF token handling.

\- Validates authorized request origins.



SecurityConfig:



\- Defines authentication and authorization rules.

\- Restricts unauthorized access.

\- Enforces mandatory password change restrictions.



\### 6.4. Persistence Layer



The persistence infrastructure uses repositories

and PostgreSQL constraints to maintain data integrity.



Relevant tables:



\- usuario

\- usuario\_rol

\- parametro\_sistema

\- refresh\_token



Persistence entities must not be exposed directly

through authentication API responses.



\## 7. Security Architecture



\### 7.1. Access Tokens



Access tokens:



\- Use JWT representation.

\- Are signed using the configured symmetric key.

\- Have a maximum lifetime of 15 minutes.

\- Include the authenticated user identifier.

\- Include role information.

\- Include the mandatory password change indicator.

\- Include a session family identifier.



JWT validation includes cryptographic validation,

claim validation and current session validation.



A valid signature alone is insufficient to authorize

a request.



The frontend must keep access tokens in memory.

Persistent browser storage is not recommended.



Frontend integration is outside the implementation

scope of this specification.



\### 7.2. Refresh Tokens



Refresh tokens:



\- Are cryptographically generated.

\- Have an absolute session lifetime of eight hours.

\- Are stored in the database as SHA-256 hashes.

\- Are delivered through secure cookies.

\- Are rotated during successful session renewal.

\- Cannot extend the original absolute session lifetime.



Raw refresh tokens must not be persisted or logged.



\### 7.3. Cookie Security



Refresh token cookies use:



\- HttpOnly.

\- Secure.

\- SameSite Strict.

\- Restricted authentication path.

\- Expiration consistent with the session lifetime.



Authentication requires HTTPS in deployed environments.



\### 7.4. CSRF Protection



Authentication operations that modify state are

protected against cross-site request forgery.



The client obtains a CSRF token from the dedicated

authentication endpoint.



The token must be included in the X-CSRF-TOKEN header

for subsequent protected requests.



The CSRF cookie uses HttpOnly, Secure and

SameSite Strict attributes.



\### 7.5. CORS and Origin Validation



The authentication API uses explicit allowed origins.



Supported request methods:



\- GET

\- POST

\- OPTIONS



Supported request headers:



\- Content-Type

\- Authorization

\- X-CSRF-TOKEN



Credentialed requests are permitted only for explicitly

configured origins.



Wildcard origins must not be used.



\### 7.6. Mandatory Password Change



Users requiring a password change have restricted

application access until the password is updated.



Authentication and password change functionality remain

available according to the configured security rules.



The client must not be considered the authority

responsible for enforcing this restriction.



Enforcement belongs to backend security components.



\### 7.7. Sensitive Information



The application must not log:



\- Plaintext passwords.

\- Password hashes.

\- Raw refresh tokens.

\- Access tokens.

\- JWT signing keys.



Authentication request and response models containing

sensitive data use redacted string representations.



Authentication controller responses include:



&#x20;   Cache-Control: no-store



&#x20;   Pragma: no-cache



Production logging configuration must preserve these

security requirements.



\## 8. Session Lifecycle



\### 8.1. Session Creation



1\. Validate authentication request.

2\. Validate account state.

3\. Verify credentials.

4\. Update successful authentication information.

5\. Create a refresh token family.

6\. Generate an access token.

7\. Commit the transaction.

8\. Return the authentication response.



Unexpected failures during token issuance must

roll back session creation.



\### 8.2. Session Renewal



1\. Obtain the refresh token from the cookie.

2\. Calculate its cryptographic hash.

3\. Locate the corresponding database record.

4\. Validate account and session state.

5\. Revoke the previous refresh token.

6\. Generate its successor.

7\. Issue a new access token.

8\. Commit the transaction.

9\. Return the renewed session.



The token family identifier and absolute expiration

remain unchanged.



\### 8.3. Refresh Token Reuse



A previously rotated refresh token cannot be reused.



Detected reuse triggers revocation of the corresponding

session family.



The revocation must remain committed even when the

authentication request is rejected.



\### 8.4. Session Revocation



Existing sessions are invalidated following:



\- Individual logout.

\- Global logout.

\- Password change.

\- Account deactivation.

\- Account lockout.

\- Detected refresh token reuse.

\- Other supported invalid session conditions.



Revoked tokens cannot be restored by ordinary

session renewal.



\### 8.5. Account Lockout



The maximum number of failed authentication attempts

and the lockout duration are configurable.



Relevant system parameters:



\- INTENTOS\_BLOQUEO

\- BLOQUEO\_MIN



Initial configured values:



\- Five consecutive failed attempts.

\- Fifteen minutes of account lockout.



These values are configuration defaults rather

than hardcoded application requirements.



When an account becomes locked, existing sessions

are revoked automatically through migration V6.



Unlocking the account does not restore previously

revoked sessions.



A new authentication operation is required.



\### 8.6. Session Expiration



Expired refresh tokens cannot establish new sessions.



The session family has an absolute expiration,

which is not extended by refresh token rotation.



\## 9. Password Policy



PasswordPolicy centralizes all technical restrictions

and new password validation rules.



\### 9.1. New Password Requirements



\- Minimum length of 15 Unicode code points.

\- Maximum length of 72 UTF-8 bytes.

\- Valid UTF-8 encoding.

\- Non-null and non-empty values.

\- Rejection of configured common passwords.

\- Rejection of the current password during change.



The policy does not require arbitrary combinations

of uppercase characters, lowercase characters,

digits or symbols.



Valid spaces and Unicode characters are supported.



\### 9.2. Existing Password Compatibility



Existing passwords are evaluated using technical

BCrypt restrictions.



The new password minimum length is not imposed

retroactively during credential verification.



This preserves compatibility with previously

established credentials.



\### 9.3. Password Hashing



Passwords are stored using BCrypt.



Plaintext passwords must never be stored.



Hashing configuration remains centralized within

the existing authentication infrastructure.



\## 10. Database Migrations



Database schema changes are managed exclusively

through Flyway versioned migrations.



Previously applied migrations must not be modified.



\### 10.1. Migration V5



File:



&#x20;   V5\_\_gestion\_sesiones\_refresh\_token.sql



Introduces refresh token family management.



Relevant attributes:



\- familia\_id

\- rotado\_desde\_id

\- motivo\_revocacion



Database integrity rules support:



\- Session family consistency.

\- Refresh token rotation chains.

\- Unique token successors.

\- A single non-revoked token per family.

\- Immutable token identity.

\- Consistent revocation metadata.



The migration also supports automatic session

revocation following password changes and

account deactivation.



\### 10.2. Migration V6



File:



&#x20;   V6\_\_revocacion\_sesiones\_por\_bloqueo.sql



Introduces automatic session revocation when

an account becomes locked.



Database function:



&#x20;   revocar\_sesiones\_por\_bloqueo()



Database trigger:



&#x20;   tg\_usuario\_revocar\_sesiones\_bloqueo



Revocation reason:



&#x20;   ESTADO\_USUARIO\_INVALIDO



The migration also revokes existing non-revoked

sessions belonging to currently locked accounts.



Session revocation occurs in the same database

transaction as the account state change.



Unlocking an account does not remove revocation

timestamps or restore invalidated sessions.



\## 11. Transaction Management



Transactional boundaries are designed to maintain

consistency during security-sensitive operations.



The implementation distinguishes between:



\- Expected authentication rejections.

\- Unexpected application failures.



Expected rejections must preserve security-related

state changes, including failed authentication

attempts and token reuse revocation.



Unexpected JWT generation failures must roll back

incomplete session creation or rotation.



\### 11.1. Concurrency



Concurrency protection relies on:



\- Database transactions.

\- Pessimistic user locking where required.

\- Refresh token locking.

\- Database uniqueness constraints.

\- Consistent transaction boundaries.



The implementation must prevent simultaneous

requests from producing multiple valid successors

for the same refresh token.



\### 11.2. Architectural Independence



JWT generation remains independent from:



\- Persistence repositories.

\- Password verification.

\- Persistent user entities.

\- Transaction management infrastructure.



SessionService coordinates JWT generation within

the transactional session workflow.



This preserves separation of responsibilities while

maintaining atomic session operations.



\## 12. Scheduled Maintenance



RefreshTokenCleanupService performs automated

cleanup of expired refresh token records.



Default execution schedule:



&#x20;   0 0 3 \* \* \*



Default timezone:



&#x20;   America/Guayaquil



The default execution time is 03:00 daily.



The schedule and timezone are configurable through

application properties.



Only expired records are deleted.



Active session records must remain unaffected.



Cleanup logs contain aggregate operation results,

not token values.



\## 13. Docker and HTTPS Deployment



\### 13.1. Base Environment



The standard Docker Compose environment contains:



\- PostgreSQL database.

\- Spring Boot backend.

\- Nginx frontend.



The HTTP environment can be started using:



&#x20;   docker compose -f docker-compose.yml up -d --build



Local HTTP address:



&#x20;   http://localhost:8080



The base HTTP environment is intended for local

development and non-authentication functionality.



\### 13.2. HTTPS Environment



The HTTPS configuration uses:



&#x20;   docker-compose.https.yml



&#x20;   frontend/nginx.https.conf



The environment can be started using:



&#x20;   docker compose -f docker-compose.yml -f docker-compose.https.yml up -d --build



Local HTTPS address:



&#x20;   https://localhost:8443



The HTTPS configuration requires the corresponding

local TLS certificate and private key.



TLS files are stored locally under:



&#x20;   infra/tls/



Certificates and private keys must not be committed

to the repository.



\### 13.3. Authentication API Activation



The authentication API remains disabled by default.



Explicit activation is required after configuring

the appropriate HTTPS environment and allowed origins.



Before activation, verify:



\- TLS configuration.

\- JWT signing key configuration.

\- Authorized origins.

\- Secure cookie behavior.

\- Database migration status.

\- Authentication integration tests.



The local HTTPS environment does not constitute

a production deployment or production certification.



\### 13.4. Configuration Management



The repository must not contain:



\- JWT signing secrets.

\- Database credentials intended for production.

\- TLS private keys.

\- Local environment overrides containing secrets.

\- Temporary source code audit exports.



Deployment-specific values must be supplied

through external configuration.



\## 14. Testing Strategy



The implementation uses automated tests at

multiple levels.



\### 14.1. Unit Testing



Unit tests validate:



\- Password policies.

\- Credential authentication.

\- Account lockout behavior.

\- JWT claims.

\- JWT authority conversion.

\- Refresh token generation and hashing.

\- Session access validation.

\- Application service behavior.



\### 14.2. Integration Testing



Integration tests use PostgreSQL Testcontainers.



Relevant scenarios include:



\- Successful authentication.

\- Invalid authentication requests.

\- Token issuance.

\- Token rotation.

\- Token reuse detection.

\- Session revocation.

\- Password change.

\- Account deactivation.

\- Account lockout.

\- Session invalidation after account unlocking.

\- Expired token cleanup.

\- Transaction rollback.



\### 14.3. HTTP Security Testing



Security integration tests verify:



\- Authentication endpoint authorization.

\- CSRF protection.

\- Origin validation.

\- Secure cookie attributes.

\- JWT validation.

\- Mandatory password change restrictions.

\- Invalid session rejection.



\### 14.4. Architecture Testing



ArchUnit verifies architectural restrictions,

including:



\- JWT independence from persistence.

\- JWT independence from password verification.

\- Authentication provider independence from JWT.

\- Separation between authentication and token issuance.

\- Centralization of cryptographic configuration.

\- Independence of token value models.



\### 14.5. Regression Testing



Execute the complete backend validation:



&#x20;   mvn -f backend/pom.xml clean verify



Verify repository formatting:



&#x20;   git diff --check



The latest fully evidenced baseline reported:



| Indicator | Result |

|-----------|--------|

| Tests executed | 1604 |

| Failures | 0 |

| Errors | 0 |

| Skipped | 0 |

| Build | SUCCESS |



Additional tests were incorporated after this baseline.



The final test count must be recorded from the latest

Maven execution before specification closure.



\## 15. Engineering Principles



The implementation follows the existing project

engineering conventions.



\### 15.1. SOLID



Single Responsibility Principle:



Security components maintain clearly defined

responsibilities.



Open/Closed Principle:



Authentication providers allow controlled

extension of authentication mechanisms.



Liskov Substitution Principle:



Alternative implementations must preserve

their declared contracts.



Interface Segregation Principle:



Components must not depend on unrelated operations.



Dependency Inversion Principle:



Application components use dependency injection

and existing abstraction contracts where applicable.



\### 15.2. Clean Code



The implementation prioritizes:



\- Meaningful method and variable names.

\- Explicit responsibilities.

\- Centralized security rules.

\- Reduced duplicated logic.

\- Controlled transaction boundaries.

\- Consistent exception handling.

\- Automated regression testing.

\- Avoidance of unnecessary abstractions.



\### 15.3. DRY



Password validation is centralized in PasswordPolicy.



Database-driven session revocation avoids duplicating

the account lockout revocation logic across services.



Security configuration and cryptographic components

remain centralized.



\## 16. Known Limitations and Technical Debt



\### 16.1. Role Modification and Session Invalidation



Current JWT validation evaluates the user's roles

against the authenticated token.



A role change can invalidate an existing access token.



However, restoring the previous roles may allow

an otherwise valid and non-revoked session to

be accepted again.



Permanent session invalidation following role changes

must be implemented before administrative role

management is enabled.



The future user management specification must

address this requirement.



\### 16.2. Common Password Blocklist



The current password blocklist contains a limited

set of common passwords.



A more comprehensive compromised-password

validation strategy should be evaluated before

production deployment.



\### 16.3. Frontend Authentication Integration



The frontend authentication workflow remains

outside the implementation scope of SPEC-007.



Future frontend development must implement:



\- Access token memory storage.

\- Credentialed requests.

\- CSRF token handling.

\- Session renewal.

\- Mandatory password change navigation.

\- Logout behavior.



\### 16.4. Production Security Hardening



Production readiness requires additional verification of:



\- Trusted TLS certificates.

\- Secret management.

\- Rate limiting.

\- Security monitoring.

\- Audit requirements.

\- Backup and recovery procedures.

\- Deployment-specific authorization policies.



Local integration testing is not a substitute for

production security validation.



\## 17. Acceptance Criteria



| ID | Acceptance Criterion |

|----|----------------------|

| AC-01 | Valid credentials establish a secure session |

| AC-02 | Invalid credentials do not issue tokens |

| AC-03 | Failed authentication attempts are persisted |

| AC-04 | Account lockout follows configured limits |

| AC-05 | Refresh tokens rotate atomically |

| AC-06 | Refresh token reuse revokes the session family |

| AC-07 | Individual logout invalidates its session |

| AC-08 | Global logout invalidates all user sessions |

| AC-09 | Password change revokes existing sessions |

| AC-10 | Account deactivation revokes sessions |

| AC-11 | Account lockout revokes existing sessions |

| AC-12 | Unlocking does not restore revoked sessions |

| AC-13 | CSRF protection rejects invalid requests |

| AC-14 | Unauthorized origins are rejected |

| AC-15 | Secure cookie attributes are enforced |

| AC-16 | Mandatory password change restricts access |

| AC-17 | Expired refresh tokens are cleaned automatically |

| AC-18 | Database migrations execute successfully |

| AC-19 | Architecture tests preserve dependency rules |

| AC-20 | Complete regression reports no failures or errors |

| AC-21 | Local HTTPS environment operates correctly |

| AC-22 | Authentication remains disabled by default |



Acceptance criteria must be supported by automated

test results or appropriate operational evidence.



\## 18. Deliverables



\- Authentication REST API.

\- JWT session validation infrastructure.

\- Refresh token management infrastructure.

\- Password change service.

\- Centralized password policy.

\- CSRF and CORS configuration.

\- Database migrations V5 and V6.

\- Scheduled session cleanup.

\- Docker HTTPS configuration.

\- Automated unit and integration tests.

\- Architecture tests.

\- Technical specification.

\- Regression validation evidence.



\## 19. Definition of Done



SPEC-007 may be closed when:



\- \[x] Authentication API implementation is completed.

\- \[x] Session management is implemented.

\- \[x] Password policy is centralized.

\- \[x] Account lockout revocation is implemented.

\- \[x] Database migrations are incorporated.

\- \[x] HTTPS configuration is incorporated.

\- \[x] Automated test coverage is incorporated.

\- \[x] Architecture rules are updated.

\- \[x] Known limitations are documented.

\- \[ ] Final regression results are recorded.

\- \[ ] Final source code review is completed.

\- \[ ] Changes are committed.

\- \[ ] Changes are integrated into dev.



\## 20. Conclusion



SPEC-007 establishes the authentication and session

security foundation of the Internship Management

System.



The implementation combines secure credential

verification, JWT access tokens, refresh token

rotation, automatic session revocation, transactional

consistency and database integrity mechanisms.



The resulting architecture supports subsequent

functional specifications while maintaining

separation of responsibilities and automated

verification.



The authentication API must remain disabled until

the required deployment and security conditions

are satisfied.
