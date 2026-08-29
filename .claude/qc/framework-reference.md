# QC Framework Reference — user-management

Shared ground truth for every `qc-*` skill. Read this before generating plans, cases, or code.
If anything here disagrees with the code, the code wins — update this file.

## Stack

| Thing | Value |
|---|---|
| Language / build | Java 21, Maven Wrapper (`mvnw.cmd` on Windows) |
| App | Spring Boot 3.5 (`com.example.management.Application`) |
| API testing | REST Assured 5.5 + TestNG 7.10 |
| Assertions | TestNG `Assert`, Hamcrest, `api.utils.ApiAssertions` |
| Schema validation | `json-schema-validator` via `matchesJsonSchemaInClasspath(...)` |
| Reporting | Allure TestNG 2.29 → `target/allure-results` |

## Endpoints under test

Constants live in `api.config.ApiEndpoints` — always reference the constant, never a raw string.

| Constant | Method + path | Auth | Notes |
|---|---|---|---|
| `LOGIN` | `POST /login` | none | returns `{token, user}` |
| `AUTHENTICATE` | `POST /api/v1/auth/authenticate` | none | same contract as login |
| `REGISTER` | `POST /api/v1/auth/register` | none | username is lower-cased server-side |
| `LOGOUT` | `GET /api/v1/auth/logout` | bearer | returns text containing "bye" |
| `HOME` | `GET /home` | session/bearer | HTML page, may 200-with-login-form or 302/401/403 |
| `DASHBOARD` | `GET /dashboard` | admin | HTML page |
| `DASHBOARD_USERS` | `GET /dashboard/users` | admin | JSON `List<UserDTO>` |
| `DELETE_USER` | `DELETE /delete/{email}` | admin | path param name is `email` in the client |
| `MAKE_ADMIN` | `POST /make-admin/{email}` | admin | role promotion |

**Not exposed by this service:** `GET /users/{id}`, `PUT /users/{id}`, server-side search.
Map such requirements onto the closest real contract (directory lookup by email, register =
create, make-admin = role update, client-side filtering) and say so explicitly in the artifact.

## Layout

```text
src/test/java/api
├── base      BaseTest, BaseApiClient, RequestSpecFactory, ResponseSpecFactory
├── clients   AuthApiClient, UserApiClient
├── config    ApiEndpoints, ConfigManager, Environment
├── models    AuthRequest/AuthResponse/RegisterRequest/UserResponse/AuthorityResponse (records)
├── tests     auth | users | validation | negative
└── utils     ApiAssertions, JsonUtils, RetryExecutor, SchemaValidator, TestDataFactory, TestDataLoader

src/test/resources
├── config    config.properties, config-ci.properties
├── schemas   auth-response, user-list, error-text (.schema.json)
├── testdata  auth.json, users.json
├── testng.xml           sequential suite
└── testng-parallel.xml  parallel suite (-Papi-parallel)
```

A second suite exists at `src/test/java/com/example/management/atdd` (ATDD `*IT` classes on
`BaseRestAssuredIT`). Keep the two suites separate — API-contract work goes in `api.tests`.

## Conventions that must be followed

- Test classes are `final`, extend `api.base.BaseTest`, and live in the package matching their
  category (`auth`, `users`, `validation`, `negative`).
- Every `@Test` carries a human-readable `description` — Allure and the summary report use it.
- Get HTTP clients from the base class: `authClient()`, `authClient(token)`, `userClient()`,
  `userClient(token)`. Never build a `RequestSpecification` inline in a test.
- Credentials come from `seededUsername(role)` / `seededPassword(role)` / `seededDisplayName(role)`
  where role ∈ `admin` | `standard` | `extra`. Never hard-code `alice@mail.co` in a test.
- New users come from `TestDataFactory.validRegisterRequest(prefix)` / `uniqueEmail(prefix)`
  (nanoTime-suffixed, `@api.framework.test`) so runs stay idempotent and parallel-safe.
- Request specs: `RequestSpecFactory.jsonRequestSpec(baseUri)` / `bearerRequestSpec(baseUri, token)`
  — reached through the `BaseTest` client helpers, not called directly from a test.
- Status + shape assertions go through `ResponseSpecFactory.okJson()`,
  `ResponseSpecFactory.withinMaxResponseTime()`, and `matchesJsonSchemaInClasspath("schemas/x.json")`.
- Semantic assertions go through `ApiAssertions` (`assertStatusCode`, `assertBodyContains`,
  `assertHeaderPresent`, `assertResponseTimeWithinBudget`, `assertErrorMessageNotBlank`).
- Wrap genuinely flaky first-hit calls in `RetryExecutor.runWithRetry(...)` — not everything.
- Config reads go through `ConfigManager.get(key, default)`; env vars override
  (`api.max.response.time.ms` → `API_MAX_RESPONSE_TIME_MS`).
- **Registering a new test class in `src/test/resources/testng.xml` (and `testng-parallel.xml`
  when it is parallel-safe) is part of writing it.** A class absent from the suite does not run in CI.

## Commands (PowerShell, from `d:\AI_Project\user-management`)

```powershell
.\mvnw.cmd test                                   # everything (JUnit + TestNG)
.\mvnw.cmd test -Dtest=AuthenticationApiTest      # one class
.\mvnw.cmd test "-Dtest=AuthenticationApiTest#shouldLoginWithValidCredentials"   # one method
.\mvnw.cmd test -Papi-parallel                    # parallel suite
.\mvnw.cmd allure:report                          # target/site/allure-maven-plugin
```

Against a deployed instance: set `$env:API_BASE_URL` and `$env:JWT_SECRET` first. Embedded runs
need neither — `BaseTest` boots the app on a random port with a test `jwt.secret`.

Result files after a run: `target/surefire-reports/` (TestNG XML + txt) and `target/allure-results/`.

## Artifact output locations

| Flow | Path |
|---|---|
| Requirement analysis | `docs/qc/analysis/<feature>.md` |
| Test plan | `docs/qc/plans/<feature>-test-plan.md` |
| Test cases | `docs/qc/cases/<feature>-test-cases.md` |
| Traceability matrix | `docs/qc/traceability.md` |
| Defect reports | `docs/qc/defects/DEF-<n>-<slug>.md` |
| Test summary | `docs/qc/reports/<date>-test-summary.md` |
| Artifact reviews | `docs/qc/reviews/<artifact>-review-<date>.md` |

Use kebab-case slugs. Dates are `YYYY-MM-DD` — read the real date from context, never guess.

## Case ID scheme

`TC-<AREA>-<NNN>` where AREA ∈ `AUTH` | `USER` | `VAL` | `NEG` | `SEC` | `PERF`.
Requirement IDs are `REQ-<AREA>-<NNN>`. Defects are `DEF-<NNN>`.
IDs are never reused — scan existing artifacts for the highest number before assigning.
