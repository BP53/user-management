---
name: qc-run
description: Flow 6 of 7 — test execution and failure triage for the user-management project. Runs Maven/TestNG suites, parses surefire and Allure results, and classifies every failure as a product defect, a test defect, an environment problem, or flakiness with evidence. Use when the user asks to run tests, check if the suite passes, investigate a failing or flaky test, or verify a fix.
---

# QC Flow 6 — Execution & Triage

Read `.claude/qc/framework-reference.md` first.

Goal: a real run, real numbers, and a cause for every failure. Never a guess.

## Choosing the run

| Intent | Command (PowerShell, repo root) |
|---|---|
| Everything | `.\mvnw.cmd test` |
| API suite only | `.\mvnw.cmd test -Dtest=AuthenticationApiTest,UserManagementApiTest,ValidationApiTest,NegativeApiTest` |
| One class | `.\mvnw.cmd test -Dtest=UserManagementApiTest` |
| One method | `.\mvnw.cmd test "-Dtest=UserManagementApiTest#shouldListUsers"` |
| Parallel suite | `.\mvnw.cmd test -Papi-parallel` |
| Against a deployment | set `$env:API_BASE_URL` and `$env:JWT_SECRET`, then run |

Start narrow when investigating a specific failure; run the full suite when confirming a state.
Long runs belong in the background — do not block on a full suite when a class will answer the question.

## Steps

1. **Run it.** Capture the actual output. If the build fails to compile, that is the finding — report
   the compiler error, do not proceed to interpret test results that do not exist.
2. **Read the real numbers** from the Maven summary and `target/surefire-reports/`:
   tests run, failures, errors, skipped, duration. Quote them; do not round or paraphrase.
3. **Triage every failure into exactly one bucket**, with evidence:

   | Bucket | Signal | Goes to |
   |---|---|---|
   | **Product defect** | App returns a status/body that contradicts the contract; reproducible by hand | Flow 7 → `DEF-*` |
   | **Test defect** | Assertion encodes the wrong expectation, bad selector, stale fixture | Fix here (flow 5 conventions) |
   | **Environment** | Port in use, missing `JWT_SECRET`, DB state, app not booted | Fix the environment, re-run |
   | **Flaky** | Passes and fails across identical re-runs | Prove it, then treat as a defect in the test or the app — never as noise |

4. **Prove the bucket.** For a suspected product defect, reproduce the call independently
   (a focused single-method run, or a direct HTTP call against a running app) and show the raw
   response. A stack trace alone is not a diagnosis.
5. **For flakiness**, re-run the single method at least 3 times and report the ratio. Then find the
   shared state — most commonly a test mutating a seeded user (see `qc-data`).
6. **Verify fixes** by re-running the exact failing selector, then the containing class to check for
   collateral damage.
7. **Generate the Allure report** when the user wants a visual artifact:
   `.\mvnw.cmd allure:report` → `target/site/allure-maven-plugin/index.html`.

## Output

Report inline (a file only if the user asks):

```markdown
## Run — <command> — <YYYY-MM-DD>
Tests run: N | Failures: N | Errors: N | Skipped: N | Time: Ns

### Failures
| Test | Bucket | Evidence | Action |
|---|---|---|---|
| Class#method | Product defect | expected 400, got 500; reproduced standalone | DEF-004 raised |

### Still red after this session
<what remains failing and why it was left>
```

## Rules

- **Never report a pass you did not observe.** No inferring results from code inspection.
- **Never make a test pass by weakening it.** If the expectation was right and the app is wrong, the
  test stays red and goes to flow 7. Loosening an assertion to clear a run is falsifying a result.
- Never modify `src/main` to turn a test green — that is fixing the product to fit the test.
- A skipped test is not a passing test. Report skips and their cause separately.
- If you cannot determine a cause, say "cause not established" and list what you ruled out.
