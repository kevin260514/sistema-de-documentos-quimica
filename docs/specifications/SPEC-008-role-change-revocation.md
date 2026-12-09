# SPEC-008 Role changes and session revocation

A committed insert, update, or delete of an assignment in `usuario_rol` revokes the account's existing refresh sessions with reason `CAMBIO_ROLES`. The access JWT becomes invalid because session validation requires a live family in PostgreSQL. Restoring the original role leaves the previous families revoked. The account can sign in again with its current permissions.

## Transaction behavior

V7 locks the affected user rows before updating refresh sessions. This follows the user-before-session lock order already used by login and refresh. When a role assignment moves between users, both accounts are affected. A role update that leaves the assignment unchanged, a duplicate insert ignored by PostgreSQL, and a rolled-back transaction preserve the original session.

Future administrative operations should lock the target account before writing roles and update only assignments that actually changed. This migration covers row changes through authorized SQL and the application. User administration, authorization for those operations, and their audit events belong to separate work in SPEC-008.

## Verification

- `mvn -f backend/pom.xml "-Dtest=SessionAtomicityIntegrationTest" test` passed with nine tests, including removal and restoration of a role, rollback and no-op writes, and refresh waiting for a concurrent role update.
- A disposable PostgreSQL 16 database with V1–V6 and an active session was upgraded to V7. The upgrade preserved the session. Assigning an additional role then revoked it with `CAMBIO_ROLES`.
