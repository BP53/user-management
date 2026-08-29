# Requirement Analysis — Page Routes, Security, Error Handling & Data

**Area codes:** `PAGE`, `SEC`   **Date:** 2026-08-26   **Part of:** [README.md](README.md)
**Subject:** static page routes, the security filter chain, JWT lifecycle, `@ControllerAdvice`
error handling, the data model, and runtime configuration

---

## Behaviour observed in code

### Page routes — `AppController` (`AppController.java:18-46`)
All return `forward:` to a static HTML file under `src/main/resources/static/`. The security
filter chain runs first; if it permits the request, the forward serves the HTML with status 200.

| Route | Forwards to | Security rule | Source |
|---|---|---|---|
| `GET /` | `index.html` | `permitAll` | `AppController.java:18-21` |
| `GET /login` | `/views/auth/login.html` | `permitAll` (+ `formLogin().loginPage("/login")`) | `AppController.java:23-26`; `SecurityConfig.java:53-55` |
| `GET /home` | `/views/homepage.html` | `authenticated()` | `AppController.java:28-31`; `SecurityConfig.java:45-49` |
| `GET /signup` | `/views/auth/signup.html` | `permitAll` | `AppController.java:33-36` |
| `GET /403` | `/views/auth/403.html` | `permitAll` (+ `exceptionHandling().accessDeniedPage("/403")`) | `AppController.java:38-41`; `SecurityConfig.java:56-58` |
| `GET /dashboard` | `/views/admin/dashboard.html` | `hasRole("ADMIN")` | `AppController.java:43-46`; `SecurityConfig.java:40` |
| unknown path | `/views/404.html` | — (`NoResourceFoundException` handler) | `ExceptionHandlerController.java:39-42` |

- Unauthenticated `GET /home`: the security chain has `formLogin` configured, so the
  `AuthenticationEntryPoint` is `LoginUrlAuthenticationEntryPoint` → **302 redirect to `/login`**
  (not a 401). Existing tests tolerate `200`-with-login-body, `302`, `401`, or `403`.
- Non-admin `GET /dashboard`: `AccessDeniedException` → `accessDeniedPage("/403")` forward → the
  403 HTML with status **403** (body contains the word "access").

### Security filter chain — `SecurityConfig.securityFilterChain` (`SecurityConfig.java:27-68`)
- `csrf().disable()` (`:34`).
- `headers().frameOptions().disable()` (`:35-36`) — `X-Frame-Options` is **not** sent.
- Authorization rules (`:37-52`), evaluated in order:
  1. `/dashboard`, `/dashboard/users`, `/delete/**` → `hasRole("ADMIN")`
  2. `"api/v1/auth/logout"` (**no leading `/`**), `/home` → `authenticated()`
  3. `anyRequest()` → `permitAll()`
- `sessionCreationPolicy(STATELESS)` (`:59-62`) — no HTTP session, no `JSESSIONID`.
- Filter order (`:63-65`): `JwtAuthFilter` → `JsonUsernamePasswordAuthFilter` (at the
  `UsernamePasswordAuthenticationFilter` position) → provider chain.
- `authenticationProvider` is a `DaoAuthenticationProvider` with `BCryptPasswordEncoder` and a
  `UserDetailsService` that throws `UserDoesNotExistException` on miss (`AppConfig.java:24-39`).

### JWT lifecycle — `security/jwt/*`
- `generateToken` (`JwtService.java:50-66`): HS256, subject = username, `issuedAt = now`,
  `expiration = now + 24h`. Persists a `Jwt` row (`token`, `user`, `loggedOut=false`).
- `JwtAuthFilter.doFilterInternal` (`JwtAuthFilter.java:36-77`):
  - No `Authorization` header, or not `Bearer ` → chain continues unauthenticated.
  - Otherwise: `extractUsername` (parses + verifies signature) → load `UserDetails` → load `Jwt`
    row → `isValidToken` (username match ∧ not expired ∧ not logged out) → set the security context.
  - `catch (IOException | ServletException | AuthenticationException)` → delegate to
    `handlerExceptionResolver`. **JJWT throws `io.jsonwebtoken.JwtException` (unchecked) for a bad
    signature, and `ExpiredJwtException` for an expired token — neither is caught here** → the
    exception propagates out of the filter → generic 500.
- `isValidToken` first calls `extractUsername(token.getToken())` — for an expired token this itself
  throws `ExpiredJwtException`.
- Logout marks `loggedOut=true` (`JwtService.java:91-95`); `getJwt` has no `loggedOut` filter so the
  row is still returned and re-updated on a second logout.
- No refresh token. No pruning of `TOKEN_TABLE`.

### Error handling — `ExceptionHandlerController` (`@ControllerAdvice`, `ExceptionHandlerController.java`)

| Exception | Handling | Result |
|---|---|---|
| `AuthenticationException` (`:18-25`) | status from the exception's `@ResponseStatus`, else `401`; body = `getMessage()` | 401/404/… `text/plain` |
| `MethodArgumentNotValidException` (`:27-37`) | `400`; body = field messages joined by `"\n "` | 400 `text/plain` |
| `NoResourceFoundException` (`:39-42`) | `forward:/views/404.html` | 404 HTML |
| `Exception` catch-all (`:44-52`) | status from `@ResponseStatus`, else `500`; body = `getMessage()` (may be null) | 500 `text/plain` |

- **No handler** for `HttpMessageNotReadableException` (malformed JSON body),
  `HttpRequestMethodNotSupportedException` (405), or `HttpMediaTypeNotSupportedException` (415) →
  all fall to the catch-all → **500**.
- `@ControllerAdvice` does **not** intercept exceptions thrown inside security filters
  (`JsonUsernamePasswordAuthFilter`, `JwtAuthFilter`) — those are handled by the filters' own
  handlers or become raw 500s.
- Error bodies are bare strings; the catch-all echoes `e.getMessage()` verbatim.

### Data model — `schema.sql`
- `USER_TABLE(id PK auto-inc, name, username, password, roles)` — **no unique constraint or index
  on `username`**.
- `TOKEN_TABLE(id PK auto-inc, user_id NOT NULL, token, is_logged_out DEFAULT FALSE)` — **no FK**
  to `USER_TABLE`.
- `roles` is a single `VARCHAR` holding comma-joined authorities with a trailing comma
  (`ROLE_ADMIN,`).
- Seed rows: `alice@mail.co` (`ROLE_ADMIN`), `bob@mail.co` (`ROLE_USER`), `John.Doe@mail.co`
  (`ROLE_USER`) — all bcrypt hash of `"pass"`. `John.Doe@mail.co` has capitals.
- `DROP TABLE IF EXISTS USER_TABLE, TOKEN_TABLE;` runs at the top of `schema.sql`.

### Configuration — `src/main/resources/application.properties`
- `spring.datasource.url=jdbc:h2:mem:userdb` — in-memory H2 only; no production datasource.
- `jwt.secret=${JWT_SECRET}` — **no default**; the context fails to start if `JWT_SECRET` is unset.
- `spring.sql.init.mode=always` — `schema.sql` (including the `DROP`s and seed `INSERT`s) executes
  on **every** startup.
- `logging.level.org.springframework.{jdbc,security,web,http}=DEBUG` — verbose; SQL parameters and
  security details go to the log.

---

## Requirements

### Page routes (`PAGE`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-PAGE-001 | `GET /` → 200, HTML, no authentication required | Functional | Low | `AppController.java:18-21` |
| REQ-PAGE-002 | `GET /login` → 200, HTML login page, public | Functional | Low | `AppController.java:23-26` |
| REQ-PAGE-003 | `GET /home` with a valid session/token → 200, homepage HTML | Functional | Medium | `AppController.java:28-31` |
| REQ-PAGE-004 | `GET /home` with no authentication → **not** the homepage content; a 302 redirect to `/login` (accept 401/403 pending the open question) | Security | High | `SecurityConfig.java:47-48,53-55` |
| REQ-PAGE-005 | `GET /signup` → 200, HTML, public | Functional | Low | `AppController.java:33-36` |
| REQ-PAGE-006 | `GET /403` → 200, HTML, public; also the target of access-denied forwards | Functional | Low | `AppController.java:38-41`; `SecurityConfig.java:56-58` |
| REQ-PAGE-007 | `GET /dashboard` as an admin → 200, dashboard HTML | Functional | High | `AppController.java:43-46` |
| REQ-PAGE-008 | `GET /dashboard` as an authenticated non-admin → 403, body contains `"access"` | Security | High | `SecurityConfig.java:40`; `NegativeApiTest.java:52-55` |
| REQ-PAGE-009 | `GET` of an unmapped path → 404, `404.html` content | Functional | Medium | `ExceptionHandlerController.java:39-42` |
| REQ-PAGE-010 | `GET /dashboard` with no token → not 200 dashboard content (redirect/401/403) | Security | High | `SecurityConfig.java:40` |

### Security — authorization model (`SEC`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-SEC-001 | The authorization matrix holds exactly: `ROLE_ADMIN` for `/dashboard`, `/dashboard/users`, `/delete/**`, **and `/make-admin/**`**; authenticated for `/home` and `/api/v1/auth/logout`; public for everything else | Security | **Critical** | `SecurityConfig.java:37-52` |
| REQ-SEC-002 | `POST /make-admin/**` requires `ROLE_ADMIN` — **observed:** unprotected (cross-ref [REQ-USER-040](user-directory.md)) | Security | **Critical** | `SecurityConfig.java:37-51` |
| REQ-SEC-003 | `GET /api/v1/auth/logout` requires authentication — **observed:** matcher `"api/v1/auth/logout"` is missing its leading `/`; confirm it binds (cross-ref [REQ-AUTH-066](authentication.md)) | Security | High | `SecurityConfig.java:46` |
| REQ-SEC-004 | Responses set no session cookie; the API is fully stateless | Security | Medium | `SecurityConfig.java:59-62` |
| REQ-SEC-005 | CSRF protection is disabled; this is acceptable only while auth is bearer-token based and no cookie session exists — document the dependency | Security | Medium | `SecurityConfig.java:34` |
| REQ-SEC-006 | `X-Frame-Options` (frame-options) is disabled — HTML pages can be framed (clickjacking exposure); decide whether to re-enable for the page routes | Security | Medium | `SecurityConfig.java:35-36` |

### Security — JWT (`SEC`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-SEC-020 | A token authenticates only while: signature valid ∧ subject matches a real user ∧ not past its 24h expiry ∧ not logged out | Security | High | `JwtService.java:34-40,63` |
| REQ-SEC-021 | A tampered / wrong-signature Bearer token on a protected route → **401** — **observed 500** (`JwtException` uncaught in `JwtAuthFilter`) | Negative | High | `JwtAuthFilter.java:53,73` |
| REQ-SEC-022 | An expired Bearer token on a protected route → **401** — **observed 500** (`ExpiredJwtException` uncaught) | Negative | High | `JwtService.java:31,42-44`; `JwtAuthFilter.java:73` |
| REQ-SEC-023 | A structurally invalid Bearer value (`"Bearer x"`, `"Bearer "`, non-JWT text) → 401, not 500 | Negative | High | `JwtAuthFilter.java:46-53`; `atdd.UserManagementAtddSessionRestAssuredIT#atdd_E5` |
| REQ-SEC-024 | A validly-signed token whose subject was since deleted → request is rejected (401/404), not authenticated | Security | Medium | `JwtAuthFilter.java:60`; `AppConfig.java:26` |
| REQ-SEC-025 | `Authorization` header without the `Bearer ` prefix → request proceeds unauthenticated (→ 401/redirect on protected routes), never 500 | Negative | Medium | `JwtAuthFilter.java:46-50` |
| REQ-SEC-026 | Authority strings are exactly `ROLE_ADMIN` / `ROLE_USER`; `hasRole("ADMIN")` maps to `ROLE_ADMIN` | Functional | Medium | `schema.sql`; `AuthService.java:71`; `AppService.java:50` |

### Security — error contract & input safety (`SEC`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-SEC-040 | Malformed JSON request body on any `POST` → **400** — **observed 500** (no `HttpMessageNotReadableException` handler) | Contract | Medium | `ExceptionHandlerController.java` (absent handler) |
| REQ-SEC-041 | Unsupported HTTP method on a known path → 405 — **observed 500** | Contract | Low | `ExceptionHandlerController.java:44-52` |
| REQ-SEC-042 | Unsupported `Content-Type` on a `POST` → 415 — **observed 500 / fallthrough** | Contract | Low | `ExceptionHandlerController.java:44-52`; `JsonUsernamePasswordAuthFilter.java:29` |
| REQ-SEC-043 | Validation (400) error bodies contain only field messages — no stack trace, no class names, no SQL | Security | Medium | `ExceptionHandlerController.java:29-33` |
| REQ-SEC-044 | The catch-all handler must not echo internal exception detail (`e.getMessage()`) that discloses implementation internals; define the acceptable error body | Security | Medium | `ExceptionHandlerController.java:44-52` |
| REQ-SEC-045 | Error responses have a consistent, documented shape (currently bare `text/plain`; decide if a JSON `{status,error,message}` contract is required) | Contract | Medium | `ExceptionHandlerController.java` |
| REQ-SEC-046 | SQL/HTML/script payloads in path params (`/delete/{email}`, `/make-admin/{email}`) and JSON string fields → handled safely (parameterised queries; `escapeHtml4` on the make-admin echo), never a 500 or executed SQL | Security | Medium | `UserRepository.java:51,65`; `AppController.java:64` |
| REQ-SEC-047 | Very long path/body values (e.g. a 10k-char email) → a clean 4xx, not a 500 or a timeout | Negative | Low | `RegisterRequest.java:18`; `UserRepository.java:65` |

### Data model & configuration (`SEC`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-SEC-060 | `USER_TABLE.username` should be unique at the database level — **observed:** no constraint; the app-level check in `AuthService.register` is the only guard (bypassable by case, or by a race) | Security | Medium | `schema.sql`; `AuthService.java:61` |
| REQ-SEC-061 | Stored `roles` should not accumulate duplicate or empty authorities — **observed:** trailing comma yields an empty authority; `make-admin` appends duplicates | Contract | Low | `UserRepository.java:31-33`; `AppService.java:49-51` |
| REQ-SEC-062 | The application must fail fast and clearly when `JWT_SECRET` is absent (it currently throws on context start) | Operational | Medium | `application.properties`; `JwtService.java:23` |
| REQ-SEC-063 | `spring.sql.init.mode=always` + `DROP TABLE` in `schema.sql` must not run against a persistent datasource (it would wipe data every restart) | Operational | Medium | `application.properties`; `schema.sql:1` |
| REQ-SEC-064 | DEBUG logging of `org.springframework.{security,web,jdbc,http}` should not persist tokens, passwords, or full SQL parameters in a shared environment | Security | Low | `application.properties` |
| REQ-SEC-065 | `TOKEN_TABLE` growth is bounded, or documented as acceptable (a new row per authentication, no pruning) | Operational | Low | `JwtService.java:50-55` |
| REQ-SEC-066 | Debug statement `System.out.println` in `AuthController.authenticate` should be removed | Contract | Low | `AuthController.java:20` |
| REQ-SEC-067 | Deleting a user should also remove or invalidate their `TOKEN_TABLE` rows (no orphan tokens) | Contract | Low | `schema.sql`; `UserRepository.java:64-68` |

---

## Risk notes (High / Critical)

- **REQ-SEC-001 / 002 (Critical).** The authorization matrix *is* the security of this service, and
  as written it has a hole (`/make-admin`) and a malformed rule (`logout`). Every other `SEC`
  requirement is secondary to getting this matrix right and proven.
- **REQ-SEC-021 / 022 / 023 (High).** The JWT filter's `catch` clause is too narrow for the library
  it uses. The practical effect: any attacker (or a legitimate client with a stale token) turns
  every protected route into a 500. It is not an auth bypass, but it is a reliable
  denial-of-service and a contract violation, and two existing tests are written loosely enough
  (`403 || 500`) to pass anyway — so it is currently invisible.
- **REQ-SEC-040 (Medium, but broad).** Malformed JSON is one of the most common client errors; a
  500 for it across every `POST` endpoint is a poor contract and inflates error-rate metrics.
- **REQ-SEC-060 (Medium).** No unique constraint is the root enabler of the `John.Doe@mail.co`
  duplicate scenario and any registration race.
- **REQ-PAGE-004 / 008 / 010 (High).** These are the page-level expressions of the role matrix;
  they must be verified alongside the API-level ones (REQ-USER-003/004).

---

## Already covered

| Requirement | Existing test | Note |
|---|---|---|
| REQ-PAGE-004 | `api.tests.auth.AuthenticationApiTest#shouldRejectUnauthorizedHomeAccess` | **weak**: accepts `200`-with-login / `302` / `401` / `403` |
| REQ-PAGE-008 | `api.tests.negative.NegativeApiTest#shouldReturn403ForNonAdminDashboardAccess` | asserts 403 + `"access"` |
| REQ-SEC-021 | `atdd.UserManagementAtddSessionRestAssuredIT#atdd_E6_homeWithForgedJwtIsDenied`; `ValidationApiTest#shouldRejectInvalidTokenOnProtectedRoute` | both accept `403 \| 500` — the defect passes |
| REQ-SEC-023 | `atdd.UserManagementAtddSessionRestAssuredIT#atdd_E5_homeWithMalformedAuthorizationIsDenied` | |
| REQ-SEC-026 | Implicit in `UserManagementApiTest#shouldGetAllUsersForAdmin` / `NegativeApiTest` non-admin tests | never asserted directly |
| REQ-SEC-020 (logout leg) | `ValidationApiTest#shouldRejectExpiredOrInvalidatedTokenAfterLogout` | covers the logged-out leg only, not expiry |

### Not covered

REQ-PAGE-001, -002, -003, -005, -006, -007, -009, -010;
REQ-SEC-001 (as a deliberate matrix test), -002, -003, -004, -005, -006, -022, -024, -025,
-040, -041, -042, -043, -044, -045, -046, -047, -060, -061, -062, -063, -064, -065, -066, -067.

---

## Open questions

Cross-area items 2, 3, 7, 8, 9 in [README.md](README.md#consolidated-open-questions). Local:

1. **REQ-PAGE-004** — intended response for unauthenticated `/home`: 302-to-login, or 401?
   *Assumption: 302 is acceptable for a page route; an API-style 401 is not required.*
2. **REQ-SEC-006** — should frame-options be re-enabled for the HTML page routes?
   *Assumption: yes for pages; file as low-severity.*
3. **REQ-SEC-045 / 044** — is the bare-`text/plain`-message error format the accepted contract, or
   is a structured JSON error body required? This decision shapes every negative test's assertion.
   *Assumption: keep `text/plain` + message; assert "non-empty, no stack trace" rather than an exact body.*
4. **REQ-SEC-063** — is there any environment where this app runs against a persistent DB? If not,
   this drops to informational.

## Out of scope

- Penetration testing of the JWT/bcrypt crypto or the H2 engine.
- Container / network / TLS configuration (assumed handled by the deployment).
- The actual remediation of any `src/main` finding — recorded here, fixed elsewhere.
- Front-end routing (`history.pushState`) and `localStorage` token handling in `static/js/*.js`.
