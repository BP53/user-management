# Requirement Analysis — User Directory & Role Management

**Area code:** `USER`   **Date:** 2026-08-26   **Part of:** [README.md](README.md)
**Subject:** `GET /dashboard/users`, `DELETE /delete/{email}`, `POST /make-admin/{email}`

> This service exposes **no** `GET /users/{id}`, `PUT /users/{id}`, or server-side search. The
> requirements below map those needs onto the real contracts: directory listing + client-side
> lookup by email = "get user"; `register` = "create user"; `make-admin` = "role update";
> `delete/{email}` = "delete user". The client-side filter helper in `UserApiClient` is a test
> convenience, not a server requirement.

---

## Behaviour observed in code

### `GET /dashboard/users` — `AppController.getAllUsers` (`AppController.java:48-52`)
- Secured by `hasRole("ADMIN")` (`SecurityConfig.java:39-44`, matcher `/dashboard/users`).
- Returns `ResponseEntity.status(200).body(appService.getAllUsers())` — a `List<UserDTO>`,
  `@ResponseBody` JSON.
- `AppService.getAllUsers` (`AppService.java:29-38`) maps every `AppUser` to
  `UserDTO(name, username, authorities)` — **no password field** on `UserDTO` (`UserDTO.java:7`).
- `UserRowMapper` (`UserRowMapper.java:10-21`) splits the `ROLES` column on `,`. The column is
  written with a trailing comma (`UserRepository.java:31-33`), so every user's `authorities` list
  ends with an empty `SimpleGrantedAuthority("")`.
- Matches `src/test/resources/schemas/user-list.schema.json`.

### `DELETE /delete/{user}` — `AppController.delete` (`AppController.java:54-59`)
- Secured by `hasRole("ADMIN")` via `/delete/**` (`SecurityConfig.java:42`).
- `appService.deleteUser(user)` → `userRepository.delete(user)` →
  `DELETE FROM USER_TABLE WHERE USERNAME = ?`; returns `affectedRows == 1` (`UserRepository.java:64-68`).
  - `true` → `200 "Deleted"`; otherwise → `404 "Not Found"`.
- The `{user}` path variable is used **verbatim** — no `toLowerCase()`, unlike `make-admin` and the
  auth endpoints. `DELETE /delete/Bob@mail.co` against seeded `bob@mail.co` → 0 rows → 404.
- Parameterised SQL (`?`) — injection-resistant.
- Deleting a user leaves their `TOKEN_TABLE` rows in place (no cascade; `schema.sql` declares no FK).
- No self-deletion guard — an admin can delete their own account.
- `affectedRows == 1` is exact: if duplicate usernames existed, a delete removing 2 rows returns
  `false` → 404 despite having deleted them.

### `POST /make-admin/{email}` — `AppController.makeAdmin` (`AppController.java:61-66`)
- 🔴 **Not listed in any `requestMatchers(...)` block.** It falls through to
  `.anyRequest().permitAll()` (`SecurityConfig.java:50-51`). **No authentication or role is
  required to call it.**
- `AppService.makeAdmin` (`AppService.java:44-54`):
  - `findByUsername(email.toLowerCase())` → `orElseThrow(new UserDoesNotExistException("Username not found"))`.
    `UserDoesNotExistException` carries `@ResponseStatus(NOT_FOUND)` and is an `AuthenticationException`
    → `ExceptionHandlerController.handleException` → **404**, body `"Username not found"`.
  - Found → `authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"))` with **no check** for an
    existing `ROLE_ADMIN` → the CSV `ROLES` column accumulates duplicates on repeated calls.
  - `userRepository.update(user)` (`UserRepository.java:70-86`) — builds `roles` as a `StringBuilder`
    and passes the **`StringBuilder` object itself** as the SQL parameter (line 83), whereas
    `save` passes `roles.toString()` (line 41). Behaviour depends on JDBC coercion.
- Returns `ResponseEntity.ok(StringEscapeUtils.escapeHtml4(email) + " is now Admin")` — the
  reflected email is HTML-escaped (`AppController.java:64`). Status 200.
- `email.toLowerCase()` before lookup — so an uppercase-stored username (seed `John.Doe@mail.co`)
  is never found → 404.

### Security matrix touching this area (`SecurityConfig.java:37-52`)

```
/dashboard, /dashboard/users, /delete/**   → hasRole("ADMIN")
api/v1/auth/logout, /home                   → authenticated()      (logout matcher lacks leading /)
anyRequest()                                → permitAll()          ← /make-admin/** lands here
```

Roles are stored/compared as `ROLE_ADMIN` / `ROLE_USER`; `hasRole("ADMIN")` checks authority
`ROLE_ADMIN`. Seed: `alice@mail.co` = `ROLE_ADMIN`, `bob@mail.co` / `John.Doe@mail.co` = `ROLE_USER`
(`schema.sql`).

---

## Requirements

### `GET /dashboard/users`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-USER-001 | Admin Bearer token → 200, JSON array; each item `{name, username, authorities[]}`; contains every seeded user; validates against `schemas/user-list.schema.json` | Functional | High | `AppController.java:50-51`; `AppService.java:29-38` |
| REQ-USER-002 | The response never contains a `password` field for any user | Security | High | `UserDTO.java:7` |
| REQ-USER-003 | Authenticated non-admin → 403 (body contains `"access"`), and no user data in the body | Security | High | `SecurityConfig.java:44`; `NegativeApiTest.java:44` |
| REQ-USER-004 | No token → not 200 (redirect to `/login` or 401/403); no user data leaked | Security | High | `SecurityConfig.java:53-55` |
| REQ-USER-005 | Forged / malformed Bearer token → **should be 401**; **observed 500** (JJWT `RuntimeException` uncaught in `JwtAuthFilter`) | Negative | High | `JwtAuthFilter.java:52-53,73`; `ValidationApiTest.java:56-60` |
| REQ-USER-006 | Directory response returns within `api.max.response.time.ms` | Performance | Low | `config.properties` |
| REQ-USER-007 | Each user's `authorities` list contains a trailing empty-string authority (`{"authority":""}`) due to the trailing comma in the `ROLES` CSV — decide whether this is acceptable or a defect | Contract | Low | `UserRepository.java:31-33`; `UserRowMapper.java:16-19` |
| REQ-USER-008 | The list reflects prior mutations in the same session: a user deleted via `/delete` is absent; a user promoted via `/make-admin` shows `ROLE_ADMIN` | Functional | Medium | `AppService.java:29-38` |

### `DELETE /delete/{email}`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-USER-020 | Admin deletes an existing user → 200, body `"Deleted"`; the user no longer appears in the directory | Functional | High | `AppController.java:56-57`; `UserRepository.java:64-68` |
| REQ-USER-021 | Admin deletes a non-existent username → 404, body `"Not Found"` | Negative | High | `AppController.java:58`; `NegativeApiTest.java:63` |
| REQ-USER-022 | Repeating the delete of an already-deleted user → second call returns 404 (not a 200 no-op) | Negative | High | `UserRepository.java:66-67`; `AuthenticationTest.java` `deletingUser` |
| REQ-USER-023 | Authenticated non-admin attempt → 403/401; the target user is **not** deleted | Security | High | `SecurityConfig.java:42-44` |
| REQ-USER-024 | No token → not 200; no deletion occurs | Security | High | `SecurityConfig.java:42-44` |
| REQ-USER-025 | The `{email}` path variable is matched case-sensitively (no `toLowerCase()`), unlike `make-admin` / auth — `DELETE /delete/Bob@mail.co` for stored `bob@mail.co` → 404 | Contract | Medium | `AppController.java:55`; `UserRepository.java:65` |
| REQ-USER-026 | Deleting a user leaves their `TOKEN_TABLE` rows orphaned (no cascade) | Contract | Medium | `schema.sql`; `UserRepository.java:64-68` |
| REQ-USER-027 | An admin can delete their own account (no self-protection); afterwards that admin's token no longer authenticates | Contract | Low | `AppService.java:40-42` |
| REQ-USER-028 | A path value containing SQL/HTML metacharacters or URL-encoded characters → safe 404 (parameterised query), never a 500 or executed SQL | Security | Medium | `UserRepository.java:65` |
| REQ-USER-029 | Delete response returns within `api.max.response.time.ms` | Performance | Low | `config.properties` |

### `POST /make-admin/{email}`

| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-USER-040 | 🔴 The endpoint **must require `ROLE_ADMIN`**. **Observed:** it is absent from the security config and is reachable with no authentication — any anonymous caller can promote any account to admin | Security | **Critical** | `SecurityConfig.java:37-51` (no matcher); `AppController.java:61` |
| REQ-USER-041 | Admin promotes an existing user → 200, body `"<escaped-email> is now Admin"`; the target gains `ROLE_ADMIN` and the directory reflects it | Functional | High | `AppController.java:62-65`; `AppService.java:44-53` |
| REQ-USER-042 | Promote a non-existent username → 404, body `"Username not found"` | Negative | High | `AppService.java:46-47`; `UserDoesNotExistException.java:7` |
| REQ-USER-043 | The `{email}` path value **is** lower-cased before lookup (opposite of `/delete`) — an uppercase-stored username → 404 | Contract | Medium | `AppService.java:46` |
| REQ-USER-044 | Promoting a user who is already an admin → 200; **observed:** `ROLE_ADMIN` is appended again, growing the `ROLES` CSV — decide whether promotion must be idempotent | Contract | Medium | `AppService.java:49-51`; `atdd.UserManagementAtddAdminRestAssuredIT#atdd_E17` |
| REQ-USER-045 | The email echoed in the response body is HTML-escaped (`escapeHtml4`), so a `<script>`-bearing path value is neutralised in the body | Security | Medium | `AppController.java:64` |
| REQ-USER-046 | After promotion, the target user can access `ROLE_ADMIN` routes (`/dashboard`, `/dashboard/users`, `/delete/**`) with a **freshly issued** token; an already-issued token still carries the old authorities until re-login | Functional | Medium | `JwtAuthFilter.java:60-70` (authorities loaded from `userDetailsService` per request) |
| REQ-USER-047 | `UserRepository.update` persists the `ROLES` value correctly despite binding a `StringBuilder` (not `String`) as the parameter | Contract | Medium | `UserRepository.java:79-85` vs `:35-44` |
| REQ-USER-048 | There is **no** endpoint to demote an admin or remove a role — document this gap | Functional | Low | `AppController.java` (no such mapping) |
| REQ-USER-049 | A path value with SQL/HTML metacharacters → safe 404, never 500 or executed SQL | Security | Medium | `UserRepository.java:51` (parameterised) |

---

## Risk notes (High / Critical)

- **REQ-USER-040 (Critical).** `/make-admin/{email}` is a privilege-escalation primitive exposed to
  the entire internet. Impact: total compromise of the authorization model — an attacker promotes
  their own freshly-registered account, then has every admin capability. Likelihood: maximal — one
  unauthenticated `POST`, no token, no CSRF (CSRF is disabled), path is guessable from the UI JS
  (`static/js/admin.js` `makeAdmin()`). This is the single most important finding in the whole
  analysis and **has no test anywhere**.
- **REQ-USER-005 (High).** A forged Bearer token on `/dashboard/users` (and every other protected
  route) yields a 500 because `JwtAuthFilter` only catches `IOException | ServletException |
  AuthenticationException` (`JwtAuthFilter.java:73`) while JJWT throws unchecked
  `JwtException` subtypes. Contract break, noisy 500s, and the existing test hides it by accepting
  `403 || 500`.
- **REQ-USER-002 / 003 / 004 (High).** The directory is the one endpoint that returns bulk user
  data; confirming it is admin-only and password-free is essential.
- **REQ-USER-020..024 (High).** Delete is destructive and admin-gated; both the success path and
  every rejection path need certainty.

---

## Already covered

| Requirement | Existing test | Note |
|---|---|---|
| REQ-USER-001 | `api.tests.users.UserManagementApiTest#shouldGetAllUsersForAdmin` | asserts 200 + schema + two known users present |
| REQ-USER-008 (lookup) | `UserManagementApiTest#shouldFindUserByEmailInDirectory` | client-side find by email |
| REQ-USER-003 | `api.tests.negative.NegativeApiTest#shouldReturn403ForNonAdminDirectoryAccess` | **weak**: accepts `401 \| 403` |
| REQ-USER-005 | `api.tests.validation.ValidationApiTest#shouldRejectInvalidTokenOnProtectedRoute` | **weak**: accepts `403 \| 500` — masks the defect |
| REQ-USER-020 | `UserManagementApiTest#shouldDeleteExistingUser`; `AuthenticationTest#deletingUser` | |
| REQ-USER-021 | `NegativeApiTest#shouldReturn404WhenDeletingUnknownUser` | |
| REQ-USER-022 | `AuthenticationTest#deletingUser` (2nd call → `"Not Found"`) | |
| REQ-USER-041 | `UserManagementApiTest#shouldPromoteUserToAdmin` | asserts 200 + body contains `"admin"` — does **not** verify the role actually took effect |
| REQ-USER-044 | `atdd.UserManagementAtddAdminRestAssuredIT#atdd_E17_makeAdminOnExistingAdminStillConfirmsPromotion` | confirms 200; does not check for duplicate authorities |

### Not covered

REQ-USER-002, -004, -006, -007, -008 (mutation-reflection), -023, -024, -025, -026, -027, -028,
-029, **-040 (the Critical one)**, -042, -043, -045, -046, -047, -048, -049.

---

## Open questions

Cross-area items 1 (make-admin authz), 5 (case handling) in [README.md](README.md#consolidated-open-questions).
Local:

1. **REQ-USER-007** — is the trailing empty `{"authority":""}` in every user's authorities list an
   accepted quirk or a defect to fix at the source (`UserRepository` roles serialization)?
   *Assumption: defect — should be filed, low severity.*
2. **REQ-USER-044** — must `make-admin` be idempotent (no duplicate `ROLE_ADMIN`)?
   *Assumption: yes.*
3. **REQ-USER-025 vs REQ-USER-043** — the intended case rule for path-param identifiers. `delete`
   and `make-admin` disagree with each other today.
   *Assumption: both should be case-insensitive.*
4. **REQ-USER-027** — should an admin be prevented from deleting their own account?
   *Assumption: out of scope for now; documented only.*

## Out of scope

- The dashboard HTML page itself (`GET /dashboard`) — see [pages-and-security.md](pages-and-security.md).
- Client-side search / filter behaviour in `static/js/admin.js`.
- Pagination / sorting of the directory (the endpoint returns the full list unconditionally).
