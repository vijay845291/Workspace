---
name: migrate
description: Tech-lead pipeline driver for a migration project - show where the project is, write a work order for the next phase, assign it to the right agent, and record the handover (status, questions, decisions). Use for "/migrate <project>", "next phase", "continue the migration" or "approve phase N".
argument-hint: "<project-name> [approve <phase#> | phase <#>]"
---

# Migrate: the tech lead's pipeline

The agents are generic developers and know nothing about phases or approvals. This skill is the only place that tracks the process. Run it from the main session (the tech lead), not inside an agent.

## Tracking files
These live in the project folder, at the default names or at `project.yml > paths`:
- `STATUS.md`: phases and approvals
- `questions.md`: answered facts and open questions
- `decisions.md`: the decision log

Agents never read these files. When a question is answered or a decision is made, the tech lead writes it into the PRD, E2E, TDD or data model in the same step (asking before changing an approved document), and records in `questions.md` where it now lives. `decisions.md` is history only.

## Pipeline

| # | Phase | Agent | Skill |
|---|---|---|---|
| 1 | Legacy analysis | legacy-analyst | analyze-legacy |
| 2 | PRD | requirements-analyst | write-prd |
| 3 | E2E | requirements-analyst | write-e2e |
| 4 | Data model | solution-architect | design-db |
| 5 | TDD + OpenAPI | solution-architect | write-tdd |
| 6 | Validation rules | solution-architect | define-validation-rules |
| 7 | UI mock | ui-engineer | mock-ui |
| 8 | Backend | backend-engineer | build-backend |
| 9 | Frontend | ui-engineer | build-ui |
| 10 | Verification | qa-verifier (+ doc-reviewer in parallel) | verify-app (+ review-docs) |

## Steps
1. **Find the project folder.** It is the workspace root if that has a `project.yml`; otherwise it is `projects/<name>/`. If there is no project folder, offer `/new-project <name>` and stop.
2. **Read** `project.yml` and the three tracking files.
3. **`approve N`:** set phase N to `approved`, with today's date and the approver the user named (or "user"). Add a log line, then continue.
4. **Show the status** as a short table (phase, status), plus the open blocking questions.
5. **Pick the phase.** Use `phase N` if given; otherwise the first phase that is not `approved` or `skipped`. Stop instead of running it in any of these cases:
   - The phase is `in-review`: say what to review and how to approve or correct it.
   - An earlier phase is not approved: say which one is blocking.
   - The phase is 8 or later and blocking questions are unanswered: list them.
6. **Write the work order** `work-orders/WO-<nn>-<phase>.md` in the project folder, from `templates/work-order.md`. Fill in:
   - the agent and skill;
   - the goal and scope;
   - the inputs, as paths from `project.yml > paths`;
   - the constraints: the standards file and anything else from the documents the agent must respect;
   - the expected outputs;
   - the skill's **Done when** checks.
7. **Set the phase to `in-progress`** and launch the agent with: "Do work order `<path>`. Project folder: `<path>`."
   - Phase 8 or 9 on a large API: once the skeleton exists, split the work by business area into parallel runs of the same agent, one work order each.
   - Phase 10: run qa-verifier and doc-reviewer in parallel.
8. **Check the handover** against the work order's **Done when** list. Send gaps back to the same agent (SendMessage), or list them for the user.
9. **Record the handover:**
   - Append the handover to the work order.
   - Add new questions and assumptions to `questions.md`, with their type.
   - Ask the user about each item under "Decisions needed". Once the user decides, write it into the affected document (PRD, E2E, TDD or data model) and log it in `decisions.md`.
   - Set the phase to `in-review` with its outputs, and add a log line to `STATUS.md`.
10. **Tell the user** what was produced (paths), what to review and the new questions (blocking first), and say: "say `approve phase N` or give corrections".

## Rules
- Never approve a phase for the user.
- Run one phase per call unless the user asks for more.
- A user correction goes back to the same agent as a new work order that references the first one.
