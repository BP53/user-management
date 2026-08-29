---
name: qc-analyze
description: Flow 1 of 7 — requirement analysis for the user-management service. Turns a feature request, endpoint, user story, or existing controller code into numbered testable requirements, risk ratings, ambiguities, and open questions. Use before planning or designing tests, or when the user asks what a feature is supposed to do, what could go wrong, or what is ambiguous about a spec.
---

# QC Flow 1 — Requirement Analysis

Read `.claude/qc/framework-reference.md` first.

Goal: convert an informal ask into requirements that can each be proven true or false by a test.

## Steps

1. **Establish the subject.** Which endpoint(s), page(s), or behaviour(s)? Resolve against
   `api.config.ApiEndpoints` and the controllers in `src/main/java/com/example/management/`.
2. **Read the implementation.** Controller → service → repository → security config. You are reading
   to learn *actual* behaviour, not to critique it. Note specifically:
   - validation annotations and their messages
   - status codes actually returned, including error paths
   - auth requirements (`SecurityConfig`, `@PreAuthorize`, JWT filter)
   - silent transformations (e.g. register lower-cases the username)
3. **Check what already exists** so you do not re-specify covered ground: grep `src/test/java/api/tests`
   and `docs/qc/` for the endpoint.
4. **Write requirements.** One verifiable statement each, `REQ-<AREA>-<NNN>`. Split anything
   containing "and". Cover the happy path, every error path, authorisation, validation boundaries,
   and the response contract (status, shape, headers, time).
5. **Rate risk** per requirement: impact (what breaks for a user) × likelihood (complexity, churn,
   auth involvement). High/Medium/Low, with a one-line reason. Risk drives depth downstream.
6. **Separate spec from reality.** When the code does something the request did not ask for, record
   it as an observation, not a requirement — and raise it as an open question.
7. **List open questions** — anything where a reasonable reader could expect two different behaviours.

## Output

Write `docs/qc/analysis/<feature>.md`:

```markdown
# Requirement Analysis — <Feature>

**Subject:** <endpoints>  **Source:** <story / code / user request>  **Date:** <YYYY-MM-DD>

## Behaviour observed in code
<what the implementation actually does, with file:line references>

## Requirements
| ID | Requirement | Type | Risk | Source |
|----|-------------|------|------|--------|
| REQ-AUTH-001 | <single verifiable statement> | Functional | High | AuthController.java:25 |

Types: Functional | Validation | Security | Contract | Performance | Usability

## Risk notes
<why the High items are High — one line each>

## Already covered
| Requirement | Existing test |
|---|---|

## Open questions
1. <ambiguity> — options: <A> vs <B>; assumed <A> because <reason>

## Out of scope
<what this analysis deliberately excludes>
```

## Rules

- Every requirement must be falsifiable by a single test. "Login works" is not a requirement;
  "POST /login with valid credentials returns 200 and a non-empty JWT" is.
- Cite `file.java:line` for anything derived from code.
- Do not silently resolve an ambiguity. State the assumption in the open-questions list and proceed.
- Never propose changes to `src/main`. Behaviour you dislike is an observation or a defect, not a fix.
