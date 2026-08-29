---
name: qc-review
description: Review flow — the quality gate for output artifacts produced by AI execution on the user-management service. Reviews a QC requirement analysis, test plan, test case design, test data change, AI-generated REST Assured/TestNG code, execution/triage report, defect report, or test summary. Auto-detects the artifact type, verifies every factual claim against the real repo, checks traceability and framework conformance, and returns findings plus a verdict. Use when the user asks to review, check, gate, sign off, QA, or validate any output of the testing flows. Does not review src/main application code.
---

# Review Flow — QC Artifact Quality Gate

Read `.claude/qc/framework-reference.md` first. It is the standard.

You review **the output of AI execution**, not the product. Test documents and test code are in
scope; `src/main` is not (that is `/code-review` / `/security-review`).

You are a gate, not an author: **do not edit the artifact under review.** Write only your review
report. Findings that require work go back to the originating flow.

## 1. Identify the target and its type

From the path / the user's description, classify it as one of: `analysis` · `plan` · `cases` ·
`data` · `automation` · `run-report` · `defect` · `summary`. If several files were produced in one
cycle, review each and then do the cross-artifact pass (§4).

Get the raw material:

```bash
git status
git diff                       # what the AI changed
git diff --stat src/main       # MUST be empty — flag anything here as a Blocker
```

## 2. Verify every claim against the repo — do not trust the artifact

The artifact was AI-written and may fabricate. Check, don't read.

| Claim in the artifact | How you verify it |
|---|---|
| "`file.java:NN` does X" | `Read` that exact file and line. Missing / wrong line ⇒ finding. |
| "Test X passes" | Re-run it: `.\mvnw.cmd test "-Dtest=Class#method"`. No pass observed ⇒ Blocker. |
| Summary numbers (run/passed/failed) | Re-read `target/surefire-reports/*.txt`. Mismatch ⇒ Blocker. |
| "Requirement REQ-… is covered by TC-…" | `grep` both IDs; open the case; confirm it actually exercises the requirement. |
| "Case TC-… ⇒ `Class#method`" | Open the method. Confirm it matches the case's steps and expected results. |
| Expected result stated as fact | Trace it to the controller/service code or an external spec. Invented ⇒ finding; code-derived but unmarked ⇒ finding. |
| "Registered in the suite" | `grep` the class in `testng.xml` **and** `testng-parallel.xml`. |
| Schema referenced | Confirm the file exists in `src/test/resources/schemas/` and lists the guaranteed fields. |

If a run is needed and cannot be performed, say so — do not assume the result.

## 3. Apply the rubric for the artifact type

### analysis
- [ ] Every requirement is a single falsifiable statement (no "and", no "works correctly")
- [ ] Each cites `file.java:line`, and the citation is real
- [ ] Happy path, every error path, authorisation, validation boundaries, response contract all covered
- [ ] Risk rated with a reason; High items justified
- [ ] Code behaviour that exceeds the request recorded as observation + open question, not as spec
- [ ] Open questions list real ambiguities; assumptions stated, not silently resolved
- [ ] Endpoints the service does not expose are not treated as if they do

### plan
- [ ] Every in-scope requirement has a level, a technique, and a priority — no blanks
- [ ] Out-of-scope list is explicit and reasoned
- [ ] P1 set has an exact runnable `.\mvnw.cmd test -Dtest=…` command, and it runs
- [ ] Exit criteria are objectively checkable (not "adequate coverage")
- [ ] Test-effort risks named with mitigations — shared seeded-user mutation in particular
- [ ] Environments (embedded / ci / deployed) mapped to which requirements need which

### cases
- [ ] Coverage checklist from `qc-design` walked per endpoint; skipped rows have a stated reason
- [ ] Each case is independent — creates its own data, no ordering dependency
- [ ] Steps use concrete data and the seeded-user helpers by name, not "enter valid data"
- [ ] One assertion theme per case
- [ ] Expected results marked *contractual* vs *observed*; nothing invented
- [ ] Traceability: every requirement → ≥1 case; every case → exactly one requirement; orphans flagged
- [ ] IDs continue from the highest existing number, none reused
- [ ] A **Coverage gaps** section exists and is honest (not empty, not hand-waved)

### data
- [ ] No test mutates a seeded `admin`/`standard`/`extra` user without restoring it
- [ ] Generated identities unique under `-Papi-parallel` (via `TestDataFactory.uniqueEmail`)
- [ ] Every asserted response contract has a schema file
- [ ] Fixture changes are additive; renamed/removed keys have all references updated
- [ ] No real secrets, tokens, or production data
- [ ] Fixture JSON parses (a touching test runs clean)

### automation
- [ ] Class is `final`, extends `BaseTest`, in the package matching its category
- [ ] One `@Test` per case; `description` starts with the `TC-…` ID
- [ ] Clients from `authClient()`/`userClient()`; no inline `RequestSpecification`; `ApiEndpoints` constants only
- [ ] Assertion ladder used: `ResponseSpecFactory` → schema → typed semantics → `ApiAssertions`
- [ ] **No weakened assertions** — scan the diff for: `@Ignore`, `enabled = false`, `assertTrue(true)`,
      `anyOf(200, …, 500)` / broadened status checks, `catch (…) {}`, act with no assert, `try`ing a
      failure into a pass. Any of these on a case that should fail ⇒ Blocker; the failure is a defect.
- [ ] `RetryExecutor` only around genuinely environmental flakiness, not real failures
- [ ] New class registered in `testng.xml` (+ `testng-parallel.xml` if parallel-safe)
- [ ] `src/main` untouched
- [ ] The class compiles and the run result matches what the AI claimed

### run-report
- [ ] Numbers quoted verbatim from the Maven summary / `surefire-reports`, and they match a real run
- [ ] Every failure in exactly one bucket (product defect / test defect / environment / flaky) with evidence
- [ ] Product-defect claims reproduced independently, raw response shown — not just a stack trace
- [ ] Flakiness claims backed by a re-run ratio
- [ ] Skips reported separately, never folded into the pass count
- [ ] No test called passing without an observed pass; `src/main` not modified to go green

### defect
- [ ] Reproducible: exact call + raw actual response included
- [ ] Came from an observed failure, not from reasoning alone
- [ ] Severity (product impact) and priority (urgency) both set; any mismatch justified
- [ ] Links to case and requirement; not a duplicate of an existing `DEF-*`
- [ ] Suspected area named as suspicion; no fix applied to `src/main`

### summary
- [ ] Metrics from an actual run this cycle; pass rate over executed tests only
- [ ] Coverage table includes **Not covered** requirements — that is the point of the report
- [ ] Known gaps / risks section present and non-empty
- [ ] Exit criteria table maps to the plan's criteria with evidence
- [ ] Go / No-go follows the criteria even when unwelcome (P1 failures ⇒ No-go)

## 4. Cross-artifact consistency (multi-file cycles)

- Plan covers everything the analysis found; scope in/out matches.
- Cases cover everything the plan put in scope; techniques match what the plan chose.
- Automated tests exist for every case the traceability matrix marks `Automated`.
- Summary numbers reconcile with the run report and `surefire-reports`.
- IDs (`REQ-*`, `TC-*`, `DEF-*`) are consistent and unique across all files.

## 5. Write the review

Severity: **Blocker** (fabrication, weakened test, `src/main` edit, unverifiable pass claim,
missing suite registration) · **Major** (coverage gap in scope, broken traceability, wrong
expected result) · **Minor** (convention deviation, weak wording) · **Nit**.

Verdict:
- `APPROVED` — meets the standard.
- `APPROVED WITH CHANGES` — only Minor/Nit findings; fix on the way in, no re-review.
- `CHANGES REQUESTED` — one or more Major findings; fix and re-review.
- `REJECTED` — any Blocker. State it plainly.

Write `docs/qc/reviews/<artifact>-review-<YYYY-MM-DD>.md`:

```markdown
# Review — <artifact path> — <YYYY-MM-DD>

**Type:** cases   **Verdict:** CHANGES REQUESTED   **Reviewer:** qc-reviewer

## Verification performed
- Ran `AuthenticationApiTest#shouldRejectBlankUsername` → confirmed FAIL (expected 400, got 500)
- Checked `AuthController.java:25` citation → accurate
- `grep REQ-VAL-003` → covered by TC-VAL-012 only

## Findings
| # | Severity | Location | Finding | Standard | Fix |
|---|----------|----------|---------|----------|-----|
| 1 | Blocker | ValidationApiTest.java:88 | status check broadened to `anyOf(400,500)` to pass | qc-automate: never weaken an assertion | revert to `400`; raise the 500 as a defect |
| 2 | Major | cases §TC-VAL-014 | expected result "returns 422" not traceable to code (app has no 422 path) | qc-design: expected results derived, not invented | verify against controller; correct or mark observed |

## Cross-artifact notes
<consistency issues, or "n/a — single artifact">

## What must happen next
<ordered list, each item routed to a flow: "qc-automate: revert finding 1", "qc-report: file the 500 defect">
```

Then summarise inline: verdict, finding count by severity, report path.

## Rules

- Do not edit the artifact. Report and route; the fix belongs to the originating flow.
- Do not review `src/main`. If a finding depends on app behaviour, verify the behaviour by running,
  and describe it — do not critique the application code.
- A claim you could not verify is a finding ("unverifiable"), not a pass.
- One Blocker ⇒ `REJECTED`, regardless of how much else is good.
- Be concrete: line, standard, fix. No vague "consider improving".
