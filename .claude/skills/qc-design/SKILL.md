---
name: qc-design
description: Flow 3 of 7 — test case design for the user-management service. Turns requirements into numbered TC-* cases with preconditions, steps, test data, and expected results, using boundary/equivalence/decision-table/state-transition techniques, plus a requirement traceability matrix. Use when the user asks for test cases, test scenarios, coverage for an endpoint, or negative/edge cases.
---

# QC Flow 3 — Test Case Design

Read `.claude/qc/framework-reference.md` first, plus the analysis and plan for the feature if they
exist. If neither exists, derive requirements inline and state that you did.

Goal: a set of cases specific enough that flow 5 can mechanically translate each one into a
`@Test` method, and a reviewer can tell coverage from gaps at a glance.

## Coverage checklist — work through every row for each endpoint

| Dimension | What to cover |
|---|---|
| Happy path | Valid request, correct role, expected 2xx and body contract |
| Equivalence | One representative per valid and invalid class |
| Boundaries | Empty, 1 char, max length, max+1, whitespace-only, unicode, very long |
| Nulls / missing | Each required field absent, then null, then `""` |
| Type violations | Number where string expected, array where object expected, malformed JSON |
| Auth — none | No `Authorization` header |
| Auth — bad | Malformed, expired, wrong-signature, and other-user's token |
| Auth — wrong role | `standard` user hitting an admin-only endpoint → 403 |
| State transitions | login → act → logout → act again (token after logout) |
| Idempotence / repeat | Same call twice: duplicate register, double delete, re-promote an admin |
| Not found | Path param for an entity that does not exist |
| Contract | Status, JSON schema, `Content-Type`, response time budget |
| Injection-ish input | SQL/HTML/script strings in text fields — expect safe handling, not 500 |
| Concurrency | Only where the plan flags it |

Skip a row only with a stated reason (e.g. "no admin-only variant of this endpoint").

## Steps

1. Read existing cases in `docs/qc/cases/` and existing `@Test` methods in `src/test/java/api/tests/`
   so you extend rather than duplicate. Continue ID numbering from the highest existing `TC-<AREA>-NNN`.
2. For each requirement, walk the checklist and derive cases. Name the technique used.
3. Write each case so it is **independent** — it creates what it needs and does not depend on
   another case having run first.
4. Mark expected results as **contractual** (the API promises this) or **observed** (this is what the
   code currently does, correctness unconfirmed). Observed results that look wrong become open
   questions for flow 7, not silently accepted expectations.
5. Build the traceability matrix: every requirement maps to ≥1 case; every case maps to exactly one
   requirement. Flag both orphan cases and uncovered requirements.

## Output

Write `docs/qc/cases/<feature>-test-cases.md`:

```markdown
# Test Cases — <Feature>

**Plan:** docs/qc/plans/<feature>-test-plan.md  **Date:** <YYYY-MM-DD>

## TC-AUTH-001 — <short title>
| | |
|---|---|
| Requirement | REQ-AUTH-001 |
| Priority | P1 |
| Type | Positive / Negative / Boundary / Security / Contract |
| Technique | Boundary value analysis |
| Level | API (api.tests.auth) |

**Preconditions:** seeded `standard` user exists
**Test data:** `seededUsername("standard")` / `seededPassword("standard")`
**Steps:**
1. POST /login with the valid credential pair
**Expected:**
- 200 OK *(contractual)*
- body matches `schemas/auth-response.schema.json` *(contractual)*
- `user.name` equals the seeded display name *(contractual)*
- response time ≤ `api.max.response.time.ms` *(contractual)*

---
```

Then update `docs/qc/traceability.md`:

```markdown
| Requirement | Cases | Automated test | Status |
|---|---|---|---|
| REQ-AUTH-001 | TC-AUTH-001 | AuthenticationApiTest#shouldLoginWithValidCredentials | Automated |
```

Status ∈ `Automated` | `Designed` | `Manual only` | `Not covered`.

## Rules

- Steps state concrete data, not "enter valid data". Reference the seeded-user helpers by name.
- One assertion theme per case. If a case needs "and also check X", that is a second case.
- Never design a case whose expected result you invented — derive it from the code or the spec, and
  mark it *observed* when it came from the code.
- Finish with an explicit **Coverage gaps** section listing what you chose not to cover and why.
