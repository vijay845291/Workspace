---
name: write-tdd
description: Write the technical design (architecture, packages, workflow states, transactions and locking, dates and versioning, error handling, every API endpoint, integrations, security, screens, non-functional design, traceability) and a linted OpenAPI 3.1 spec, in the project's document pattern (generic, or a house pattern such as the TriNet TDD). Use before building, or when the design changes.
argument-hint: "[project folder]"
---

# Write the technical design (TDD)

## Inputs
| Key | Need | Default location |
|---|---|---|
| `prd`, `e2e` | Required | `docs/` |
| `db_model` | Required | `db/` |
| `stack`, `integrations` | Required | `project.yml` |
| `tdd` (existing) | Optional; if given, this run is a revision | `docs/05-TDD.md` |
| `doc_style` | Optional: `generic` (default) or a house pattern, e.g. `trinet` | `project.yml` |
| `house_style_examples` | Required when `doc_style` is not generic | `input/reference/team-docs` |
| template | Optional | `templates/05-TDD.md`; for a house pattern `templates/<doc_style>/05-TDD.md` |

**Outputs:** `tdd` (default `docs/05-TDD.md`) and `openapi` (default `docs/api/openapi.yaml`).

## Document pattern
- **generic:** follow `templates/05-TDD.md`.
- **A house pattern** (`doc_style` set):
  1. Read the examples first: section order and names, the columns of every standard table (use cases, APM impact, privacy, software stack, FMEA, …), and how the component and sequence diagrams look.
  2. Follow `templates/<doc_style>/05-TDD.md`. Place the content below inside that outline:
     - architecture and packages → System Components and Development Plan;
     - workflow, transactions, dates and errors → Data Model (processing logic);
     - endpoints → API Endpoint Request/Response Signatures;
     - integrations → DCP Data Object/Service Dependencies and Queues and Topics;
     - traceability → Appendix.
  3. Section numbers may be added when other documents refer to them; keep the template's names and order.
  4. Draw the component diagram and one sequence diagram per main use case in the house style, from a script.
- When the existing TDD is a Word file, edit it in place and keep it clean (no tracked changes), bump the version line, and regenerate its Markdown copy.

## Content
- **Architecture and packages:** follow the layering in the coding standards.
- **Workflow:** the states, transactions and locking.
- **Dates and versioning rules**, in plain wording.
- **Error handling.**
- **Every endpoint**, with its role, purpose and FR/BR.
- **Integrations:**
  - each contract and its failure behaviour (E-nn);
  - an unknown contract is written as an assumption with a question, and the design keeps it behind an interface with a mock.
- **Security and approvals.**
- **Screens**, and the endpoints each screen uses.
- **Non-functional design and deployment.**
- **Traceability table:** every BR/FR → design section → component or endpoint → validation rule.

## Steps
1. Write the TDD and the OpenAPI spec.
2. Lint the spec with `npx -y @redocly/cli@latest lint <openapi>`, and fix every error.

## Done when
- [ ] The traceability table covers every BR and FR.
- [ ] Every E-nn has handling.
- [ ] Every endpoint that a screen uses exists in the OpenAPI.
- [ ] The OpenAPI passes the lint.
- [ ] Every method and path written in the TDD (use cases, permissions, examples) exists in the OpenAPI, or is clearly relative to the stated base path.
- [ ] With a house pattern: every template section is present in order, with the template's table columns; the use-case table names the sequence diagram of each use case.
