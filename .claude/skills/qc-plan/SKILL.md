---
name: qc-plan
description: Flow 2 of 7 — test planning for the user-management service. Produces a test plan with scope, test levels, strategy, environments, entry/exit criteria, risk-based prioritisation, and deliverables. Use when the user asks for a test plan, test strategy, coverage approach, or how a release/feature should be tested before cases are written.
---

# QC Flow 2 — Test Planning

Read `.claude/qc/framework-reference.md` first. Read the matching
`docs/qc/analysis/<feature>.md` if one exists; if not, either run `qc-analyze` first or derive
requirements inline and say that you did.

Goal: decide what will be tested, at which level, in what order, and what "done" means — before
anyone writes a case.

## Steps

1. **Scope.** In-scope endpoints/behaviours, and an explicit out-of-scope list with reasons.
   Endpoints this service does not expose belong in out-of-scope, not in a wish list.
2. **Pick the level for each requirement.** Do not default everything to API tests:
   - `api.tests.*` (REST Assured + TestNG) — contract, status, schema, auth, validation. Default.
   - `atdd` `*IT` classes — end-to-end journeys across several calls.
   - `AuthenticationTest` / JUnit unit tests — pure logic, JWT handling, no HTTP.
   State the level per requirement and why.
3. **Choose techniques per requirement.** Equivalence partitioning, boundary values, decision table,
   state transition (login → authorised → logout), error guessing, pairwise for combinations.
   Naming the technique is what makes case design in flow 3 systematic rather than ad hoc.
4. **Prioritise by risk** from the analysis: P1 (High risk, must pass before merge),
   P2 (Medium, runs in the full suite), P3 (Low, nice to have). Give the P1 set a run command.
5. **Environments.** Embedded (`BaseTest`, random port, seeded users — the default), CI
   (`TEST_ENV=ci`, `config-ci.properties`, `JWT_SECRET` secret), deployed (`API_BASE_URL` +
   `JWT_SECRET`). Note which requirements can only be checked in which environment.
6. **Entry / exit criteria.** Entry: app boots, seed data present, endpoints reachable.
   Exit: P1 100% pass, no open Critical/Major defects, suite registered in `testng.xml`, Allure
   results produced. Make them checkable, not aspirational.
7. **Risks to the test effort itself** — flakiness sources, shared mutable state (`/delete/{email}`
   and `/make-admin/{email}` mutate seeded users), missing endpoints, timing budgets — each with
   a mitigation.
8. **Estimate** effort per area in rough person-hours, and name the deliverables with their paths.

## Output

Write `docs/qc/plans/<feature>-test-plan.md`:

```markdown
# Test Plan — <Feature>

**Version:** 1.0  **Date:** <YYYY-MM-DD>  **Author:** QC Agent
**Analysis:** docs/qc/analysis/<feature>.md

## 1. Scope
### In scope
### Out of scope (and why)

## 2. Approach
| REQ | Level | Technique | Priority | Rationale |
|-----|-------|-----------|----------|-----------|

## 3. Environments
| Env | How to run | Constraints |

## 4. Entry criteria
## 5. Exit criteria
## 6. Risks to the test effort
| Risk | Impact | Mitigation |

## 7. Deliverables
| Artifact | Path | Flow |

## 8. Estimate
| Area | Hours |
```

## Rules

- Every in-scope requirement gets a level, a technique, and a priority. No blanks.
- P1 must be a runnable subset — give the exact `.\mvnw.cmd test -Dtest=...` command.
- Exit criteria must be objectively checkable by flow 6. "Adequate coverage" is not a criterion.
- If the analysis left open questions, list them under an **Assumptions** heading and plan against
  the stated assumption rather than stalling.
