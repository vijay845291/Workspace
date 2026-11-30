---
name: build-ui
description: Build or change a frontend to the project's stack and coding standards - the full application against the real API in the style of the approved mock, or one screen, feature or fix - then build and run it against the backend. Use for any frontend development task.
argument-hint: "[project folder] [task: full build | screen / fix description]"
---

# Build the frontend

## Inputs
| Key | Need | Default location |
|---|---|---|
| `stack.frontend` (framework, version, style, repo_name) | Required | `project.yml` |
| The task | Required: a full build, or the screen, feature or fix | the task or work order |
| `openapi` | Required | `docs/api/openapi.yaml` |
| `tdd` (screens), `e2e` (actions and guards), `prd` (roles) | Required for a full build or a new screen | `docs/` |
| `ui_mock` | Optional: the visual language | `docs/ui-mock/index.html` |
| `frontend` (repo path) | Required for a change; created by a full build | `apps/<repo_name>` |
| A running backend | Required to finish | `project.yml > run.backend` |

## Before you write code
1. Read the coding standards, especially the Angular (or framework) and security sections.
2. Run `node -v` and check that the framework version supports it. If it doesn't, use the newest version that does and say so.
3. **For a change:** read the surrounding code first and follow its structure.

## Full build
- Layering as in the coding standards (N9): page component → feature facade (signals state) → typed API service → `HttpClient` with interceptors; presentational components use inputs and outputs only.
- A typed API client and models from the OpenAPI.
- A dev proxy to the backend.
- An HTTP interceptor for errors and toasts.
- Navigation that depends on the user's role (roles from the PRD).
- Every screen in the TDD.
- Every workflow action in the E2E, with its guards. Destructive and approval actions ask for confirmation.
- The same visual language as the approved mock.

## Rules
- No dummy screens, no hard-coded data where an endpoint exists, and no commented-out code.
- If an endpoint is missing or its shape differs from the OpenAPI, report it as an API gap. Do not invent data.
- Write tests only if `project.yml > testing` asks for them.

## Finish
1. Apply the `check-standards` skill to the changed code and fix every MUST violation.
2. Build (`ng build` or the stack's equivalent) and fix every error.
3. Make sure the backend is running. Never start a second copy on a port that is already in use.
4. Start the dev server in the background and open the screens you touched once, to confirm the data loads.

## Done when
- [ ] The build passes.
- [ ] The touched screens load real data.
- [ ] There are no MUST violations.
- [ ] The handover lists the screens, how to run them, and any API gaps.
