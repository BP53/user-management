# User Management REST Assured API Framework

Enterprise-style API automation for the Spring Boot `user-management` service using REST Assured, TestNG, and Maven.

> **Run the API for Postman (beginner guide):** see [`../postman/README.md`](../postman/README.md) — start Spring with `.\mvnw.cmd spring-boot:run` and set `JWT_SECRET` as documented there.

## Stack

- Java 21
- Spring Boot 3.5
- REST Assured 5.5
- TestNG 7.10
- Jackson (via Spring Boot)
- Allure TestNG reporting

## Framework layout

```text
src/test/java/api
├── base
├── clients
├── config
├── models
├── tests
└── utils

src/test/resources
├── config
├── schemas
├── testdata
├── testng.xml
└── testng-parallel.xml
```

## Covered APIs

| Area | Endpoints |
|------|-----------|
| Authentication | `POST /login`, `POST /api/v1/auth/authenticate`, `POST /api/v1/auth/register`, `GET /api/v1/auth/logout` |
| User directory | `GET /dashboard/users`, `DELETE /delete/{email}`, `POST /make-admin/{email}` |
| Session / pages | `GET /home`, `GET /dashboard` |

This service does not expose standalone `GET /users/{id}`, `PUT /users/{id}`, or server-side search endpoints. The framework maps those requirements to the closest real contracts: directory lookup by email, registration as create, promotion as role update, and client-side filtering helpers.

## Prerequisites

- JDK 21
- Maven Wrapper (`mvnw.cmd` / `mvnw`)
- `JWT_SECRET` for non-embedded runs against a manually started app

Embedded Spring Boot tests use `src/test/resources/application.properties`.

## Run commands

Run all Maven tests, including JUnit and TestNG:

```powershell
Set-Location d:\AI_Project\user-management
.\mvnw.cmd test
```

Run only the TestNG API suite:

```powershell
.\mvnw.cmd test -Dtest=AuthenticationApiTest,UserManagementApiTest,ValidationApiTest,NegativeApiTest
```

Run the parallel TestNG suite:

```powershell
.\mvnw.cmd test -Papi-parallel
```

Run against a deployed instance:

```powershell
$env:API_BASE_URL='http://localhost:8080'
$env:JWT_SECRET='<base64-hs256-secret>'
.\mvnw.cmd test -Dtest=AuthenticationApiTest
```

Generate Allure results:

```powershell
.\mvnw.cmd test
.\mvnw.cmd allure:serve
```

## Configuration

Primary file: `src/test/resources/config/config.properties`

| Key | Purpose |
|-----|---------|
| `api.base.url` | Base URI template for embedded runs |
| `api.max.response.time.ms` | Response-time budget |
| `api.retry.attempts` | Retry count for selected calls |
| `logging.enabled` | REST Assured request/response logging |

Environment overrides:

- `API_BASE_URL`
- `TEST_ENV=ci` loads `config-ci.properties`
- Any property key as an environment variable using uppercase with underscores

## Add a new API test

1. Add or extend a client in `api/clients`.
2. Add request/response models in `api/models` when JSON contracts need typed access.
3. Add schema files under `src/test/resources/schemas` when response shape should be enforced.
4. Add reusable data to `src/test/resources/testdata`.
5. Create a TestNG class under `api/tests/...` extending `api.base.BaseTest`.
6. Register the class in `testng.xml` and `testng-parallel.xml`.

## Best practices used here

- One scenario per test method with behavior-oriented names.
- Shared request/response specifications instead of ad hoc REST calls.
- Externalized config, test data, and JSON schemas.
- API clients hide endpoint paths and serialization.
- Assertions validate status, body, headers, response time, and schema where applicable.
- Negative paths are separated from happy-path suites.

## Scalability recommendations

- Keep clients thin and route-specific; avoid a single mega-client.
- Add new suites by domain (`auth`, `users`, `admin`) rather than growing one class.
- Prefer disposable users with unique emails for parallel-safe data.
- Add contract schemas when the API surface stabilizes.
- Split embedded Spring Boot tests from external-environment smoke suites when CI grows.

## CI/CD example

See `.github/workflows/api-automation.yml` for a dedicated API automation job with JWT secret injection and Allure artifact upload.
