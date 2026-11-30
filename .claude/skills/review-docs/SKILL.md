---
name: review-docs
description: Review a project's documents against each other (brief, legacy analysis, PRD, E2E, data model, TDD, validation rules) for gaps, contradictions, untraced rules, unclear wording and assumptions that are not confirmed. Read-only except for its report.
argument-hint: "[project folder] [documents to include]"
---

# Review documents

## Inputs
| Key | Need | Default location |
|---|---|---|
| Two or more of `brief`, `legacy_analysis`, `prd`, `e2e`, `db_model`, `db_review`, `tdd`, `openapi`, `validation_rules` | Required | `project.yml > paths`, `docs/`, `db/` |
| Standards file | Optional: checks the design against it | `coding-standards.md` |

**Output:** `reviews` (default `docs/review-<date>.md`).

## Checks
1. **Traceability:**
   - every BR and FR appears in the TDD traceability table and is enforced by code or a validation rule;
   - every E-nn has handling;
   - every validation rule names its source.
2. **Consistency:**
   - a term, table, state or rule means the same in every document;
   - no duplicated or renumbered IDs;
   - the data model matches the TDD and the E2E.
3. **Assumptions:**
   - statements that rest on an unanswered question;
   - sample or mock data that contradicts a business rule or the worked example.
4. **Business rules:** anything in the design, rules or examples that contradicts a PRD business rule.
5. **Wording:**
   - undefined abbreviations or private shorthand;
   - vague words ("etc.", "as needed");
   - passive sentences that hide who acts.
6. **Completeness:** template sections left empty without a reason.
   - With a house pattern (`project.yml > doc_style`), compare the E2E and TDD with `templates/<doc_style>/` and the examples: missing or reordered sections, different table columns, diagrams without a lead-in or explained steps.
   - Every method and path named in the documents exists in the OpenAPI.
7. **Design against standards:** TDD choices that contradict the coding standards.

## Report
Write a table of findings with these columns: ID, document, section, problem, why it matters, suggested fix, severity (High/Medium/Low). Put the highest severity first. Do not edit the documents.

## Done when
- [ ] Every finding names the document and section it comes from.
- [ ] The handover gives the counts by severity and the top five findings.
