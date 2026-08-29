# QC AI Agents

Two complementary agents for the `user-management` service:

1. **`qc-agent`** — runs the full testing lifecycle, seven flows, requirement through report.
2. **`qc-reviewer`** — the review flow: a quality gate over the artifacts the first agent produces.

Neither reviews `src/main` application code — that is `/code-review` / `/security-review`.
`qc-reviewer` reviews the *test assets and QC documents*, not the product.

## Usage

**Whole lifecycle** — delegate to the agent and let it run the flows in order:

> "Use the qc-agent to test the register endpoint end to end"

**A single flow** — invoke the skill directly:

| Command | Flow | Produces |
|---|---|---|
| `/qc-analyze POST /api/v1/auth/register` | 1 · Requirement analysis | `docs/qc/analysis/` |
| `/qc-plan register` | 2 · Test planning | `docs/qc/plans/` |
| `/qc-design register` | 3 · Test case design | `docs/qc/cases/`, `docs/qc/traceability.md` |
| `/qc-data boundary users for register` | 4 · Test data | `testdata/`, `TestDataFactory`, `schemas/` |
| `/qc-automate TC-VAL-001..008` | 5 · Automation | `src/test/java/api/tests/`, `testng.xml` |
| `/qc-run UserManagementApiTest` | 6 · Execution & triage | run results + failure causes |
| `/qc-report cycle summary` | 7 · Defect & summary | `docs/qc/defects/`, `docs/qc/reports/` |

Flows are independent — start anywhere. Each reads the artifacts of the ones before it when they
exist, and says so when they do not.

## Review flow (separate agent)

`qc-reviewer` / `/qc-review` gates the output of any of the seven flows. It auto-detects the
artifact type, **verifies every factual claim against the repo** (re-runs cited tests, checks
`file:line` citations, reconciles summary numbers with `surefire-reports`), checks traceability and
framework conformance, and returns findings by severity with a verdict — `APPROVED` /
`APPROVED WITH CHANGES` / `CHANGES REQUESTED` / `REJECTED`. It writes to `docs/qc/reviews/` and
never edits the artifact under review; fixes are routed back to the originating flow.

| Command | Reviews |
|---|---|
| `/qc-review docs/qc/cases/register-test-cases.md` | one artifact |
| `/qc-review the register cycle` | every artifact from that cycle + cross-artifact consistency |
| `/qc-review the diff` | AI-generated test code in the working tree |

## Files

```text
.claude/
├── agents/
│   ├── qc-agent.md                 orchestrator; runs the seven execution flows
│   └── qc-reviewer.md              the review flow; gates the artifacts qc-agent produces
├── qc/framework-reference.md       shared ground truth — endpoints, conventions, commands
└── skills/
    ├── qc-analyze/SKILL.md         1 · requirement analysis
    ├── qc-plan/SKILL.md            2 · test planning
    ├── qc-design/SKILL.md          3 · test case design
    ├── qc-data/SKILL.md            4 · test data
    ├── qc-automate/SKILL.md        5 · automation
    ├── qc-run/SKILL.md             6 · execution & triage
    ├── qc-report/SKILL.md          7 · defect & summary reporting
    └── qc-review/SKILL.md          review · artifact quality gate
```

Artifacts land in `docs/qc/{analysis,plans,cases,defects,reports,reviews}/`.

## Guarantees built into the prompts

- Never reports a test as passing without having run it and read the output.
- Never weakens or ignores an assertion to turn a run green — a real failure becomes a defect.
- Never edits `src/main` to fix the product; it reports defects instead.
- Never invents expected results — they are derived from code or spec, and marked *observed* when
  they came from the code.
- Every artifact is traceable: requirement → case → test method → defect.
- `qc-reviewer` trusts nothing in an artifact — it re-verifies claims against the repo, so a
  fabricated pass or a quietly weakened test is caught at the gate.

## Maintenance

`framework-reference.md` is the one file to update when the framework changes — new endpoint, new
base-class helper, new suite profile. The seven skills read it rather than restating it, so a single
edit keeps them all correct.
