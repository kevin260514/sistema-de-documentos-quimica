# SPEC-008 Administrator account lookup

This read-only part of SPEC-008 lets an administrator list accounts and open an account detail. The frontend exposes it on `/admin`.

## Access

The API requires an authenticated JWT with the `ADMIN` authority and the authentication API enabled. An account that must change its password receives no role authorities. An unauthenticated request returns 401 and an authenticated request without the required authority returns 403. Unlisted admin routes and methods are denied.

## Contract

| Request | Success response |
| --- | --- |
| `GET /api/admin/usuarios?page=0&size=20` | `usuarios` with account summaries, zero-based `pagina`, and `haySiguiente`. Default size 20; accepted size 1–100 and page 0–1,000,000. Results are ordered by surname, given name and UUID. |
| `GET /api/admin/usuarios/{id}` | `usuario` with the summary, `roles` and `debeCambiarPassword`. A missing account returns 404. |

A summary contains `id`, `nombres`, `apellidos`, `correo` and `activo`. Responses omit identity documents, password hashes, tokens and lockout counters. Successful responses use `Cache-Control: no-store`.

## Verification

- HTTP integration tests use Spring Security, signed JWT sessions and a disposable PostgreSQL database. They cover 401, 403 for students and admins with temporary passwords, pagination bounds, missing IDs, rejected writes, and response field restrictions.
- The local scenario in Edge used 22 fictional accounts, displayed 20 on the first page and two on the second, and confirmed the detail, student redirect, 403 and anonymous 401.
