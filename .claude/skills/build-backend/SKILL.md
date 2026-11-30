---
name: build-backend
description: Build or change a backend service to the project's stack and coding standards - a full API from a design, or one feature, endpoint, fix or refactor in an existing repo - then build, start and smoke-test it. Use for any backend development task.
argument-hint: "[project folder] [task: full build | feature / fix description]"
---

# Build the backend

## Inputs
| Key | Need | Default location |
|---|---|---|
| `stack.backend` (language, framework, build, package, repo_name) | Required | `project.yml` |
| The task | Required: a full build, or the feature/fix to make | the task or work order |
| `openapi` or `tdd` | Required for a full build or a new endpoint | `docs/api/openapi.yaml`, `docs/05-TDD.md` |
| `db_model` | Required for a full build or a schema change | `db/` |
| `validation_rules`, `prd` (business rules) | Optional | `docs/` |
| `backend` (repo path) | Required for a change; created by a full build | `apps/<repo_name>` |
| `testing`, `run`, `integrations` | Optional | `project.yml` |

## Before you write code
1. Read the coding standards. Every MUST rule applies.
2. Check the toolchain: for example `java -version` and the build wrapper. If a JDK or SDK is missing, ask for its path; never install system software without asking.
3. **For a change:** read the code around it first, and follow the repo's existing structure and conventions.

## Full build
1. **Skeleton** for the stack, with the build wrapper and these profiles:
   - `local`: an in-memory or file database in the target database's compatibility mode;
   - one profile for the target database.
2. **Schema** as migrations (Liquibase or Flyway) generated from the approved model.
3. **A small demo seed** that uses confirmed facts only.
4. **Layering as in the coding standards (A1, A2):**
   - controller → service interface → `*ServiceImpl` → DAO interface → `*DaoImpl` → repository;
   - one DAO per aggregate; only DAOs call repositories; all SQL in repositories;
   - `@Transactional` on service methods only;
   - DTOs as records; Lombok for entities and configuration.
5. **Everything the design specifies:**
   - every endpoint in the OpenAPI;
   - every BR, where the TDD places it;
   - workflow states and guards;
   - locking;
   - the audit log;
   - the validation engine, loading rules from the rule file.
6. **Integrations** behind an interface, each with a mock implementation driven by fixture files and switchable by configuration. Fixtures follow confirmed facts.
7. **Errors and configuration:** consistent error responses, and configuration in typed `@ConfigurationProperties`.
8. **Repo tooling:** add the ArchUnit rules for the whole call chain (controllers → services only; services → DAOs, never repositories; repositories called only from `dao.impl`; no cycles) and the formatter from the coding standards.
9. **A large API:** build in business-area slices, one after another, after the shared skeleton, configuration and schema exist.

## Feature, fix or refactor
1. Follow the same layering. A new data need gets a DAO method (and a repository query if needed); a service never calls a repository directly.
2. Change only what the task needs. Keep URLs and JSON shapes unless the task changes them, and say so if it does.
3. A schema change goes in a new migration; never edit an applied one.
4. Update fixtures, rules and seed data that the change makes wrong.

## Finish
1. Apply the `check-standards` skill to the changed code and fix every MUST violation.
2. Build with the wrapper (including the architecture test and formatter check, if the repo has them).
3. Start the service with the local profile in the background. Never start a second copy on the same port; stop the old one first.
4. Call the health endpoint and the endpoints you touched, with one happy path and one error case each.
5. Write tests only if `project.yml > testing` asks for them.
6. Do not stop to ask about small choices. Follow the design, and list minor choices in the handover. Stop and ask only when a gap in the design changes behaviour.

## Done when
- [ ] The build passes.
- [ ] The service starts, and the touched endpoints answer as designed.
- [ ] There are no MUST violations in the changed code.
- [ ] The handover gives how to run it, endpoint coverage against the OpenAPI, and anything not built with the reason.
