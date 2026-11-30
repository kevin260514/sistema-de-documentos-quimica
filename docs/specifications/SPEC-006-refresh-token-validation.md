

\# SPEC-006 — Refresh Token Security Validation



\## 1. Implementation Summary



The refresh token infrastructure includes:



\- Cryptographically secure opaque tokens.

\- SHA-256 token hashing.

\- Absolute session lifetime of eight hours.

\- Refresh token rotation and reuse detection.

\- Individual and global session revocation.

\- Automatic revocation after password changes or account deactivation.

\- PostgreSQL transactional locking.

\- Secure HttpOnly cookies with SameSite Strict.

\- Integration with JWT access tokens.



\## 2. Database Migration



Migration:



V5\_\_gestion\_sesiones\_refresh\_token.sql



The migration introduces token families, predecessor

relationships, revocation reasons and integrity constraints.



\## 3. Architecture



The implementation preserves separation of responsibilities

between authentication, persistence, cryptographic operations,

session coordination and HTTP cookie management.



Existing authentication and JWT architecture rules are retained.



\## 4. Validation



Validation activities:



\- Unit testing.

\- PostgreSQL integration testing.

\- Concurrent token rotation testing.

\- Transaction rollback testing.

\- ArchUnit architecture validation.

\- Maven regression testing.

\- Docker deployment validation.

\- Flyway migration validation.



Exact automated test results must be recorded from the

Maven Surefire reports.



\## 5. Known Limitations



\- Public authentication endpoints remain disabled.

\- CSRF and allowed-origin policies must be implemented

&#x20; before exposing cookie-based authentication.

\- Existing JWT access tokens are not immediately invalidated

&#x20; by refresh token revocation.

\- JWT generation occurs after the refresh token transaction.

\- Compensating revocation does not guarantee full atomicity.

\- JWT issuance and account-state concurrency require

&#x20; additional security review before public exposure.

\- Expired token cleanup remains pending.



\## 6. Acceptance Status



Internal refresh token infrastructure implemented.



Public authentication exposure is not approved until

the outstanding security requirements are resolved.



\## 7. Next Steps



\- Resolve outstanding authentication security requirements.

\- Implement authentication endpoints.

\- Integrate authentication with the frontend.

\- Complete end-to-end authentication validation.



