---
name: qc-report
description: Flow 7 of 7 — defect reporting and test summary for the user-management project. Writes reproducible DEF-* defect reports with severity and priority, and test summary reports with pass rates, coverage against the traceability matrix, and a release recommendation. Use when the user asks to log a bug, write a defect report, summarise a test cycle, or judge release readiness.
---

# QC Flow 7 — Defect & Summary Reporting

Read `.claude/qc/framework-reference.md` first, plus `docs/qc/traceability.md` and the relevant
case file when reporting coverage.

This flow has two outputs. Pick the one asked for, or both at the end of a cycle.

---

## A. Defect report

Raise one per distinct root cause — not one per failing test. Three tests failing on the same
missing validation is one defect listing three tests.

**Only report what flow 6 confirmed as a product defect.** A test defect gets fixed, not filed.

### Severity — impact on the product

| | |
|---|---|
| **Critical** | Auth bypass, data loss, endpoint unusable, privilege escalation |
| **Major** | Documented behaviour wrong, wrong status code on a main path, 500 on valid input |
| **Minor** | Wrong error message, missing header, cosmetic contract deviation |
| **Trivial** | Wording, formatting |

### Priority — urgency to fix

`P1` blocks the release · `P2` next sprint · `P3` backlog.
Severity and priority are independent — state both, and justify a mismatch.

### Output — `docs/qc/defects/DEF-<NNN>-<slug>.md`

```markdown
# DEF-007 — POST /api/v1/auth/register returns 500 for a blank username

| | |
|---|---|
| Severity | Major |
| Priority | P1 |
| Status | Open |
| Found in | AuthenticationApiTest#shouldRejectBlankUsername |
| Case | TC-VAL-012 |
| Requirement | REQ-VAL-003 |
| Environment | Embedded (BaseTest, random port), commit <sha> |
| Date | <YYYY-MM-DD> |

## Steps to reproduce
1. POST /api/v1/auth/register with `{"username": "", "password": "pass", "name": "X"}`

## Expected
400 Bad Request with a validation message *(REQ-VAL-003)*

## Actual
500 Internal Server Error

​```
<raw response body / stack trace excerpt>
​```

## Evidence
<the actual run output, reproduced independently>

## Impact
<what a real user or consumer hits>

## Suspected area
`AuthController.java:25` — `@Valid` present but the service dereferences before the constraint fires.
*(Suspicion only — locating is not fixing.)*
```

### Defect rules

- Reproducible or it is not a defect. Include the exact call and the raw response.
- Never file a defect from reasoning alone — it must come from an observed failure.
- Do not propose or apply a fix to `src/main`. Name the suspected area and stop.
- Check `docs/qc/defects/` for an existing report before raising a duplicate.

---

## B. Test summary report

### Output — `docs/qc/reports/<YYYY-MM-DD>-test-summary.md`

```markdown
# Test Summary — <scope>

**Date:** <YYYY-MM-DD>  **Suite:** <command>  **Environment:** <embedded | ci | deployed>

## Result
| Metric | Value |
|---|---|
| Tests run | |
| Passed | |
| Failed | |
| Skipped | |
| Pass rate | % |
| Duration | |

## Coverage against requirements
| Requirement | Cases | Automated | Result |
|---|---|---|---|

Requirements with no case at all are listed here as **Not covered** — this section is the point
of the report.

## Defects raised this cycle
| ID | Severity | Priority | Title | Status |

## Known gaps and risks
<untested areas, endpoints the service does not expose, manual-only checks, flaky tests>

## Exit criteria
| Criterion (from the test plan) | Met? | Evidence |

## Recommendation
**Go / No-go**, with the reason tied to exit criteria and open Critical/Major defects.
```

### Summary rules

- Numbers come from an actual flow-6 run. If no run happened this session, say so and do not fill
  the table from memory.
- Pass rate is over tests **executed**; skipped tests are reported separately, never counted as passes.
- The gaps section is mandatory and must not be empty — if coverage really is complete for the
  scope, say what is outside the scope instead.
- A recommendation must follow the criteria even when the answer is unwelcome. If P1 cases fail,
  it is No-go regardless of how small the fix looks.
