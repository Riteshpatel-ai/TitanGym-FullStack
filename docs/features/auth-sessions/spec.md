# Login sessions (JWT + refresh + device list)

Status: converged (15-Dec-2026; merge-gate fixes built and tested; not-run: real Postgres). Owner ask: "jwt laga de and session management bhi" (15-Dec-2026).
Size L (auth + new tables). Design written by the lead from OWASP guidance; no separate architect pass (recorded deviation).

## What exists today (read 15-Dec-2026)
- One HS256 JWT from `POST /api/v1/auth/login`, lifetime `jwt.expiration` (env `JWT_EXPIRATION`), kept in browser localStorage.
- No refresh, no logout on the server, no way to end a stolen token before it expires.
- `JwtFilter`: an expired or malformed token throws inside the filter (500/403 instead of 401).
- `JWTService` uses the deprecated `signWith(SignatureAlgorithm, Key)`.
- CORS allows only the S3 site, so the frontend on localhost cannot reach the real backend.

## Requirements
- FR-001 Short access token: JWT HS256, 15 min (`app.auth.access-ttl`, default PT15M), claims `sub` (username), `sid` (session id), `jti`, `iat`, `exp`, `iss=titangym`. The secret stays `jwt.secret`; refuse to start if it is shorter than 32 bytes.
- FR-002 Server-side session per login (table `user_session`): id UUID, user_id, refresh_token_hash (SHA-256, never the raw token), device label (from User-Agent, max 120 chars), created_at, last_used_at, expires_at (30 days, `app.auth.refresh-ttl`), revoked_at. No IP address stored (personal data, not needed).
- FR-003 Refresh token: 256-bit random, sent only as an HttpOnly cookie `tg_refresh`, Path `/api/v1/auth`, Secure and SameSite set by config (`app.auth.cookie-secure` default true, `app.auth.cookie-same-site` default Lax; production cross-site S3 + API needs None + Secure).
- FR-004 `POST /auth/refresh`: rotates the refresh token on every use and returns a new access token. Reusing an already-rotated token revokes that session (theft signal).
- FR-005 `POST /auth/logout`: revokes the current session, clears the cookie. Always 204.
- FR-006 `GET /auth/sessions`: the caller's active sessions (id, device, createdAt, lastUsedAt, current flag). `DELETE /auth/sessions/{id}`: end one (only the caller's own; else 404). `POST /auth/logout-others`: end all but the current one.
- FR-007 Every request: the filter accepts the access token only if its session is still active (not revoked, not expired). Ending a session takes effect at once, not after 15 minutes.
- FR-008 Bad, expired or revoked token: 401 JSON `{"error": "..."}`, never 500. Login failure stays 401-style generic message.
- FR-009 Cookie endpoints (`/refresh`, `/logout`) require header `X-Requested-With: titangym` (forces a CORS preflight, blocks cross-site form posts: OWASP CSRF custom-header defence).
- FR-010 CORS origins from `app.frontend-url` (plus comma-separated `app.cors.extra-origins`), credentials allowed.
- FR-011 Frontend keeps the access token in memory only (not localStorage); on load it calls `/refresh` to restore the login; on a 401 it refreshes once and retries; sign-out calls `/logout`; sign-out in one tab signs out other tabs.
- FR-012 Frontend page "Signed-in devices" (`/account/sessions`): list sessions, sign out one, sign out all others.
- FR-013 (from checkout review) Record each confirmed Stripe session id (table `processed_checkout`, unique) so a repeated `/confirm` never reduces the cart twice.

## Success criteria
- SC-001 A revoked session's access token gets 401 on the next request.
- SC-002 A refresh token works once; the second use gets 401 and ends the session.
- SC-003 Page reload keeps the user signed in (through `/refresh`) without any token in localStorage.

## Assumptions (decided by standard)
- Schema created by `spring.jpa.hibernate.ddl-auto=update` as the project already does (no Flyway in this repo).
- Expired sessions are cleaned by a daily scheduled job.
- No "remember me" choice: 30-day refresh for everyone.
- Login rate limiting is out of scope (listed as an open item).

## Surfaces
| Surface | In scope |
|---|---|
| Backend auth API, filter, security config | yes |
| Frontend auth context, axios, navbar sign-out, sessions page | yes |
| Checkout confirm idempotency | yes (FR-013) |

## Converge log
| Date | Pass | Result |
|---|---|---|
| 15-Dec-2026 | 1 | FR-001..010, 013 built (backend, 120 unit/controller/H2 repository tests green). FR-011/012 built (frontend, checked in browser against the mock API: reload keeps login, nothing in localStorage, cookie hidden from scripts, sign out one device, sign-out ends server session). Merge gate: security + Java reviewers, no CRITICAL/HIGH; fixes in progress (login timing, refresh grace window, logout race, duplicate filter registration, error shapes, debug logging). not-run: real Postgres start (needs owner DB password), SC-002 against real server. |

| 15-Dec-2026 | 2 | Merge-gate fixes verified by tests (login timing, 20 s refresh grace, logout with previous token, single JwtFilter registration, 400 error shapes, debug/show-sql off by default). Backend 225 tests green on Spring Boot 3.5.16; browser checks of login/refresh/devices from pass 1 still hold. not-run: real Postgres. |
