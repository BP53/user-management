# Requirement Analysis — Authentication & Registration

**Area codes:** `AUTH`, `VAL`   **Date:** 2026-08-26   **Part of:** [README.md](README.md)
**Subject:** `POST /login`, `POST /api/v1/auth/authenticate`, `POST /api/v1/auth/register`, `GET /api/v1/auth/logout`

---

## Behaviour observed in code

### `POST /login` — handled by a security filter, **not** a controller
- `JsonUsernamePasswordAuthFilter` is installed at the `UsernamePasswordAuthenticationFilter`
  position (`SecurityConfig.java:64`); its default processing URL is `POST /login`.
- `attemptAuthentication` (`JsonUsernamePasswordAuthFilter.java:28`): if
  `request.getContentType().equals("application/json")` → the body is read as `AuthRequest` and
  authenticated; otherwise `super.attemptAuthentication` runs the **form-login** path, reading
  `username` / `password` request parameters (`JsonUsernamePasswordAuthFilter.java:29-42`).
  - `request.getContentType()` is dereferenced directly — a request with no `Content-Type` → `NullPointerException` inside the filter.
  - The check is an exact `equals` — `application/json;charset=UTF-8` does **not** match and falls to the form path.
- The JSON path builds the token from `AuthRequest`, whose compact constructor lower-cases and
  trims the username and trims the password (`AuthRequest.java:16-19`). The form path does **not**
  apply this normalization.
- Success → `JwtAuthenticationSuccessHandler` (`JwtAuthenticationSuccessHandler.java:26`): generates
  a JWT, persists a `TOKEN_TABLE` row, writes `AuthResponse {user:{name,username,authorities[]}, token}`
  as `application/json`, status 200. If the principal is not an `AppUser`, it writes
  `{"user":null,"token":""}` with status 200 (`JwtAuthenticationSuccessHandler.java:29-34`).
- Failure → `JwtAuthenticationFailureHandler` (`JwtAuthenticationFailureHandler.java:18`): status
  **401**, `text/plain`, body = `exception.getMessage()`. Unknown user is hidden by
  `DaoAuthenticationProvider` as `BadCredentialsException` → body `"Bad credentials"`.
- `@Valid` is **never** applied on this path (no controller), so `AuthRequest`'s bean-validation
  annotations do not run here. A missing `username` JSON key → NPE in the record constructor →
  Jackson `ValueInstantiationException` → `catch (IOException) → throw new RuntimeException(e)`
  (`JsonUsernamePasswordAuthFilter.java:38-40`) → **500**.

### `POST /api/v1/auth/authenticate` — `AuthController.authenticate` (`AuthController.java:18-22`)
- `@Valid @RequestBody AuthRequest`; validation **is** enforced.
  - Empty / non-email username or empty password (keys present) → `MethodArgumentNotValidException`
    → `ExceptionHandlerController.handleValidationExceptions` (`ExceptionHandlerController.java:27`)
    → **400**, body = field messages joined by `"\n "` (`"Invalid email"`, `"Empty email"`, `"Empty Password"`).
  - Missing key (null) → NPE in `AuthRequest` constructor before validation → not a known exception
    type → `handleGeneralException` (`ExceptionHandlerController.java:44`) → **500**.
- `AuthService.authenticate` (`AuthService.java:36-57`): delegates to `authenticationManager`;
  on any `AuthenticationException` it rethrows `new BadCredentialsException("Incorrect username/password supplied")`
  → `ExceptionHandlerController.handleException` → no `@ResponseStatus` on `BadCredentialsException`
  → **401**, body `"Incorrect username/password supplied"`.
  - Note the body differs from `/login`'s `"Bad credentials"` for the same condition.
- On success it does a **second** lookup `userRepository.findByUsername(authRequest.username()).orElseThrow()`
  (`AuthService.java:51`) — `NoSuchElementException` → 500 if the row vanished between auth and lookup (race / latent).
- `System.out.println("Authenticating user: " + authRequest.username())` at `AuthController.java:20` (debug leftover).

### `POST /api/v1/auth/register` — `AuthController.register` (`AuthController.java:24-27`)
- `@Valid @RequestBody RegisterRequest` (`RegisterRequest.java`):
  | Field | Constraints | Message |
  |---|---|---|
  | `name` | `@NotBlank`, `@Size(max=50)` | `"Empty name"`, `"Name is too Long"` |
  | `username` | `@NotBlank`, `@Email`, `@Size(max=100)` | `"Empty email"`, `"Invalid email"`, `"Email is too Long"` |
  | `password` | `@NotBlank`, `@Size(min=8,max=50)`, `@Pattern("^\\s*\\S+\\s*$")` | `"Empty password"`, `"Invalid password length"`, `"Password can't include spaces"` |
- Compact constructor lower-cases+trims username, trims password, trims name (`RegisterRequest.java:26-30`) —
  runs **before** validation, so `@Size(min=8)` sees the trimmed password; missing key → NPE → **500** (same as above).
- `AuthService.register` (`AuthService.java:59-84`):
  - `userRepository.findByUsername(...)` present → `throw new UsernameIsTaken("Username already exists")`.
    `UsernameIsTaken extends ValidationException` with `@ResponseStatus(BAD_REQUEST)` (`UsernameIsTaken.java:7`)
    → `handleGeneralException` reads the annotation → **400**, body `"Username already exists"`.
  - The duplicate check is a DB `WHERE USERNAME = ?` (case-sensitive in H2) against the already-lower-cased input.
  - New user gets `authorities = [new SimpleGrantedAuthority("ROLE_USER")]` (`AuthService.java:71`), bcrypt password, is saved, gets a token, returns `AuthResponse` 200.
- Endpoint is `permitAll` — anonymous signup. The admin dashboard "add user" button also POSTs here
  with a Bearer token (`static/js/admin.js` `addUserForm`), but no elevation is applied or required.
- No rate limiting.

### `GET /api/v1/auth/logout` — `AuthController.logout` (`AuthController.java:29-33`)
- Security matcher is `"api/v1/auth/logout"` — **missing the leading `/`** (`SecurityConfig.java:46`).
  The real path is `/api/v1/auth/logout`; whether this matcher binds is uncertain (see open questions).
- `AuthService.logout` (`AuthService.java:86-93`): `request.getHeader("Authorization")` → `assert header != null`
  (assertions are disabled by default, so this is a no-op) → `header.substring(7)`.
  - No header → **NPE → 500**. Header shorter than 7 chars → `StringIndexOutOfBoundsException` → 500.
- `jwtService.invalidate(token)` (`JwtService.java:91-95`) → `getToken` → `jwtRepository.getJwt(token)`
  → not found → `InvalidJwtException` (`@ResponseStatus(UNAUTHORIZED)`, an `AuthenticationException`)
  → `handleException` → **401**, body `"Invalid web token"`.
  - Found → sets `loggedOut = true`, updates. The lookup query has no `is_logged_out` filter, so a
    second logout with the same token also succeeds → controller returns 200 `"Bye you're out"` again.
- After logout, `JwtService.isValidToken` returns false (`!token.isLoggedOut()` fails,
  `JwtService.java:39`) → the token no longer authenticates on protected routes.

### Shared serialization
- `authorities` serializes as `[{"authority":"ROLE_USER"}]` (`SimpleGrantedAuthority`), matching
  `src/test/resources/schemas/auth-response.schema.json`.
- JWT: HS256, 24h expiry (`JwtService.java:63`), secret from `${jwt.secret}` env var.

---

## Requirements

### `POST /login`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-AUTH-001 | Valid credentials with `Content-Type: application/json` → 200, body = `AuthResponse` with non-empty `token` and `user.{name,username,authorities[]}`, `Content-Type: application/json` | Functional | High | `JwtAuthenticationSuccessHandler.java:26-38` |
| REQ-AUTH-002 | Valid credentials as `application/x-www-form-urlencoded` (`username`/`password` params) → 200 and an authenticated session; **form path does not lower-case the username** so an exact-case match is required | Functional | Medium | `JsonUsernamePasswordAuthFilter.java:42`; `AuthenticationTest.java:31` |
| REQ-AUTH-003 | JSON-path username is lower-cased and trimmed before authentication (mixed-case / padded email still logs in) | Functional | High | `AuthRequest.java:16-19`; `atdd …AuthRestAssuredIT E4` |
| REQ-AUTH-004 | Wrong password for a known user → 401, `text/plain`, non-empty body | Negative | High | `JwtAuthenticationFailureHandler.java:20-24` |
| REQ-AUTH-005 | Unknown username → 401 (not 404); body `"Bad credentials"` (user-not-found is hidden) | Negative | High | `DaoAuthenticationProvider` default; `NegativeApiTest.java:19` |
| REQ-AUTH-006 | Body missing the `username` (or `password`) key entirely → **should be 400**; **observed 500** (NPE in `AuthRequest` constructor) | Contract | Medium | `AuthRequest.java:16`; `JsonUsernamePasswordAuthFilter.java:38-40` |
| REQ-AUTH-007 | Body with empty-string username/password (keys present) → 401 (constructor yields `""`, not null; no `@Valid` on this path) | Negative | Medium | `JsonUsernamePasswordAuthFilter.java`; `atdd …AuthRestAssuredIT N_AUTH_03` |
| REQ-AUTH-008 | Request with no `Content-Type`, or `application/json;charset=UTF-8` → defined behaviour (not 500); **observed**: null → NPE/500, charset variant → falls to form path → 401 | Contract | Medium | `JsonUsernamePasswordAuthFilter.java:29`; `atdd …AuthRestAssuredIT E3` |
| REQ-AUTH-009 | Each successful login persists a new `TOKEN_TABLE` row; a user may hold several concurrently valid tokens | Functional | Low | `JwtService.java:50-55` |
| REQ-AUTH-010 | Login response returns within `api.max.response.time.ms` | Performance | Low | `config.properties` |
| REQ-AUTH-011 | Failure response body is `text/plain` (not JSON) and never contains a token or password | Security | Medium | `JwtAuthenticationFailureHandler.java:22-24` |

### `POST /api/v1/auth/authenticate`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-AUTH-020 | Valid credentials → 200, `AuthResponse` identical in shape to `/login` | Functional | High | `AuthController.java:19-21`; `AuthService.java:36-56` |
| REQ-AUTH-021 | Response validates against `schemas/auth-response.schema.json` | Contract | High | `AuthenticationApiTest.java:26` |
| REQ-AUTH-022 | Wrong credentials → 401, body `"Incorrect username/password supplied"` | Negative | High | `AuthService.java:45-48`; `ExceptionHandlerController.java:18-25` |
| REQ-AUTH-023 | Present-but-empty / non-email username or empty password → 400, body contains the matching validation message(s) joined by newlines | Validation | Medium | `AuthController.java:19`; `ExceptionHandlerController.java:27-37` |
| REQ-AUTH-024 | Body missing a field key → **should be 400**; **observed 500** | Contract | Medium | `AuthRequest.java:16`; `ExceptionHandlerController.java:44-52` |
| REQ-AUTH-025 | A username stored with different case than the request cannot authenticate (lookup is case-sensitive; request is lower-cased) — seed user `John.Doe@mail.co` is unusable for login | Functional | Medium | `AuthRequest.java:17`; `UserRepository.java:50-56`; `schema.sql` |
| REQ-AUTH-026 | Endpoint is publicly reachable (no token required) | Security | Low | `SecurityConfig.java:50-51` |
| REQ-AUTH-027 | `/authenticate` and `/login` return the **same** failure semantics for the same input (currently the bodies differ) | Contract | Low | `AuthService.java:47` vs `JwtAuthenticationFailureHandler.java:23` |

### `POST /api/v1/auth/register` — registration

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-AUTH-040 | Valid new user → 200; `user.authorities == [{"authority":"ROLE_USER"}]`; `user.username` is the lower-cased input; non-empty `token`; schema-valid | Functional | High | `AuthService.java:59-83` |
| REQ-AUTH-041 | Username already present (compared case-insensitively against the lower-cased input) → 400, body `"Username already exists"` | Negative | High | `AuthService.java:61-64`; `UsernameIsTaken.java:7` |
| REQ-AUTH-042 | Endpoint is `permitAll`; anonymous callers can self-register as `ROLE_USER`; a Bearer token, if sent, grants no extra capability | Security | Medium | `SecurityConfig.java:50-51`; `static/js/admin.js` |
| REQ-AUTH-043 | Registration relies solely on the app-level check for uniqueness; a case-variant of an existing **uppercase-stored** username is accepted and creates a second row | Negative | Medium | `AuthService.java:61`; `schema.sql` (no unique constraint) |
| REQ-AUTH-044 | No rate limiting — unbounded account creation is possible | Security | Low | `AuthController.java:24`; `AuthService.java:59` |
| REQ-AUTH-045 | Registration response never echoes the submitted plaintext password | Security | Medium | `AuthService.java:80-83` |

### Register field validation (`VAL`)

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-VAL-001 | Blank `name` → 400, body contains `"Empty name"` | Validation | High | `RegisterRequest.java:12` |
| REQ-VAL-002 | `name` longer than 50 chars → 400, body contains `"Name is too Long"` | Validation | Medium | `RegisterRequest.java:13`; `atdd …RegisterRestAssuredIT E12` |
| REQ-VAL-003 | Blank `username` → 400, body contains `"Empty email"` | Validation | High | `RegisterRequest.java:16` |
| REQ-VAL-004 | `username` not in email format → 400, body contains `"Invalid email"` | Validation | High | `RegisterRequest.java:17`; `ValidationApiTest.java:29` |
| REQ-VAL-005 | `username` longer than 100 chars → 400, body contains `"Email is too Long"` | Validation | Medium | `RegisterRequest.java:18`; `atdd …RegisterRestAssuredIT E12` |
| REQ-VAL-006 | Blank `password` → 400, body contains `"Empty password"` | Validation | High | `RegisterRequest.java:21` |
| REQ-VAL-007 | `password` shorter than 8 chars (after trim) → 400, body contains `"Invalid password length"` | Validation | High | `RegisterRequest.java:22`; `NegativeApiTest.java:71` |
| REQ-VAL-008 | `password` longer than 50 chars → 400, body contains `"Invalid password length"` | Validation | Medium | `RegisterRequest.java:22` |
| REQ-VAL-009 | `password` containing internal whitespace → 400, body contains `"Password can't include spaces"` | Validation | Medium | `RegisterRequest.java:23`; `AuthenticationTest.java` `credentialsWithSpaces` |
| REQ-VAL-010 | `password` that is only whitespace → 400 (`@NotBlank` after trim) | Validation | Medium | `RegisterRequest.java:21,28`; `atdd …RegisterRestAssuredIT E11` |
| REQ-VAL-011 | Leading/trailing whitespace on `name`, `username`, `password` is trimmed before validation and persistence | Functional | Medium | `RegisterRequest.java:26-30` |
| REQ-VAL-012 | Body missing a field key → **should be 400**; **observed 500** (NPE in constructor before validation) | Contract | Medium | `RegisterRequest.java:26` |
| REQ-VAL-013 | Multiple simultaneous violations → all messages returned, joined by `"\n "` | Validation | Low | `ExceptionHandlerController.java:29-33`; `AuthenticationTest.java` `registerEmptyFields` |
| REQ-VAL-014 | `username` is lower-cased on create, so registering `ALICE@mail.co` collides with seeded `alice@mail.co` → 400 | Validation | Medium | `RegisterRequest.java:27`; `AuthService.java:61` |
| REQ-VAL-015 | Jakarta `@Email` accepts addresses without a TLD (e.g. `a@b`); document that this is the accepted contract | Validation | Low | `RegisterRequest.java:17` (default `@Email` regex) |

### `GET /api/v1/auth/logout`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-AUTH-060 | Valid Bearer token → 200, body contains `"Bye"` / `"out"`; the token's `TOKEN_TABLE` row is marked `is_logged_out = true` | Functional | High | `AuthController.java:32`; `JwtService.java:91-95` |
| REQ-AUTH-061 | After logout, the same token is rejected on protected routes | Security | High | `JwtService.java:34-40`; `ValidationApiTest.java:64` |
| REQ-AUTH-062 | Logout with no `Authorization` header → **should be 401**; **observed**: NPE → 500 (or, if the matcher does not bind, a permit-all pass-through) | Negative | High | `AuthService.java:88-91`; `SecurityConfig.java:46` |
| REQ-AUTH-063 | Logout with an `Authorization` header shorter than 7 characters → **should be 400/401**; **observed** `StringIndexOutOfBoundsException` → 500 | Negative | Medium | `AuthService.java:91` |
| REQ-AUTH-064 | Bearer token not present in `TOKEN_TABLE` (forged / foreign) → 401, body `"Invalid web token"` | Negative | Medium | `JwtService.java:87-89`; `InvalidJwtException.java:7` |
| REQ-AUTH-065 | Calling logout twice with the same token → **observed** second call also returns 200 | Contract | Low | `JwtRepository.java:42-49` (no `is_logged_out` filter) |
| REQ-AUTH-066 | The security matcher `"api/v1/auth/logout"` (no leading `/`) must actually protect the endpoint; confirm whether it binds | Security | High | `SecurityConfig.java:46` |

---

## Risk notes (High / Critical)

- **REQ-AUTH-006 / 024 / VAL-012 (missing key → 500).** One root cause: the `record` compact
  constructors dereference `username` / `name` before Jackson or Bean Validation can react. Every
  API consumer that omits a field — a common mistake — gets a 500, not a 400. Medium rather than
  High only because it is not a security or data-integrity issue.
- **REQ-AUTH-062 / 066 (logout).** Two compounding problems: the matcher string is malformed, and
  `AuthService.logout` assumes the header is present and ≥ 7 chars. Whichever way the matcher
  resolves, an unauthenticated logout call does not return a clean 401.
- **REQ-AUTH-025 / VAL-014 (case handling).** `/login` (JSON), `/authenticate`, `/register` all
  lower-case; the DB comparison is case-sensitive; the seed data contains a capitalised username.
  The result is a seeded account that cannot log in and a registration path that can be tricked
  into duplicates. Ties into REQ-SEC-014 (no unique constraint).
- **REQ-AUTH-001 / 020 / 040.** These are the backbone flows — every `USER` and most `PAGE`
  requirements depend on obtaining a valid token first.

---

## Already covered

| Requirement | Existing test |
|---|---|
| REQ-AUTH-001 | `api.tests.auth.AuthenticationApiTest#shouldLoginWithValidCredentials`; `AuthenticationTest#testJsonAuthentication` |
| REQ-AUTH-002 | `AuthenticationTest#testFormAuthentication` |
| REQ-AUTH-003 | `atdd.UserManagementAtddAuthRestAssuredIT#atdd_E4_loginNormalizesMixedCaseEmail` |
| REQ-AUTH-004 | `AuthenticationApiTest#shouldRejectInvalidLogin` |
| REQ-AUTH-005 | `NegativeApiTest#shouldReturn401ForUnknownEmailLogin` |
| REQ-AUTH-007 | `atdd.UserManagementAtddAuthRestAssuredIT#atdd_N_AUTH_03_loginWithEmptyPasswordIsRejected` |
| REQ-AUTH-008 | `atdd.UserManagementAtddAuthRestAssuredIT#atdd_E3_loginWithoutJsonContentTypeDoesNotReturnAuthToken` (partial) |
| REQ-AUTH-020 | `AuthenticationApiTest#shouldAuthenticateWithValidCredentials` |
| REQ-AUTH-021 | `AuthenticationApiTest#shouldLoginWithValidCredentials` (schema assertion) |
| REQ-AUTH-022 | `AuthenticationTest#LoginApiV1_wrongPassword` |
| REQ-AUTH-023 | `ValidationApiTest#shouldRejectInvalidAuthenticateBody`; `AuthenticationTest#LoginApiV1_emptyPassword`; `atdd …AuthRestAssuredIT#atdd_N_AUTH_04` |
| REQ-AUTH-040 | `AuthenticationApiTest#shouldRegisterNewUser`; `UserManagementApiTest#shouldCreateUserThroughRegisterEndpoint`; `AuthenticationTest#registerNewUser` |
| REQ-AUTH-041 | `ValidationApiTest#shouldRejectDuplicateUserRegistration`; `AuthenticationTest#registerNewUser` (2nd call) |
| REQ-AUTH-060 | `AuthenticationApiTest#shouldLogoutAuthenticatedUser` |
| REQ-AUTH-061 | `ValidationApiTest#shouldRejectExpiredOrInvalidatedTokenAfterLogout` |
| REQ-AUTH-062 | `NegativeApiTest#shouldReturn401Or403ForLogoutWithoutToken` — **weak assertion**: accepts `200 \| 401 \| 403`, so a 500 or a wrong contract would still pass |
| REQ-AUTH-065 | `atdd.UserManagementAtddSessionRestAssuredIT#atdd_E13_logoutTwiceSecondCallIsNotSuccessfulHomePath` |
| REQ-VAL-001 | `ValidationApiTest#shouldRejectMissingRequiredRegisterFields`; `atdd …RegisterRestAssuredIT#atdd_N_REG_04`; `AuthenticationTest#registerEmptyFields` |
| REQ-VAL-002 | `atdd.UserManagementAtddRegisterRestAssuredIT#atdd_E12_registerNameExceedsMaxLengthReturnsBadRequest` |
| REQ-VAL-004 | `ValidationApiTest#shouldRejectInvalidEmailFormat` |
| REQ-VAL-005 | `atdd.UserManagementAtddRegisterRestAssuredIT#atdd_E12_registerEmailExceedsMaxLengthReturnsBadRequest` |
| REQ-VAL-006 | `ValidationApiTest#shouldRejectMissingRequiredRegisterFields` |
| REQ-VAL-007 | `NegativeApiTest#shouldReturn400ForShortPasswordRegistration` |
| REQ-VAL-009 | `AuthenticationTest#credentialsWithSpaces` |
| REQ-VAL-010 | `atdd.UserManagementAtddRegisterRestAssuredIT#atdd_E11_registerPasswordOnlySpacesIsRejected` |
| REQ-VAL-011 | `AuthenticationTest#captialEmail` (registration normalizes `TEST@GIT.GIT` → `test@git.git`) |
| REQ-VAL-013 | `AuthenticationTest#registerEmptyFields` |

### Not covered

REQ-AUTH-006, -009, -010, -011, -024, -025, -026, -027, -043, -044, -045, -063, -064, -066;
REQ-VAL-003 (only via the "all blank" case, never in isolation), -008, -012, -014, -015.

---

## Open questions

Numbered items 1–5, 6, 10 in [README.md](README.md#consolidated-open-questions) all originate here.
Local to this area:

1. **REQ-AUTH-027** — should `/login` and `/authenticate` return byte-identical failure bodies?
   They currently differ (`"Bad credentials"` vs `"Incorrect username/password supplied"`).
   *Assumption: acceptable for now; documented, not a defect.*
2. **REQ-AUTH-065** — is a second logout returning 200 acceptable, or should it be 401?
   *Assumption: acceptable (idempotent success).*
3. **REQ-VAL-015** — confirm `a@b` (no TLD) is intentionally a valid `username`.
   *Assumption: yes — it is the framework default and changing it is a product decision.*
4. **REQ-AUTH-009** — is "many concurrent tokens per user, never pruned" the intended session model?
   *Assumption: yes for now; see REQ-SEC-017.*

## Out of scope

- The HTML served by `/login` and `/signup` (that is `PAGE`).
- Front-end token storage in `localStorage` (`static/js/main.js`).
- Brute-force / credential-stuffing resilience beyond noting the absence of rate limiting (REQ-AUTH-044).
