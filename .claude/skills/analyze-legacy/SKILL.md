---
name: analyze-legacy
description: Reverse-engineer a legacy code base and database schema into a legacy analysis - modules, processes, business rules with file:line evidence, data model, integrations, manual steps, risks and questions. Use when starting a migration or when the legacy behaviour must be understood.
argument-hint: "[project folder or module to analyse]"
---

# Analyse legacy

## Inputs
| Key | Need | Default location |
|---|---|---|
| `legacy_code` (`project.yml > legacy.code_path`) | Required, unless a schema is given | — |
| `legacy_schema` (`legacy.schema_source`) | Required, unless code is given | — |
| `brief` | Optional (strongly recommended) | `input/brief.md` |
| `reference` | Optional: process notes, transcripts | `input/reference/` |
| template | Optional | `templates/01-legacy-analysis.md` |

**Output:** `legacy_analysis` (default `docs/01-legacy-analysis.md`). For a large code base, write one file per module group in `docs/01-legacy-analysis/` and a summary in the main file.

## Steps
1. **Map** the code base: build files, entry points, modules, configuration, SQL/DDL, schedulers, UI pages and integration clients. Use Glob and Grep, and read only what you need. Note sizes so the work can be split by module.
2. **Follow each business process** from its entry point to the data it writes.
3. **Extract business rules** from conditions, validations, SQL `WHERE` clauses, stored procedures and configuration. Write each rule in plain wording with `file:line` evidence, and number it LR-nn.
4. **Describe the data model as found:** tables, keys, text foreign keys, duplicated data, and how history, versions and effective dates are kept.
5. **List the integrations:** direction, format, frequency, and whether a contract exists.
6. **List the manual steps** (hand-run SQL, spreadsheets, emails) found in the code, the brief and the reference material.
7. **Note the risks and technical debt**, each with its severity and evidence.

## Rules
- Never modify the legacy code.
- Do not guess business meaning. Mark anything you infer as "inferred" and raise a question about it.

## Done when
- [ ] Every LR-nn has `file:line` evidence, or is marked "inferred" with a question.
- [ ] The inventory counts are filled in: modules, tables, integrations and manual steps.
- [ ] Every question is typed Blocking, Assumption or Nice to know.
