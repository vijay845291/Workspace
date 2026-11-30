---
name: verify-app
description: Run the backend and frontend and verify every screen, workflow, role and exception path end to end in a headless browser against the PRD and E2E; write a verification report with evidence. Use before release, or to re-check after fixes.
argument-hint: "[project folder] [scope: all | workflow | defect IDs to re-check]"
---

# Verify the application

## Inputs
| Key | Need | Default location |
|---|---|---|
| `backend`, `frontend` and how to run them (`run`) | Required | `project.yml` |
| `e2e`: phases, states, exceptions, worked example | Required | `docs/03-E2E.md` |
| `prd` | Required | `docs/02-PRD.md` |
| `validation_rules`, `openapi` | Optional | `docs/` |
| Scope | Optional: the whole app by default | the task |

**Output:** `verification` (default `verification/report.md`; for a re-check, `verification/report-<date>.md`).

## Steps
1. **Start the apps.** Run the backend with the local profile and the frontend dev server, both in the background, and wait until both respond. If a copy is already running on the port, stop it before starting a new one.
2. **Script the worked example.** Write a browser script in the scratchpad with puppeteer-core and the installed Edge or Chrome. It walks the E2E worked example through every phase, every role, every approval, and each exception path the mock data can trigger.
3. **Check every step.** After each step, compare the screen and the API or database state with the E2E: state, records, audit entries and validation results.
4. **Call every API endpoint** at least once, with one happy path and one error case.
5. **Review the code** against the coding standards' review checklist and MUST rules, and list violations with `file:line`.
6. **Write the report:**
   - the environment and what was run;
   - a table of checks: ID, step, expected, actual, pass/fail, evidence;
   - failures with reproduction steps;
   - coverage of BR and E-nn;
   - the standards findings.

## Rules
- Report results faithfully. Never mark a check passed without evidence.
- Do not change application code. Hand defects to the engineers.

## Done when
- [ ] Every E2E phase and every reachable E-nn has a check row.
- [ ] Every failure has reproduction steps.
- [ ] The report gives pass/fail counts, with defects ordered by severity.
