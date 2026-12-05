# BSS Data Setup workspace

Single-project workspace for the BSS yearly benefit-plan data setup. It uses the standard migration toolkit (agents and skills in `.claude/`, templates in `templates/`); the same toolkit lives in `C:\Users\Test\migration-workspace` for other projects. Improve the toolkit there first, then copy it here.

## Read first, every session
1. `project.yml`: stack, run commands and **where every artifact lives** (`paths`).
2. `STATUS.md`: phase status and the next work.
3. `decisions.md`: decisions D-nn. Never reverse one without asking.
4. `questions.md`: answered **facts** (follow them) and open questions.
5. `coding-standards.md`: prerequisite before writing or reviewing any code.

## Project folder
This folder (the workspace root) is the project folder; the project name is `bss`. Agents find every input through `project.yml` (`paths`, `stack`, `standards`), not from the default names in the skills. Requirements and design come only from the PRD, E2E, TDD, data model and its review, the validation rules and the code.

## The team
Seven generic agents (developers) in `.claude/agents/`, each with its skills preloaded; see `C:\Users\Test\migration-workspace\CLAUDE.md > The team`.
- One task: `@agent-backend-engineer <task>`; a written task: `@agent-<name> do work order work-orders/WO-nn.md` (template `templates/work-order.md`); a whole session: `claude --agent <name>`.
- Agents never edit `STATUS.md`, `decisions.md` or `questions.md`; they return a handover. The main session (tech lead) records it: questions to `questions.md`, decisions only after the user makes them, status and log to `STATUS.md`.
- The documents are the single source of truth. When the user answers a question or makes a decision, write it into the PRD, E2E, TDD or data model in the same step (edit the Word files directly, so they stay clean and readable, and bump the version line; keep a tracked-changes copy in `archive/` only when the user wants to review edits in Word; then regenerate `docs/text/`), and note in `questions.md` where it now lives. `decisions.md` is history only.

## Layout

| Path | Contents |
|---|---|
| `input/brief.md` | SME brief summary |
| `input/reference/` | Original material: PRD V2 (PDF), transcript, functionality notes; `team-docs/` holds other projects' PRD/E2E/TDD as house-style examples |
| `docs/source/` | Baseline Word documents: PRD, Complex E2E Solution, TDD (current) and the earlier PRD V3 |
| `docs/text/` | Generated Markdown of the Word files, for reading. Never edit; regenerate with `python -I tools/docx_to_md.py docs/source docs/text` after a Word file changes |
| `docs/` | Working Markdown documents: database review, PRD change notes; `diagrams/` process flow |
| `db/` | Data model v4 (DBML + generated SQL); `legacy/` v29 baseline and workflow-additions SQL |
| `apps/api-bs-hw-bss-datasetup` | Backend (Spring Boot) |
| `apps/ui-hw-bss-datasetup` | Frontend (Angular) |
| `verification/` | Verification reports |
| `work-orders/` | Task cards for agents, with their handovers |
| `archive/` | Superseded material (old diagrams, early mock HTML). Read only when asked |
| `tools/` | Workspace scripts |

## Rules
1. **Approval gates.** Never start a phase until the previous one is `approved` in `STATUS.md`; only the user approves. When the user is discussing or asking, change nothing until they say to apply.
2. **Facts over assumptions.** Follow the answered facts in `questions.md`. Anything else not in the documents is an assumption: log it there with its impact. Mock data uses confirmed facts only.
3. **Traceability.** BR-nn / FR-nn (PRD), P-nn and E-nn (E2E), D-nn, Q-nn and rule IDs link everything, but every document reads on its own (D-35): write the rule, requirement or open item in plain words and put the ID only as a tag at the end, e.g. "… is refused. [FR-02]". Never a bare "(FR-01–03)".
4. **Plain wording.** Define terms once; no private shorthand (write "the first day of the new plan year", not "S").
5. **Data model.** DBML only (`db/`), no diagram images. Numeric `id` keys, numeric foreign keys. Every change is recorded in `docs/BSS Database Review.md` and validated with `@dbml/core`; regenerate the SQL.
6. **Code.** `coding-standards.md` applies to every change; finish with its review checklist or `/check-standards <backend|ui|changes>`. Tests follow `project.yml > testing`.
7. **Word documents** in `docs/source/` are the business baseline. Propose changes as a list; edit them only when asked, then regenerate `docs/text/`.
8. **Status.** Update `STATUS.md` (and the log) when a phase or major piece of work changes state.

## Running locally
- Backend: in `apps/api-bs-hw-bss-datasetup`, set `JAVA_HOME` to `project.yml > run.java_home`, build with `./mvnw -o -q package -DskipTests`, copy `target/*.jar` to `run/app.jar`, and run **from the copy**: `java -jar run/app.jar --spring.profiles.active=local` (port 8080, H2). Builds overwrite `target/*.jar`; a server running from it then breaks (29-Nov-2026 outage).
- Restarting on an existing `target/localdb` fails in Liquibase ("databasechangelog already exists", H2 with DATABASE_TO_LOWER). When the build has no schema change, restart with `--spring.liquibase.enabled=false` to keep the user's data; never move `target/localdb` aside without asking, because it holds the user's setups.
- Frontend: in `apps/ui-hw-bss-datasetup`, `npx ng serve --port 4200` (proxies `/api-bs-hw-bss-datasetup` to 8080).
- Run both in the background; before starting, check the port is free and stop an old copy instead of starting a second one.
- Do not commit: this folder sits inside a git repository rooted at the user's home folder. Ask before any git operation.
