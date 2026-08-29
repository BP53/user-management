---
name: qc-data
description: Flow 4 of 7 — test data management for the user-management API framework. Creates and maintains JSON fixtures under src/test/resources/testdata, TestDataFactory builders, and JSON schemas under src/test/resources/schemas, keeping runs idempotent and independent. Use when tests need new users, payloads, boundary datasets, DataProviders, or a response schema.
---

# QC Flow 4 — Test Data

Read `.claude/qc/framework-reference.md` first.

Goal: every case in flow 3 has data it can rely on, and the suite stays re-runnable against a
database that previous runs have already dirtied.

## The three data sources — pick deliberately

| Source | Use for | Mechanism |
|---|---|---|
| **Seeded fixtures** | Stable identities that tests read but rarely mutate | `testdata/users.json` → `seededUsername/Password/DisplayName(role)` |
| **Generated** | Anything a test creates, deletes, or promotes | `TestDataFactory.validRegisterRequest(prefix)` — unique per run |
| **Inline literals** | One-off invalid payloads whose value *is* the point | Declared in the test method |

Rule of thumb: **if the test mutates it, generate it.** The seeded `admin` / `standard` / `extra`
users are shared across the whole suite — a test that deletes or promotes a seeded user breaks
every test that runs after it. That is the single biggest flakiness source in this repo.

## Steps

1. Read the current state before adding anything: `src/test/resources/testdata/*.json`,
   `api.utils.TestDataFactory`, `api.utils.TestDataLoader`, `src/test/resources/schemas/*.json`.
2. **Fixtures** — extend `users.json` / `auth.json` only for genuinely new stable identities.
   Keep the existing shape (`{"role": {"name", "username", "password"}}`) and add a matching
   accessor path; do not rename existing keys, tests depend on them.
3. **Generated data** — add a builder to `TestDataFactory` for each new payload type, following
   `validRegisterRequest(prefix)`. Uniqueness comes from `TestDataFactory.uniqueEmail(prefix)`
   (`<prefix>.<nanoTime>@api.framework.test`) — reuse it rather than inventing a second scheme, and
   give each builder a distinct prefix so failures name their own source.
4. **Boundary datasets** — for a field under boundary/equivalence testing, add a TestNG
   `@DataProvider` returning `{input, expectedStatus, label}` rows rather than N near-identical
   test methods. Put the provider on the test class, or a shared provider class if reused.
5. **Schemas** — when a response contract is asserted, there must be a schema in
   `src/test/resources/schemas/`. Draft-07, `"required"` listing every guaranteed field,
   `"additionalProperties": true` unless the contract genuinely forbids extras. Validate with
   `matchesJsonSchemaInClasspath("schemas/<name>.schema.json")`.
6. **Cleanup** — the framework has no automatic rollback. Either generate throwaway data, or have
   the test restore what it changed in a `@AfterMethod`. State which strategy each new dataset uses.
7. **Secrets** — never commit a real credential. `JWT_SECRET` comes from the environment;
   `BaseTest` supplies a throwaway test secret via `@TestPropertySource`.

## Checklist before finishing

- [ ] No test mutates a seeded user, or it restores it afterwards
- [ ] Generated identities are unique under `-Papi-parallel`
- [ ] Every asserted response contract has a schema file
- [ ] Fixture JSON parses (`.\mvnw.cmd test -Dtest=<TouchingTest>` runs clean)
- [ ] No real secrets, tokens, or production data added

## Rules

- Data changes are additive. Renaming or removing an existing fixture key means updating every
  reference — grep for it and do so, or do not rename.
- Do not scatter magic strings across test classes; if two tests need the same value, it belongs in
  a fixture or a factory.
- Report exactly which files you touched and which tests now depend on them.
