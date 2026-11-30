

\# SPEC-006 — Refresh Token and Session Management



\## 1. Document Information



| Field | Value |

|---|---|

| Project | Internship Management System — Faculty of Chemistry, UCE |

| Specification | SPEC-006 |

| Title | Refresh Token and Session Management |

| Version | 1.0 |

| Status | Proposed for implementation |

| Base branch | dev |

| Feature branch | feature/refresh-token-security |

| Dependencies | SPEC-003, SPEC-004, SPEC-005 |

| Reference | Official MVP Technical Specification v1.2 |



\## 2. Objective



Implement a secure session lifecycle based on opaque

refresh tokens, cryptographic hashing, transactional

rotation, session revocation, and reuse detection.



The implementation shall extend the existing JWT

infrastructure without duplicating authentication

or persistence responsibilities.



\## 3. Requirements Traceability



| Reference | Requirement |

|---|---|

| RF1 | Authentication, logout and session revocation |

| RN1 | Registered and active users only |

| RN2 | Role-based access control |

| RNF-SEG-02 | Secure HTTPS transport |

| RNF-SEG-03 | Access and refresh token lifecycle |

| CA-17 | Authentication security validation |

| CA-19 | Session-related acceptance criteria |

| ADR-004 | Local authentication provider |

| Section 12.1 | Refresh token persistence model |



\## 4. Existing Infrastructure



The following components shall be reused:



\- AuthenticationService.

\- AuthenticationTransactionService.

\- AuthProvider.

\- LocalAuthProvider.

\- AuthResult.

\- JwtService.

\- JwtClaimsValidator.

\- JwtStrictClaimsConverter.

\- JwtAuthorityConverter.

\- JwtAuthenticationEntryPoint.

\- RefreshToken.

\- RefreshTokenRepository.

\- UsuarioRepository.

\- AuthenticationLockPolicy.

\- AppProperties.

\- TimeConfig.

\- GlobalExceptionHandler.



The existing database migration history consists of:



\- V1\_\_esquema\_inicial.sql.

\- V2\_\_migracion\_identificadores\_uuid.sql.

\- V3\_\_esquema\_autenticacion.sql.

\- V4\_\_limites\_operativos\_autenticacion.sql.



Historical migrations shall not be modified.



\## 5. Implementation Scope



\### 5.1 Included



\- Refresh token configuration.

\- Cryptographically secure token generation.

\- SHA-256 token hashing.

\- Session family identification.

\- Refresh token issuance.

\- Transactional token rotation.

\- Refresh token reuse detection.

\- Session-level revocation.

\- User-level session revocation.

\- Expiration validation.

\- Concurrent request protection.

\- Secure refresh cookie factory.

\- CSRF security design.

\- Integration contracts for access token issuance.

\- Expired token cleanup design.

\- Automated tests.

\- Technical documentation.



\### 5.2 Deferred



\- Public login endpoint.

\- Public refresh endpoint.

\- Public logout endpoint.

\- Password change endpoint.

\- Frontend session management.

\- Full production HTTPS configuration.

\- Scheduled cleanup activation, pending retention approval.

\- Complete authentication event audit integration.



Public authentication endpoints shall remain disabled

until the required security controls are integrated.



\## 6. Proposed Architecture Decisions



| ID | Decision |

|---|---|

| ADR-006-01 | Use opaque refresh tokens instead of JWT refresh tokens |

| ADR-006-02 | Generate tokens using SecureRandom |

| ADR-006-03 | Store only SHA-256 token hashes |

| ADR-006-04 | Use an absolute session lifetime of eight hours |

| ADR-006-05 | Rotate refresh tokens after each successful refresh |

| ADR-006-06 | Associate rotated tokens with a session family UUID |

| ADR-006-07 | Revoke the affected family when token reuse is detected |

| ADR-006-08 | Serialize session mutations using database locks |

| ADR-006-09 | Configure secure cookies without insecure production fallback |

| ADR-006-10 | Use the existing application Clock |

| ADR-006-11 | Use a new Flyway migration for schema extensions |



These decisions extend the official MVP specification.



The absolute expiration policy and session family

revocation strategy require project approval.



\## 7. Token Characteristics



\### 7.1 Access Token



| Property | Value |

|---|---|

| Format | JWT |

| Algorithm | HS256 |

| Lifetime | 15 minutes |

| Transport | Authorization Bearer header |

| Client storage | Memory |

| Issuer | Existing application configuration |

| Audience | Existing application configuration |



\### 7.2 Refresh Token



| Property | Value |

|---|---|

| Format | Opaque random token |

| Randomness | 256 bits |

| Generator | SecureRandom |

| Encoding | Base64 URL-safe without padding |

| Encoded length | 43 characters |

| Persistence | SHA-256 hash only |

| Hash representation | 64 lowercase hexadecimal characters |

| Lifetime | Eight hours maximum per session |

| Rotation | Every successful refresh |

| Transport | HttpOnly cookie |



Refresh tokens shall not contain user identifiers,

roles, email addresses or other readable user data.



\## 8. Session Lifecycle



\### 8.1 Initial Issuance



A session may be created only after successful

credential authentication.



The issuance process shall:



1\. Receive a trusted authentication result.

2\. Acquire the required user lock.

3\. Verify the current account state.

4\. Verify that authentication remains current.

5\. Generate a session family UUID.

6\. Generate a cryptographically secure refresh token.

7\. Calculate its SHA-256 hash.

8\. Calculate the absolute session expiration.

9\. Persist the refresh token hash.

10\. Complete the transaction.

11\. Return the session result to the orchestration layer.



The raw token shall never be stored in the database.



\### 8.2 Token Rotation



The rotation process shall:



1\. Validate the supplied token format.

2\. Calculate its SHA-256 hash.

3\. Resolve the associated user identifier.

4\. Acquire the user lock.

5\. Reload and lock the refresh token record.

6\. Validate the current user account state.

7\. Validate token expiration and revocation.

8\. Detect reuse when applicable.

9\. Revoke the current refresh token.

10\. Generate a replacement refresh token.

11\. Persist the replacement token hash.

12\. Preserve the original session family.

13\. Preserve the absolute session expiration.

14\. Commit the transaction before returning credentials.



Rotation shall not extend the session beyond the

original eight-hour expiration boundary.



\### 8.3 Session Revocation



Session revocation shall invalidate every refresh

token associated with the selected session family.



User-level revocation shall invalidate refresh tokens

associated with all sessions belonging to that user.



\### 8.4 Token Reuse Detection



A previously rotated refresh token shall not be

accepted again.



Reuse of a rotated token shall invalidate the affected

session family according to the proposed security policy.



The revocation must be committed before returning

an authentication failure to the caller.



Generic error messages shall be returned externally.



\## 9. Business Rules



| ID | Rule |

|---|---|

| RN-006-01 | Only active registered users may obtain sessions |

| RN-006-02 | Raw refresh tokens shall never be persisted |

| RN-006-03 | Refresh tokens shall contain 256 bits of randomness |

| RN-006-04 | A session shall expire after eight hours |

| RN-006-05 | Rotation shall preserve absolute expiration |

| RN-006-06 | A refresh token may be consumed successfully only once |

| RN-006-07 | Revoked tokens shall not generate access tokens |

| RN-006-08 | Expired tokens shall not generate access tokens |

| RN-006-09 | Rotation and replacement shall be atomic |

| RN-006-10 | Each session shall have a family identifier |

| RN-006-11 | Reuse shall revoke the affected session family |

| RN-006-12 | User deactivation shall revoke all refresh tokens |

| RN-006-13 | Password changes shall revoke all refresh tokens |

| RN-006-14 | Logout shall revoke the selected session |

| RN-006-15 | Revocation shall be idempotent |

| RN-006-16 | Roles shall be obtained from the current user state |

| RN-006-17 | Password change restrictions shall not be bypassed |

| RN-006-18 | Sensitive credentials shall not appear in logs |

| RN-006-19 | IP addresses shall not be used as sole authentication factors |

| RN-006-20 | Independent sessions shall remain isolated unless user-wide revocation applies |



\## 10. Database Design



\### 10.1 Existing Table



The existing refresh\_token table contains:



| Column | Purpose |

|---|---|

| id | Token record UUID |

| usuario\_id | Associated user |

| token\_hash | SHA-256 token hash |

| emitido\_en | Issuance timestamp |

| expira\_en | Expiration timestamp |

| revocado\_en | Revocation timestamp |

| ip | Optional source IP address |



\### 10.2 Proposed Schema Extension



| Column | Type | Purpose |

|---|---|---|

| familia\_id | UUID | Session family identifier |

| rotado\_desde\_id | UUID | Reference to the previous token |

| motivo\_revocacion | VARCHAR | Distinguish rotation from other revocations |



The final column definitions and constraints shall be

confirmed after inspecting the existing V3 migration.



\### 10.3 Database Invariants



\- Token hashes shall remain unique.

\- Session family identifiers shall be mandatory.

\- A replacement token shall have at most one predecessor.

\- A predecessor shall have at most one replacement.

\- A token shall not reference itself as its predecessor.

\- Related tokens shall belong to the same user and family.

\- Rotation shall preserve absolute expiration.

\- At most one non-revoked token shall exist per family.

\- Revocation timestamps shall remain valid.

\- Revocation history shall be preserved until authorized cleanup.



\### 10.4 Migration Strategy



A new migration is proposed:



V5\_\_gestion\_sesiones\_refresh\_token.sql



The migration shall:



\- Preserve existing records.

\- Assign family identifiers to legacy records.

\- Define a safe legacy revocation classification.

\- Add the required constraints and indexes.

\- Preserve existing password-change and account

&#x20; deactivation revocation behavior.

\- Avoid invalidating database migration history.



Existing triggers shall be reviewed and adapted

when necessary.



No historical migration shall be rewritten.



\## 11. Transaction and Concurrency Management



Session mutation operations shall execute inside

explicit database transactions.



The locking order shall be:



1\. User record.

2\. Refresh token record.

3\. Related session family records when necessary.



The existing UsuarioRepository.findByIdForUpdate

operation shall be reused.



Refresh token state shall be reloaded after acquiring

the user lock to avoid stale authorization decisions.



Concurrent requests using the same refresh token

shall not create multiple valid successor tokens.



Transaction failures shall not leave partially

completed rotations.



Reuse-detection revocation shall be committed even

when the external operation returns an authentication

failure.



Lock timeouts and transaction timeouts shall be

consistent with the existing authentication design.



\## 12. Account State Validation



Before session issuance or rotation, verify:



\- User existence.

\- Active account status.

\- Authentication origin.

\- Current password change requirement.

\- Current roles.

\- Relevant authentication state changes.

\- Applicable account lock policy.



A previously verified AuthResult shall not be treated

as permanently valid authorization to create sessions.



The authentication-to-session boundary must prevent

session creation after an intervening account

deactivation or password change.



\## 13. Refresh Token Configuration



The proposed application configuration is:



&#x20;   app:

&#x20;     refresh-token:

&#x20;       expiration-hours: ${REFRESH\_TOKEN\_EXPIRATION\_HOURS:8}



The configured expiration shall be validated at startup.



The current specification requires an eight-hour

maximum session lifetime.



Existing JWT configuration shall remain independent.



Random token generation and hashing shall not depend

on the JWT signing secret.



\## 14. Secure Cookie Configuration



| Attribute | Proposed value |

|---|---|

| Name | refresh\_token |

| HttpOnly | true |

| Secure | true |

| SameSite | Strict |

| Path | /api/auth |

| Domain | Not explicitly configured |

| Max-Age | Remaining session lifetime |



Cookie deletion shall use the same name, path and

security attributes with Max-Age equal to zero.



Refresh tokens shall not be returned in public

JSON response bodies.



The access token shall not be persisted in browser

localStorage or sessionStorage.



\## 15. CSRF Protection



Cookie-based authentication operations require

explicit CSRF protection.



Before enabling public refresh or logout endpoints,

the application shall implement and validate an

appropriate CSRF protection strategy.



The strategy shall include:



\- State-changing operations using POST.

\- Trusted origin validation.

\- Explicit CSRF token protection.

\- Restrictive CORS configuration.

\- SameSite=Strict as defense in depth.

\- Secure HTTPS transport.



The existing global CSRF-disabled configuration

must not be considered sufficient for cookie-based

authentication.



\## 16. Proposed Service Responsibilities



\### 16.1 RefreshTokenGenerator



Generate cryptographically secure opaque tokens.



\### 16.2 RefreshTokenHasher



Calculate SHA-256 hashes and validate token format.



\### 16.3 RefreshTokenPropertiesValidator



Validate session configuration at startup.



\### 16.4 RefreshTokenTransactionService



Coordinate transactional issuance, rotation and

revocation with database locking.



\### 16.5 RefreshTokenService



Coordinate public service-level operations and

translate internal transaction outcomes into safe

application results.



\### 16.6 RefreshTokenCookieFactory



Create and expire secure refresh token cookies.



\### 16.7 SessionService



Coordinate refresh token operations with existing

access token generation.



The final service decomposition shall be validated

against existing package boundaries and ArchUnit rules.



\## 17. Proposed Package Structure



&#x20;   auth/

&#x20;     exception/

&#x20;     jwt/

&#x20;     model/

&#x20;     persistence/

&#x20;     provider/

&#x20;     refresh/

&#x20;     service/



&#x20;   config/



The refresh package shall contain cryptographic and

refresh-specific components.



Existing entities and repositories shall remain in

their current persistence package.



No parallel authentication architecture shall be created.



\## 18. Exception Handling



External authentication errors shall remain generic.



The following internal outcomes shall be distinguishable:



\- Successful issuance.

\- Successful rotation.

\- Invalid token format.

\- Unknown token.

\- Expired token.

\- Revoked token.

\- Rotated token reuse.

\- Inactive user.

\- Invalid account state.

\- Transaction failure.



Raw tokens, token hashes, signing keys and passwords

shall not be included in exception messages.



Infrastructure failures shall remain distinguishable

from invalid credentials for internal operations.



\## 19. Access Token Revocation Limitation



Revocation of a refresh token does not automatically

invalidate an already issued stateless access JWT.



The existing access token lifetime is fifteen minutes.



The official immediate session revocation requirement

must be assessed before exposing public authentication

endpoints.



Possible approaches include:



\- Session identifier validation.

\- Server-side session status verification.

\- Token denylist.

\- Account security version validation.



The final approach requires a separate architecture

decision.



SPEC-006 shall not claim immediate access JWT

invalidation until that behavior is implemented

and verified.



\## 20. Cleanup and Retention



The official MVP defines daily cleanup of expired

or old revoked refresh tokens at 03:00.



Cleanup shall preserve the records required for

reuse detection until the corresponding session

can no longer remain valid.



Retention duration and audit requirements must be

approved before destructive cleanup is activated.



Cleanup operations shall not remove active sessions

or necessary security history.



The operational timezone shall be explicitly defined.



\## 21. Non-Functional Requirements



| ID | Requirement |

|---|---|

| RNF-006-01 | SecureRandom shall generate refresh tokens |

| RNF-006-02 | Plaintext tokens shall never be persisted |

| RNF-006-03 | Session mutations shall be transactional |

| RNF-006-04 | Concurrent requests shall preserve database invariants |

| RNF-006-05 | Sensitive values shall be redacted |

| RNF-006-06 | Invalid credentials shall produce generic errors |

| RNF-006-07 | Cookie configuration shall enforce security attributes |

| RNF-006-08 | Existing authentication behavior shall remain compatible |

| RNF-006-09 | Time-dependent behavior shall use an injectable Clock |

| RNF-006-10 | Historical migrations shall remain unchanged |



\## 22. Acceptance Criteria



| ID | Acceptance criterion |

|---|---|

| CA-006-01 | Generate a valid opaque refresh token |

| CA-006-02 | Generate independent random tokens |

| CA-006-03 | Produce a valid SHA-256 hexadecimal hash |

| CA-006-04 | Reject malformed tokens |

| CA-006-05 | Persist only the token hash |

| CA-006-06 | Issue tokens for eligible authenticated users |

| CA-006-07 | Reject inactive users |

| CA-006-08 | Reject unknown users |

| CA-006-09 | Enforce eight-hour session expiration |

| CA-006-10 | Reject tokens at the exact expiration boundary |

| CA-006-11 | Rotate a valid refresh token successfully |

| CA-006-12 | Revoke the predecessor after rotation |

| CA-006-13 | Preserve the session family during rotation |

| CA-006-14 | Preserve absolute session expiration |

| CA-006-15 | Reject reuse of a rotated token |

| CA-006-16 | Revoke the affected family after reuse |

| CA-006-17 | Preserve unrelated session families |

| CA-006-18 | Prevent multiple successor tokens |

| CA-006-19 | Roll back incomplete rotations |

| CA-006-20 | Commit reuse-detection revocation |

| CA-006-21 | Revoke sessions when a user is deactivated |

| CA-006-22 | Revoke sessions when a password changes |

| CA-006-23 | Support idempotent session revocation |

| CA-006-24 | Support user-wide revocation |

| CA-006-25 | Obtain current user roles |

| CA-006-26 | Preserve password change restrictions |

| CA-006-27 | Create an HttpOnly refresh cookie |

| CA-006-28 | Create a Secure refresh cookie |

| CA-006-29 | Enforce SameSite=Strict |

| CA-006-30 | Expire the refresh cookie correctly |

| CA-006-31 | Prevent sensitive value exposure |

| CA-006-32 | Reject invalid refresh configuration |

| CA-006-33 | Preserve existing database migration history |

| CA-006-34 | Pass architecture validation |

| CA-006-35 | Pass the complete backend regression |

| CA-006-36 | Complete local Docker validation |

| CA-006-37 | Reject session issuance after intervening credential changes |



\## 23. Automated Testing Strategy



\### 23.1 Unit Tests



\- Refresh token generation.

\- Token format validation.

\- SHA-256 hashing.

\- Configuration validation.

\- Session result models.

\- Expiration calculations.

\- Cookie creation and deletion.

\- Sensitive information redaction.



\### 23.2 Integration Tests



Use PostgreSQL Testcontainers for:



\- Refresh token persistence.

\- Database migration validation.

\- Session issuance.

\- Rotation.

\- Family revocation.

\- User-wide revocation.

\- Token reuse detection.

\- Transaction rollback.

\- Concurrent rotation.

\- Password-change revocation.

\- User deactivation revocation.

\- Authentication state changes.



\### 23.3 Architecture Tests



Verify:



\- Cryptographic components do not access persistence.

\- Token models do not depend on repositories.

\- Transactional operations remain isolated.

\- JWT generation remains independent of repositories.

\- Authentication providers remain independent

&#x20; of refresh token generation.

\- Cookie creation remains independent of persistence.

\- Session orchestration does not duplicate

&#x20; credential verification.



\### 23.4 Regression Baseline



| Metric | SPEC-005 result |

|---|---:|

| Test suites | 40 |

| Total tests | 1216 |

| Failures | 0 |

| Errors | 0 |

| Skipped | 0 |



SPEC-006 shall preserve this regression baseline.



\## 24. Technical Risks



| Risk | Mitigation |

|---|---|

| Refresh token theft | Secure cookies and token rotation |

| Token exposure in database | SHA-256 hash storage |

| Concurrent rotation | Database locking and uniqueness constraints |

| Token reuse | Session family revocation |

| Partial transaction failure | Atomic transaction boundaries |

| Revocation rollback | Separate transaction outcome handling |

| Session fixation | Fresh token generation |

| Unlimited session extension | Absolute session expiration |

| Stale roles | Reload current user roles |

| Stale authentication result | Revalidate account security state |

| CSRF | Explicit protection before HTTP exposure |

| Historical migration corruption | New Flyway migration |

| Deadlocks | Consistent lock ordering |

| Premature cleanup | Retention and session lifetime safeguards |

| Access JWT remaining valid | Explicit revocation architecture decision |



\## 25. Implementation Sequence



1\. Approve technical specification.

2\. Inspect existing authentication schema.

3\. Design and validate migration V5.

4\. Update RefreshToken entity.

5\. Extend RefreshTokenRepository.

6\. Implement refresh token configuration.

7\. Implement secure token generation.

8\. Implement SHA-256 hashing.

9\. Implement session result models.

10\. Implement transactional issuance.

11\. Implement transactional rotation.

12\. Implement reuse detection.

13\. Implement session family revocation.

14\. Implement user-wide revocation.

15\. Implement session orchestration contracts.

16\. Implement secure cookie factory.

17\. Define CSRF integration requirements.

18\. Implement automated tests.

19\. Execute architecture validation.

20\. Execute full regression.

21\. Validate Docker runtime.

22\. Prepare validation documentation.

23\. Create Conventional Commits.

24\. Create pull request.

25\. Merge into dev after approval.



\## 26. Definition of Done



\- \[ ] Technical specification approved.

\- \[ ] Existing schema reviewed.

\- \[ ] Proposed architecture decisions approved.

\- \[ ] Database migration validated.

\- \[ ] Entity and repository changes completed.

\- \[ ] Refresh token configuration implemented.

\- \[ ] Secure token generation implemented.

\- \[ ] SHA-256 hashing implemented.

\- \[ ] Session issuance implemented.

\- \[ ] Token rotation implemented.

\- \[ ] Reuse detection implemented.

\- \[ ] Session revocation implemented.

\- \[ ] Concurrency controls validated.

\- \[ ] Secure cookie factory implemented.

\- \[ ] CSRF integration requirements documented.

\- \[ ] Access JWT revocation limitation documented.

\- \[ ] Unit tests passed.

\- \[ ] Integration tests passed.

\- \[ ] Architecture tests passed.

\- \[ ] Full regression passed.

\- \[ ] Docker validation completed.

\- \[ ] Validation report completed.

\- \[ ] Pull request reviewed.

\- \[ ] Changes merged into dev.



\## 27. References



\- Official MVP Technical Specification v1.2.

\- SPEC-003 persistence infrastructure.

\- SPEC-004 authentication implementation.

\- SPEC-005 JWT security infrastructure.

\- SPEC-005 validation report.

\- RFC 6750 — Bearer Token Usage.

\- RFC 7519 — JSON Web Token.

\- RFC 9700 — OAuth 2.0 Security Best Current Practice.

\- OWASP Session Management Cheat Sheet.

\- OWASP CSRF Prevention Cheat Sheet.



External security references provide design guidance.

The application uses local authentication and does not

claim full OAuth 2.0 authorization server compliance.



