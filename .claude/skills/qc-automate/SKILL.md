---
name: qc-automate
description: Flow 5 of 7 — automation code generation for the user-management API framework. Turns designed TC-* cases into REST Assured + TestNG test methods, API client methods, and model records that match the existing framework conventions, and registers them in testng.xml. Use when the user asks to automate test cases, write API tests, add coverage for an endpoint, or extend the test suite.
---

# QC Flow 5 — Automation

Read `.claude/qc/framework-reference.md` first, then the case file in `docs/qc/cases/` if one
exists. Without designed cases, either run `qc-design` first or derive the cases inline and state
that you did — do not invent coverage as you type.

Goal: each `TC-*` becomes exactly one `@Test` method that a reader can trace back to its case.

## Before writing anything

Read the nearest existing test in the target package and mirror it. `AuthenticationApiTest` is the
reference for style: `final class`, extends `BaseTest`, described `@Test`s, `ResponseSpecFactory`
specs, schema validation, `ApiAssertions` for the rest.

## Placement

| Case type | Package | Class |
|---|---|---|
| Login / register / logout / token | `api.tests.auth` | `AuthenticationApiTest` |
| Directory, delete, make-admin | `api.tests.users` | `UserManagementApiTest` |
| Field validation, boundaries | `api.tests.validation` | `ValidationApiTest` |
| Error paths, auth failures, malformed input | `api.tests.negative` | `NegativeApiTest` |
| Multi-call journeys | `com.example.management.atdd` | `*RestAssuredIT` on `BaseRestAssuredIT` |

Add to the existing class when one fits. Create a new `final` class only for a genuinely new area —
and then register it in **both** `testng.xml` and `testng-parallel.xml` if it is parallel-safe.

## Method template

```java
@Test(description = "TC-AUTH-007 — register rejects a duplicate username")
public void shouldRejectDuplicateRegistration() {
    RegisterRequest request = TestDataFactory.validRegisterRequest("duplicate");
    authClient().registerRaw(request).then().statusCode(200);

    Response response = authClient().registerRaw(request);

    ApiAssertions.assertStatusCode(response, 409);
    ApiAssertions.assertErrorMessageNotBlank(response);
}
```

- Name: `should<Behaviour><Condition>` — the behaviour, not the mechanics.
- `description` starts with the case ID so Allure and the summary report trace back to flow 3.
- Arrange / act / assert separated by blank lines.
- Client calls come from `authClient()` / `userClient()` (add `(token)` when authenticated).
  If the endpoint has no client method yet, add one to `AuthApiClient` / `UserApiClient` — a raw
  variant returning `Response` and, where a typed contract exists, a deserialising variant.
- Reference `ApiEndpoints` constants in client methods; never a raw path string in a test.

## Assertion ladder — use in this order

1. `response.then().spec(ResponseSpecFactory.okJson())` — status + content type
2. `.spec(ResponseSpecFactory.withinMaxResponseTime())` — time budget
3. `.body(matchesJsonSchemaInClasspath("schemas/x.schema.json"))` — shape
4. `response.as(SomeResponse.class)` + `Assert.assertEquals(...)` — semantics
5. `ApiAssertions.*` — headers, non-blank errors, raw status on error paths

## Rules

- **Never weaken an assertion to get green.** If the app returns 500 where the case expects 400,
  the test stays red and you hand it to flow 7 as a defect. Do not add `@Ignore`, do not broaden a
  status check to `anyOf(400, 500)`, do not delete the case.
- **Never touch `src/main`.** Fixing the app is not this flow's job.
- One case, one method. No loops over unrelated scenarios — use a `@DataProvider` for genuine
  parameterised variants (flow 4 supplies it).
- Deterministic: no clock-dependent or ordering-dependent assumptions; unique generated identities
  so `-Papi-parallel` stays safe.
- Only wrap in `RetryExecutor.runWithRetry` when the flakiness is genuinely environmental (first
  request against a just-booted context). Retrying a real failure hides a defect.
- New class ⇒ update `testng.xml`. Skipping this means it silently never runs in CI.

## Finish by compiling and running

```powershell
.\mvnw.cmd test -Dtest=<TheTestClass>
```

Report the real result. If it fails, that is flow 6's input — hand it over with the actual output,
do not describe a run you did not perform.
