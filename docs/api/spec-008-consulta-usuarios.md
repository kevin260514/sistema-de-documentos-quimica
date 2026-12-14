# SPEC-008 Administrator account management

This part of SPEC-008 lets an administrator list accounts, open an account detail, edit personal data, create local accounts, manage their operational status and roles, reset temporary passwords and review the account history. The frontend exposes it on `/admin`.

## Access

The API requires an authenticated JWT with the `ADMIN` authority and the authentication API enabled. An account that must change its password receives no role authorities. An unauthenticated request returns 401 and an authenticated request without the required authority returns 403. Unlisted admin routes and methods are denied.

## Contract

| Request | Success response |
| --- | --- |
| `GET /api/admin/usuarios?page=0&size=20` | `usuarios` with account summaries, zero-based `pagina`, and `haySiguiente`. Default size 20; accepted size 1–100 and page 0–1,000,000. Results are ordered by surname, given name and UUID. |
| `GET /api/admin/usuarios/{id}` | `usuario` with the summary, `roles` and `debeCambiarPassword`. A missing account returns 404. |

A summary contains `id`, `nombres`, `apellidos`, `correo` and `activo`. Responses omit identity documents, password hashes, tokens and lockout counters. Successful responses use `Cache-Control: no-store`.

## Personal data update

`PUT /api/admin/usuarios/{id}/datos-personales` replaces the account's given names, surnames and email. It uses the same administrator and password-change checks as the read operations. The JSON body requires `nombres` and `apellidos` (up to 100 characters each) and `correo` (valid email, up to 150 characters). The domain trims names and normalizes the email to lowercase. The current rules validate the address format. An institutional domain restriction remains to be confirmed.

The API returns 204 after saving, 400 for invalid fields, 401 without a valid JWT, 403 without the required authority, 404 for a missing account and 409 if another account already uses the email. PostgreSQL enforces email uniqueness case-insensitively. The update locks the account and runs in one transaction, so a duplicate leaves all the previous values intact. The operation only writes the three requested fields.

In `/admin`, open an account's detail, select **Editar datos personales**, and save or cancel. After a successful save, the list and detail are refreshed.

## Account creation

`POST /api/admin/usuarios` creates a local active account with one initial role and mandatory password change. It requires the same administrator permissions as editing. The JSON body supplies `cedula` (exactly ten digits), `nombres`, `apellidos`, `correo`, `rol` and `passwordTemporal`. The initial role is `ESTUDIANTE`, `SECRETARIO` or `SUBDECANO`. This endpoint rejects `ADMIN`.

The backend validates the temporary password with the existing password policy and stores its BCrypt hash. It returns 201 with the account `id` and a `Location` header pointing to the account detail. It returns 400 for invalid input or an unsupported role, 401 without a valid JWT, 403 without the required authority and 409 for duplicate identity number or email. The database enforces uniqueness and the account and its role are saved in the same transaction. The identity number validation covers structure. The institutional email domain and any additional identity validation await confirmation.

In `/admin`, select **Crear cuenta**, fill in the account data and an initial password, then save. The created account's detail shows the assigned role and pending password change.

## Account status and roles

| Request | Body |
| --- | --- |
| `PUT /api/admin/usuarios/{id}/estado` | `{"activo":false}` disables the account. Send `true` to reactivate it. |
| `PUT /api/admin/usuarios/{id}/roles` | `{"roles":["ESTUDIANTE"]}` replaces the account's roles with a nonempty set of operational roles. |

Both operations require administrator authority and return 204 after saving. Unknown accounts return 404. Targets with `ADMIN` return 403 and requests to assign `ADMIN` return 400. Changes lock the target account before writing. Existing database triggers revoke sessions on deactivation and effective role changes. Reactivation or restoring roles does not revive revoked sessions. Repeating the same state or roles preserves current sessions.

Open a non-admin account in **Usuarios** and choose **Cambiar roles**, **Desactivar cuenta** or **Reactivar cuenta**. The UI asks for confirmation. An existing session must sign in again after a role change. An inactive account cannot sign in until an administrator reactivates it.

## Temporary password reset

`PUT /api/admin/usuarios/{id}/contrasena-temporal` accepts `{"passwordTemporal":"..."}`. It requires an administrator with an updated password, accepts only an operational account, and validates the new temporary password with the current policy. The password must differ from the current one.

A successful reset returns 204, replaces the BCrypt hash, clears temporary lockout and requires a password change at the next sign-in. PostgreSQL revokes existing sessions as part of the same transaction. The reset preserves whether the account is active. The API returns 400 for an invalid password, 403 for a protected administrator account or insufficient authority, and 404 for an unknown account.

## Account history

`GET /api/admin/usuarios/{id}/auditoria?page=0&size=20` returns `eventos`, `pagina` and `haySiguiente`. Each event contains its ID, actor UUID, effective role, action and timestamp. History is newest first. The approved writes record an event in the same database transaction. Role, state and personal data updates without effective changes preserve the current history. The API exposes no mutation of audit events.

The history covers configured administrative operations after this change. The records omit request bodies, personal field values, passwords, hashes and tokens. IP provenance and separation of database owner and runtime privileges remain pending.

## Rejected administrative operations

`GET /api/admin/auditoria/usuarios/rechazos?page=0&size=20` lists rejected requests by authenticated administrators, newest first, including requests without a target account. It requires administrator authority and uses the same pagination bounds as account history. The per-account history also shows rejections associated with that account.

The audited writes are account creation, personal data editing, status and role updates, and temporary password reset. The rejection reasons are controlled codes for invalid data, protected accounts, missing accounts and duplicate data. Each event includes the actor, effective role, operation, time and target UUID if available. The audit write runs in a separate transaction after the response status is determined. This preserves the rejection when the business transaction rolled back. Security rejections before the administrative handler and server errors are excluded.

In **Usuarios**, open **Ver rechazos** to inspect the global list or **Ver historial** on an account to see its own events. The read-only views can refresh the current page.

## Verification

- HTTP integration tests use Spring Security, signed JWT sessions and a disposable PostgreSQL database. They cover 401, 403 for students and admins with temporary passwords, pagination bounds, missing IDs, and response field restrictions. The editing tests cover valid updates, forbidden requests, invalid email, duplicate email and rollback of the other fields.
- The local scenario in Edge used 22 fictional accounts, displayed 20 on the first page and two on the second, and confirmed the detail, student redirect, 403 and anonymous 401.
- The local editing scenario in Edge confirmed a rejected duplicate (409), a valid save (204) and persistence after reloading the page.
- The local account creation scenario in Edge confirmed a successful creation (201), a rejected duplicate (409), mandatory password change (204) and access to the Secretary dashboard with the new password.
- The account management tests verify authorization, protection of administrators, no-op updates, and permanent invalidation of access and refresh tokens after role changes or deactivation.
- The Edge scenario verified the protected administrator controls, a role change, a blocked login after deactivation, and a new successful login after reactivation while the old JWT stayed invalid.
- API integration tests cover history pagination, actor attribution, the existing UPDATE/DELETE guard, no-op writes and reset revocation. The Edge reset scenario verified history updates, rejection of the old password and JWT, mandatory password change, and successful sign-in with the replacement.
- Rejection tests cover administrator access, global events without a target, protected and missing accounts, duplicate data after rollback, and omission of the submitted values. The Edge scenario confirmed a rejected creation in the global view and a rejected edit in the account history.
