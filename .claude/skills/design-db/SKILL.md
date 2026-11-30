---
name: design-db
description: Design or change a relational data model as DBML - numeric keys, no text foreign keys, flow order - validate it with @dbml/core, export SQL, and record every change in a database review. Use for a first design from the legacy schema or for any later model change.
argument-hint: "[project folder] [change description]"
---

# Design the data model

## Inputs
| Key | Need | Default location |
|---|---|---|
| `prd`, `e2e` | Required for a first design | `docs/` |
| `db_legacy` / `legacy_schema` | Optional (required for a migration) | `db/` |
| `db_model` (existing) | Required for a change | `db/<name>-v<N>.dbml` |
| change description | Required for a change | the task |
| `stack.database.target` | Required for the SQL export | `project.yml` |
| template | Optional | `templates/04-database-review.md` |

**Outputs:**
- `db_model`: the DBML.
- `db_sql`: the generated SQL.
- `db_review`: the review document (default `docs/04-database-review.md`).

## Modelling rules
- Every table has a numeric `id` primary key and audit columns (`created_by`/`at`, `updated_by`/`at`).
- Every foreign key is a numeric id with a `Ref:`. No text foreign keys.
- Every natural key has a unique key. Dated tables have `CHECK end_date >= effective_date`.
- The same concept has the same type everywhere.
- Add a lookup table only where it protects real data; otherwise use a typed column with a check. Explain each choice.
- Write tables and `Ref:` lines in business-flow order with numbered section comments.
- No table groups, no header colours and no diagram images. The user pastes the DBML into dbdiagram.io.

## Steps
1. **First design:**
   1. Convert the legacy schema to a baseline DBML.
   2. Design the target model from the E2E flow.
   3. List the choices that need the user's decision, each with a recommendation.
2. **Change:** explain the options and give your recommendation first. Apply the change only when the task says the user approved it.
3. **Validate** with `@dbml/core`, using a small script in the scratchpad or `npx -y -p @dbml/core@latest node -e ...`. Fix every error.
4. **Export the SQL** for the target database.
5. **Update the review document:**
   - the table map and any table splits;
   - foreign keys, old to new;
   - column changes and new tables;
   - where removed data goes;
   - problems fixed;
   - details to confirm;
   - migration steps.

   A script that compares two DBML files keeps the review accurate.

## Done when
- [ ] The DBML validates, and the SQL is regenerated from it.
- [ ] Every table follows the modelling rules, or the review says why it doesn't.
- [ ] Every change appears in the review document.
