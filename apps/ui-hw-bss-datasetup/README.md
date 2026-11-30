# ui-hw-bss-datasetup

Angular 20 UI for BSS Data Setup. It calls `api-bs-hw-bss-datasetup` through the dev-server proxy (`proxy.conf.json` → `http://localhost:8080`).

## Run locally

1. Start the API with the local profile (H2 database, demo seed, mock BPL):

   ```
   cd ../api-bs-hw-bss-datasetup
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

2. Start the UI and open http://localhost:4200:

   ```
   npm install
   npm start
   ```

Use the user switcher at the top right to act as a different person. The local API identifies the caller from the `X-User-Id` / `X-User-Role` headers this UI sends; in DCP environments the platform's authentication replaces this.

| User | Role | Can |
|---|---|---|
| J. Doe | Admin | Renewal windows, create setups, edit, complete phases, re-pull, retry, cancel |
| A. Smith, M. Lee | CDM | Create setups, edit, complete phases, approve setups they did not create |
| R. Patel | Business | Edit, complete phases, approve |
| K. Viewer | Viewer | Read only |

## Screens

| Route | Screen |
|---|---|
| `/setups` | Setup list, filters, new setup (only while a renewal window is open) |
| `/setups/:id/overview` | Load summary, open issues, phase history, reconciliation or cancel report |
| `/setups/:id/foundation` | Phase 02: BPL carriers and offering carriers, benefit-type mapping, ZIP availability and upload |
| `/setups/:id/plans` | Phase 03: plans by class, carrier assignment (single and bulk), corrections, renamed names, going-away decisions, base plans |
| `/setups/:id/plan-year` | Phase 04: all 17 configuration tables from one metadata-driven screen; new plan year vs current year; bundle plan upload |
| `/setups/:id/validation` | Run any phase's checks or full validation; stored validation and reconciliation reports |
| `/setups/:id/review` | Preview, comparisons and warnings; approve or return |
| `/setups/:id/history` | Audit trail of the setup |
| `/windows`, `/carriers`, `/active-plans`, `/audit` | Renewal windows, offering carriers, the consumer view of active plans, the full audit log |

## Structure

- `src/app/core`: typed API client (one method per endpoint), models, session and interceptors (identity headers, RFC 7807 problems shown as messages), labels.
- `src/app/shared`: modal, check list, audit table, upload results.
- `src/app/pages`: one standalone component per screen; `pages/setup` holds the setup workspace, with `SetupContext` shared by its tabs (it refreshes while the system loads or activates).
- `src/styles.css`: the design tokens and shared styles.
