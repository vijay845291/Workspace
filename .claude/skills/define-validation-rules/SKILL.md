---
name: define-validation-rules
description: Build a validation rule library as data (SQL or built-in, severity, stages, source BR, fix hint) that replaces manual data checks. Use after the data model, or when rules must be added or changed.
argument-hint: "[project folder] [area]"
---

# Define validation rules

## Inputs
| Key | Need | Default location |
|---|---|---|
| `prd` | Required | `docs/02-PRD.md` |
| `db_model` | Required: the SQL is written against it | `db/` |
| `e2e`, `legacy_analysis`, `tdd` | Optional: system checks, manual checks, where each rule belongs | `docs/` |
| `validation_rules` (existing) | Optional; if given, this run is a revision | `docs/06-validation-rules.yml` |
| template | Optional | `templates/06-validation-rules.yml` |

**Output:** `validation_rules`.

## Content
- Rules are data. A SQL rule returns the rows that fail.
- Every rule has:
  - an ID `<AREA>-nn`,
  - a severity,
  - the stages it runs in,
  - a source BR/FR,
  - a fix hint.
- The rules cover:
  - required data,
  - keys and duplicates,
  - references between tables,
  - dates and overlaps,
  - year-over-year or run-over-run comparison,
  - consistency across entities,
  - workflow preconditions.

## Done when
- [ ] Every BR is enforced either in code (as the TDD says) or by a rule.
- [ ] Every table and column in the rule SQL has been checked against the DBML.
- [ ] Every manual legacy check is covered, or dropped with a reason.
