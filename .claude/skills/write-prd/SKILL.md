---
name: write-prd
description: Write or revise a PRD - goals with measurable targets, scope, roles, functional requirements FR-nn, business rules BR-nn with sources, glossary, future scope and open items. Use when requirements must be written down or changed.
argument-hint: "[project folder] [revision notes]"
---

# Write the PRD

## Inputs
| Key | Need | Default location |
|---|---|---|
| `brief` | Required | `input/brief.md` |
| `legacy_analysis` | Optional (required for a migration) | `docs/01-legacy-analysis.md` |
| `reference` | Optional | `input/reference/` |
| `prd` (existing) | Optional; if given, this run is a revision | `docs/02-PRD.md` |
| template | Optional | `templates/02-PRD.md` |

**Output:** `prd` (default `docs/02-PRD.md`).

## Content
- **Goals** with measurable targets taken from the brief.
- **Scope** in and out; the roles and what each role may do.
- **Functional requirements FR-nn and business rules BR-nn.** Each one names its source: the brief, a legacy rule LR-nn, or an answered question. List any legacy rule the brief says to drop as dropped, with the reason.
- **Glossary** that defines every domain term once.
- **Future scope** the design must leave room for, kept apart from the scope.
- **Open items OI-nn** for everything undecided.

## Rules
- Never invent a business rule. Where the brief and the legacy disagree, or something is missing, raise a question with your assumption and its impact.
- **Revision:** update the document in place, keep every ID, and add a row to the version table.

## Done when
- [ ] Every FR and BR names its source.
- [ ] Every domain term used is in the glossary.
- [ ] Future scope is kept apart from the scope.
- [ ] No rule rests silently on an unanswered question.
