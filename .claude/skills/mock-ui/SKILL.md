---
name: mock-ui
description: Create one self-contained HTML mock of the main working screen, with realistic data, so the look and layout can be approved before the frontend is built.
argument-hint: "[project folder] [screen]"
---

# UI mock

## Inputs
| Key | Need | Default location |
|---|---|---|
| Screen description | Required: the TDD screens section, the PRD or the task | `docs/05-TDD.md` |
| `e2e` | Optional: realistic data and actions | `docs/03-E2E.md` |
| `ui.style` | Optional: palette and tone | `project.yml` |

**Output:** `ui_mock` (default `docs/ui-mock/index.html`).

## Rules
- Build one self-contained file (inline CSS and JS) with one or two screens. It is only for approving the look and layout.
- Use realistic sample data that follows confirmed facts.
- **Default style:**
  - light, neutral and calm;
  - clear hierarchy and readable tables;
  - status chips and an obvious primary action;
  - no dark or high-contrast themes unless asked.

## Done when
- [ ] The file opens in a browser with no errors.
- [ ] It shows the main workflow actions and their states.
