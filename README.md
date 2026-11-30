# BSS Data Setup

Automates the yearly BSS benefit-plan data setup for 5 exchanges and 8 quarters: plans come from BPL, business users map and approve them in a six-phase workflow, and the system validates, activates and reconciles the setup.

## Where to start
| Want to… | Open / run |
|---|---|
| See where the project stands | `STATUS.md` |
| Read the requirements | `docs/source/` (Word) or `docs/text/` (Markdown) |
| See the data model | paste `db/BSS Master Setup v4.dbml` into dbdiagram.io; changes explained in `docs/BSS Database Review.md` |
| Know what was decided | `decisions.md` |
| Answer open questions | `questions.md` (or run `/sme-pack bss` for an SME-ready document) |
| Run the app | see `CLAUDE.md > Running locally` |
| Check code quality | `/check-standards bss backend` or `/check-standards bss ui` |
| Continue the pipeline | `/migrate bss` |

## Commands (Claude Code, in this folder)
`/migrate bss` · `/design-db bss <change>` · `/write-tdd bss` · `/define-validation-rules bss` · `/build-backend bss` · `/build-ui bss` · `/verify-app bss` · `/check-standards bss <backend|ui|changes>` · `/review-docs bss` · `/sme-pack bss`

## Layout
`input/` brief and references · `docs/` documents · `db/` data model · `apps/` backend and frontend · `verification/` reports · `archive/` superseded material · `tools/` scripts · `templates/`, `.claude/` toolkit.
