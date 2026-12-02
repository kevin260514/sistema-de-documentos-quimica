# SPEC-008 Administrator account lookup and editing

This part of SPEC-008 lets an administrator list accounts, open an account detail and edit personal data. The frontend exposes it on `/admin`.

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

## Verification

- HTTP integration tests use Spring Security, signed JWT sessions and a disposable PostgreSQL database. They cover 401, 403 for students and admins with temporary passwords, pagination bounds, missing IDs, and response field restrictions. The editing tests cover valid updates, forbidden requests, invalid email, duplicate email and rollback of the other fields.
- The local scenario in Edge used 22 fictional accounts, displayed 20 on the first page and two on the second, and confirmed the detail, student redirect, 403 and anonymous 401.
- The local editing scenario in Edge confirmed a rejected duplicate (409), a valid save (204) and persistence after reloading the page.
