---
name: write-e2e
description: Write the end-to-end document - phases P-nn with trigger, actor, steps and checks, a state table with guards, exception paths E-nn and a worked example with realistic data - in the project's document pattern (generic, or a house pattern such as the TriNet Complex E2E Solution). Use after the PRD, or when the business process changes.
argument-hint: "[project folder]"
---

# Write the end-to-end process (E2E)

## Inputs
| Key | Need | Default location |
|---|---|---|
| `prd` | Required | `docs/02-PRD.md` |
| `legacy_analysis` | Optional: the current process and its manual steps | `docs/01-legacy-analysis.md` |
| `e2e` (existing) | Optional: if given, this run is a revision | `docs/03-E2E.md` |
| `doc_style` | Optional: `generic` (default) or a house pattern, e.g. `trinet` | `project.yml` |
| `house_style_examples` | Required when `doc_style` is not generic: finished documents of other projects | `input/reference/team-docs` |
| template | Optional | `templates/03-E2E.md`; for a house pattern `templates/<doc_style>/03-E2E-solution.md` |

**Output:** `e2e` (default `docs/03-E2E.md`).

## Document pattern
- **generic:** follow `templates/03-E2E.md`.
- **A house pattern** (`doc_style` set):
  1. Read the examples first, not only the template: section order, the rows of the Overview table, the table columns, how diagrams are introduced and explained, the Resources list. Confluence exports (`.doc`) are MIME files: extract the HTML part and the images; PDFs need a text extractor.
  2. Follow `templates/<doc_style>/03-E2E-solution.md`: keep every section and its name, in order, with the same table columns. A section without content keeps its heading and says why.
  3. Put the process content below (phases, states, exceptions, worked example) where the pattern puts it. For `trinet`, that is sub-sections of Logical Solution, unless the project keeps the process in another document.
  4. Draw the diagrams in the house style the template describes, from a script, so they can be regenerated.
- When the existing E2E is a Word file, edit it in place and keep it clean (no tracked changes), bump the version line, and regenerate its Markdown copy.

## Content
- **Phases P-nn**, each with its trigger, actor, steps, system checks, outputs, business rules (BR-nn), and the phases it can go back to.
- **State table:** every state with its transitions and guards.
- **Exception paths E-nn:** how each failure is detected, what the system does and what the user does.
- **One worked example** with realistic sample data that uses confirmed facts only.

## Done when
- [ ] Every functional requirement in the PRD is reached by some phase.
- [ ] Every state has its transitions and guards.
- [ ] Each manual legacy check is either automated (and named) or kept manual on purpose.
- [ ] The worked example contradicts no business rule in the PRD.
- [ ] With a house pattern: every template section is present in order, with the template's table columns; every diagram has a lead-in and its steps explained; no cell holds a guessed name or ID.
