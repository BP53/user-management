# Requirement Analysis — User Management (project-wide)

**Flow:** 1 · Requirement Analysis (`qc-analyze`)
**Subject:** the whole `user-management` Spring Boot service — every HTTP surface
**Sources:** `src/main/java/com/example/management/**`, `src/main/resources/{application.properties,schema.sql}`,
static JS (`static/js/*.js`), and the existing test suites
**Date:** 2026-08-26
**Author:** QC (executed from `.claude/agents/qc-agent.md`, Flow 1 only)

> This is analysis, not verification. Every row marked **observed** was read from the code; it has
> **not** been confirmed by a run. Flow 6 (`qc-run`) confirms; Flow 7 (`qc-report`) files defects.
> Nothing in `src/main` was modified.

## How this analysis is split

| File | Area code | Covers |
|---|---|---|
| [authentication.md](authentication.md) | `AUTH`, `VAL` | `POST /login`, `POST /api/v1/auth/authenticate`, `POST /api/v1/auth/register`, `GET /api/v1/auth/logout`, all field-validation rules |
| [user-directory.md](user-directory.md) | `USER` | `GET /dashboard/users`, `DELETE /delete/{email}`, `POST /make-admin/{email}` |
| [pages-and-security.md](pages-and-security.md) | `PAGE`, `SEC` | page routes (`/`, `/login`, `/home`, `/signup`, `/403`, `/dashboard`), JWT, security filter chain, error handling, data model, config |

`VAL` and `NEG` cases from the plan live inside their parent area rather than in separate files.

## Endpoint inventory

| Method | Path | Handler | Auth (as configured) | Response type |
|---|---|---|---|---|
| POST | `/login` | `JsonUsernamePasswordAuthFilter` (`SecurityConfig.java:64`) | public | JSON on success / `text/plain` 401 on failure |
| POST | `/api/v1/auth/authenticate` | `AuthController.java:18` | public | JSON |
| POST | `/api/v1/auth/register` | `AuthController.java:24` | public | JSON |
| GET | `/api/v1/auth/logout` | `AuthController.java:29` | `authenticated()` — **matcher is `"api/v1/auth/logout"`, no leading `/` (`SecurityConfig.java:46`)** | `text/plain` |
| GET | `/dashboard/users` | `AppController.java:48` | `hasRole("ADMIN")` | JSON array |
| DELETE | `/delete/{user}` | `AppController.java:54` | `hasRole("ADMIN")` (`/delete/**`) | `text/plain` |
| POST | `/make-admin/{email}` | `AppController.java:61` | **none — not in any matcher, falls to `anyRequest().permitAll()` (`SecurityConfig.java:50-51`)** | `text/plain` |
| GET | `/` | `AppController.java:18` | public | HTML |
| GET | `/login` | `AppController.java:23` | public | HTML |
| GET | `/home` | `AppController.java:28` | `authenticated()` | HTML |
| GET | `/signup` | `AppController.java:33` | public | HTML |
| GET | `/403` | `AppController.java:38` | public | HTML |
| GET | `/dashboard` | `AppController.java:43` | `hasRole("ADMIN")` | HTML |
| * | unknown path | `ExceptionHandlerController.java:39` | — | forward to `404.html` |

## Risk heatmap (drives depth in Flow 2/3)

| Risk | Requirements | Why |
|---|---|---|
| 🔴 **Critical** | REQ-USER-040, REQ-SEC-002 | `POST /make-admin/{email}` has no authorization at all — any anonymous caller can grant `ROLE_ADMIN` to any account. Full admin takeover, trivial to exploit. |
| 🔴 **Critical** | REQ-SEC-001 | The role matrix is the whole authorization model; two of its rules are broken (make-admin omitted, logout matcher malformed). |
| 🟠 **High** | REQ-AUTH-001/020/040, REQ-USER-001/020/041, REQ-PAGE-004/007/008 | Core auth + directory flows; everything else depends on them. |
| 🟠 **High** | REQ-SEC-007/008, REQ-USER-005 | Tampered / expired JWT on a protected route returns **500** (JJWT `RuntimeException` not caught in `JwtAuthFilter`), not 401. Contract break + every bad token is a 500. |
| 🟠 **High** | REQ-VAL-001/003/004/006/007 | Input gate for account creation. |
| 🟡 **Medium** | REQ-AUTH-006/024, REQ-VAL-012, REQ-SEC-010 | Missing JSON field key → **500** (NPE in record compact constructor) instead of 400; malformed JSON body → 500. |
| 🟡 **Medium** | REQ-AUTH-025, REQ-USER-025/043, REQ-SEC-014 | Username case-handling is inconsistent across endpoints and there is no DB unique constraint; seed user `John.Doe@mail.co` cannot authenticate. |
| 🟢 **Low** | REQ-PAGE-001/002/005/006, REQ-SEC-016/017/019 | Static pages, logging noise, unbounded token table. |

## Consolidated open questions

Resolve with the product owner before Flow 3 finalises expected results. Assumed answers are what
the analysis proceeds on.

1. **`/make-admin/{email}` authorization** — intended to be `ROLE_ADMIN`-only? *(Assumed: yes — the
   dashboard only calls it with an admin token. Current behaviour is a defect.)* → REQ-USER-040
2. **Bad JWT → 500** — is a 500 on a forged/expired token acceptable, or must it be 401? Existing
   tests already tolerate `403 || 500`, which hides this. *(Assumed: must be 401.)* → REQ-SEC-007/008
3. **`/api/v1/auth/logout` matcher** — the pattern `"api/v1/auth/logout"` is missing its leading `/`.
   Is logout actually protected? What should logout-without-token return — 401, or the login page?
   *(Assumed: should require authentication and return 401.)* → REQ-AUTH-062/066
4. **Missing field key vs empty string** — `{"password":"x"}` (no `username` key) → 500; `{"username":"","password":"x"}` → 400.
   Is the 500 acceptable? *(Assumed: both should be 400.)* → REQ-AUTH-006/024, REQ-VAL-012
5. **Username case handling** — `/login` (JSON), `/authenticate`, `/register`, `/make-admin` lower-case
   the username; `/login` (form) and `/delete/{email}` do **not**. Which is the intended contract?
   *(Assumed: all identifiers case-insensitive.)* → REQ-AUTH-002/025, REQ-USER-025/043
6. **Seed user `John.Doe@mail.co`** — stored with capitals, so login (which lower-cases) can never
   match it. Is the seed wrong, or should the lookup be case-insensitive? → REQ-AUTH-025
7. **Malformed JSON / wrong method / wrong media type** → currently 500. Should be 400/405/415.
   *(Assumed: standard codes.)* → REQ-SEC-010/011
8. **Error body contract** — errors are bare `text/plain` message strings, and the catch-all echoes
   `e.getMessage()`. Is a structured JSON error body (`{status,error,message}`) required? → REQ-SEC-012
9. **Username uniqueness** — `USER_TABLE` has no unique constraint; the only guard is the app-level
   check in `AuthService.register`. Intended? → REQ-SEC-014
10. **`/login` content-type match** — `JsonUsernamePasswordAuthFilter` uses
    `request.getContentType().equals("application/json")` (exact). A client sending
    `application/json;charset=UTF-8` falls through to form auth and fails. Supported clients? → REQ-AUTH-008

## Coverage summary (detail per area file)

| Area | Requirements | Already automated | Designed only | Not covered |
|---|---|---|---|---|
| AUTH + VAL | 47 | 27 | 0 | 20 |
| USER | 28 | 9 | 0 | 19 |
| PAGE + SEC | 39 | 6 | 0 | 33 |
| **Total** | **114** | **42** | **0** | **72** |

"Already automated" counts requirements with at least one test touching them — several of those
tests assert loosely (`403 \| 500`, `200 \| 401 \| 403`) and would not catch a regression; they are
flagged per-area and should be tightened in Flow 5.

Biggest untested areas: **`/make-admin` authorization (nothing tests it)**, missing-field → 500,
`/delete` case-sensitivity, password never appearing in directory responses, expired-JWT handling,
malformed-JSON handling, injection-style path params, and almost all static page routes.

## Out of scope for this analysis

- Front-end JavaScript / DOM behaviour (`static/js/*.js`) except where it documents an endpoint contract.
- HTML page content, templating, styling.
- Load and performance beyond the per-request `api.max.response.time.ms` budget (that is a separate `PERF` effort).
- Migration off in-memory H2 to a production datasource.
- Cryptographic review of the JWT implementation / penetration testing.
- Fixing the `src/main` issues — they are recorded here as observations and defect candidates; remediation is out of QC's remit.
