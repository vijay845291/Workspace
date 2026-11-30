# Work order WO-<nn>: <short title>

Give this to an agent ("@agent-backend-engineer do work order work-orders/WO-03.md"), or let `/migrate` write it.
Fill only what applies; the agent finds the rest in `project.yml` and asks for anything required that is missing.

| Field | Value |
|---|---|
| Agent | legacy-analyst / requirements-analyst / solution-architect / backend-engineer / ui-engineer / qa-verifier / doc-reviewer |
| Skill | the skill to apply, e.g. `build-backend` |
| Project folder | <path> |
| Requested by / date | <name>, <date> |

## Goal
<One or two sentences: what "done" looks like for the user.>

## Scope
- In: <features, endpoints, screens, sections, tables>
- Out: <what must not be touched>

## Inputs
| Key | Path or text | Notes |
|---|---|---|
| e.g. `prd` | docs/02-PRD.md | approved v1.2 |

## Constraints
- Standards: <coding-standards.md, or another file>
- Must follow: <decision log, answered facts, other rules>
- Other: <deadline, version, no new dependencies, ...>

## Expected outputs
- <path> - <what>

## Done when
- [ ] <check 1>
- [ ] <check 2>

## Handover
<The agent appends its handover here, or returns it in its reply.>
