---
name: sme-pack
description: Turn open questions and assumptions into one clear document for the SME (subject-matter expert) to answer, or record the SME's answers back where the project keeps its questions. Use whenever questions pile up or before building code.
argument-hint: "[project folder] [record]"
---

# SME pack

## Inputs
| Key | Need | Default location |
|---|---|---|
| Open questions | Required: from the task, agent handovers, or the project's question file (`paths.questions`) | `questions.md` |
| The documents that raised them | Optional: for context | `docs/` |
| The SME's answers | Required for `record` | the task |

## Create the pack (default)
1. Write `docs/sme-pack-<date>.md`:
   - **Intro:** three lines covering the project, why we are asking, and the answer-by date.
   - **Order:** Blocking first, then Assumptions to confirm, then Nice to know.
   - **For each question**, in business wording:
     - short context;
     - our current assumption;
     - what changes if it is wrong;
     - answer options where possible (yes/no or A/B).
   - **Data questions** get a small example with sample data, for example how codes or dates behave over time.
2. Offer to publish it as a private page, or to export it as Word if asked.

## Record answers (`record`)
This is the one task in which this skill writes to the question file:
1. Write each answer into the question file, with the answer, who gave it and the date.
2. List any answer that settles a design choice as a decision to record (or record it, if the task says so).
3. List every document, model or mock-data file that the answers make wrong. Do not change approved documents unless the task says so.
