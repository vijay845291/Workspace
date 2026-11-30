---
name: check-standards
description: Check a backend or frontend repo (or only the current changes) against the coding standards and report MUST/SHOULD violations with file:line. Use before calling any code change done, or when a standards review is asked for.
argument-hint: "[project folder] [backend | ui | changes | <path>]"
---

# Check standards

## Inputs
| Key | Need | Default location |
|---|---|---|
| Standards file (`project.yml > standards`) | Required | `coding-standards.md` at the workspace root |
| What to check: `backend`, `ui`, `changes` or a path | Optional: `changes` by default | the task |
| `backend` / `frontend` repo paths | Required for `backend` / `ui` | `project.yml > paths` |

## Steps
1. **Read the standards file.**
2. **Pick the files:**
   - the whole repo for `backend` or `ui`;
   - for `changes`, the output of `git diff --name-only` plus untracked files;
   - for a path, the files under that path.
3. **Check them.** Grep first; read only the hits and the changed files.
   - **Architecture:**
     - classes outside the package for their role;
     - controllers that use anything but service interfaces;
     - services that use repositories, `JdbcTemplate` or `EntityManager` instead of a DAO;
     - repositories called from anywhere except `*DaoImpl`;
     - DAOs without an interface, or with `@Transactional` or business decisions;
     - services without an interface;
     - SQL outside repositories, except any exception the standards state;
     - package cycles;
     - integrations used without their interface.

     If the repo has an architecture test, run the build and report its failures too.
   - **Java:**
     - field `@Autowired`;
     - `@Data` on entities;
     - `@Value` outside configuration;
     - `@Transactional` on controllers or repositories;
     - `System.out`;
     - `catch` blocks that swallow errors;
     - string-built SQL;
     - `java.util.Date`;
     - `Optional` parameters or fields;
     - TODO, FIXME and commented-out code.
   - **Angular / TypeScript:**
     - `any`;
     - `HttpClient` or API services used in components instead of a facade (N9);
     - missing `OnPush`;
     - subscriptions without `takeUntilDestroyed`;
     - effects that write signals they read.
   - **Data:**
     - schema changes outside migrations;
     - text foreign keys in new tables.
   - **The standards' review checklist**, for the changed code.
4. **Report** a table with the columns: rule ID, MUST/SHOULD, `file:line`, problem, fix. List MUST rows first. If there are no violations, say so plainly.
5. **Fix** only when the task says so, or when this check is part of a build task. In that case, fix every MUST violation and run the check again.
