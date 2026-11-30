# Work order WO-02: Frontend layering (facades) and Angular standards

| Field | Value |
|---|---|
| Agent | ui-engineer |
| Skill | build-ui (refactor), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 27-Nov-2026 |

## Goal
The Angular app follows coding standards N9: **page (smart) component → feature facade (signals state, workflow guards) → typed API service → `HttpClient` with interceptors**; presentational components use inputs and outputs only. Every other Angular MUST rule (N1–N7) holds. Screens look and behave exactly as before.

## Scope
- In:
  - one facade per feature area (for example setups, setup detail and phases, foundation, plans, configuration, validation, rules, renewal windows, history), holding state as signals and the workflow guards;
  - components stop injecting API services or `HttpClient`; pages talk to their facade;
  - split components that mix data loading and rendering into page + presentational where it removes real complexity;
  - fix the other Angular MUST findings: `any`, missing `OnPush`, subscriptions without `takeUntilDestroyed`, effects writing signals they read, missing typed models.
- Out:
  - backend code, API contracts, visual design (keep the approved light, calm look), new features.

## Inputs
| Key | Path | Notes |
|---|---|---|
| `frontend` | `apps/ui-hw-bss-datasetup` | Angular 20, standalone, signals |
| standards | `coding-standards.md` | section 5 (N1–N9), section 10 checklist |
| `tdd` | `docs/text/BSS Data Setup - Technical Design Document (TDD).md` §10 | screens and actions; read only |
| `run` | `project.yml > run` | `npx ng serve --port 4200` (proxies `/v1` to 8080) |

## Constraints
- No dummy code, no commented-out code, no unit tests (`project.yml > testing`).
- Do not change the backend. The backend-engineer is refactoring it at the same time (WO-01) and will leave it running on port 8080; do not start, stop or restart the backend.
- Do not commit; this folder sits inside a git repo at the user's home folder.

## Expected outputs
- Facades (e.g. `*.facade.ts`) per feature; updated components; a short list of what moved where.

## Done when
- [ ] No component (`*.component.ts`) injects an API service or `HttpClient`; only facades use API services (N9).
- [ ] `check-standards ui` reports no MUST violations.
- [ ] `npx ng build` succeeds with no errors.
- [ ] If the backend answers on 8080: the dev server runs on 4200 and the main screens load real data (setup list, a setup page with its phases, plans, foundation, validation). If the backend is not reachable, say so; do not fake it.
- [ ] Handover lists every facade, the components it serves, patterns used, and anything left.

## Handover
Done:              The UI now follows N9: page → feature facade (signals state, workflow guards) → typed API service (one per backend area) → HttpClient with interceptors. 13 facades and 10 API services replace the single `Api` class and `SetupContext`. Every component is OnPush, there is no `any`, every subscription goes through `takeUntilDestroyed`, destructive and approval actions ask for confirmation (N7), and loading state comes from an interceptor (N4). `ng build` passes; every screen loads real data from the backend on 8080.

Outputs (all under `apps/ui-hw-bss-datasetup/src/app/`):
  core/api/*.api.ts - typed API services: SetupRequestApi, SetupPlanApi, BenefitTypeApi, CarrierApi, ConfigurationApi, ValidationApi, RuleApi, AuditApi, RenewalWindowApi, ActivePlanApi; core/api/http.ts holds the shared URL and parameter helpers. Replaces core/api.ts (deleted).
  core/calls.ts - the single subscribe helper the facades use (takeUntilDestroyed; errors are already shown by problemInterceptor).
  core/http-context.ts, core/loading.ts, core/interceptors.ts - SILENT and BACKGROUND request flags, the new loadingInterceptor and the Loading signal.
  shared/confirm.ts - Confirmations service and <app-confirm> host for N7.
  Facades and the components they serve:
    pages/setup/setup.facade.ts   SetupFacade (replaces SetupContext): open setup, polling, guards (canRePull, canRetry, canCancel, canApprove, isCreator, completablePhase, editable, readOnlyReason), phase steps; actions complete phase, re-pull, retry, cancel, approve, return, resolve issue. Serves SetupShell, Overview, Review and every tab facade.
    pages/setup/overview.facade.ts      OverviewFacade - Overview (includes an adapter from audit entry to phase-history line)
    pages/setup/foundation.facade.ts    FoundationFacade - Foundation
    pages/setup/plan-mapping.facade.ts  PlanMappingFacade - PlanMapping, GoingAwayPanel, BaseMappingTable
    pages/setup/plan-year.facade.ts     PlanYearFacade - PlanYear
    pages/setup/validation.facade.ts    ValidationFacade - Validation, RunHistory
    pages/setup/review.facade.ts        ReviewFacade - Review (approve and return stay on SetupFacade)
    pages/audit.facade.ts               AuditFacade - AuditLog and the setup History tab
    pages/setup-list.facade.ts          SetupListFacade - SetupList
    pages/windows.facade.ts             WindowsFacade - Windows
    pages/carriers.facade.ts            CarriersFacade - Carriers
    pages/active-plans.facade.ts        ActivePlansFacade - ActivePlans
    pages/rules.facade.ts               RulesFacade - Rules
  New presentational components (inputs and outputs only): pages/setup/phase-tracker.ts, going-away-panel.ts, base-mapping-table.ts, run-history.ts. Small view helpers: pages/setup/setup-tabs.ts (moved out of setup-shell.ts), pages/setup/validation-labels.ts.
  Patterns used: Facade per feature, Adapter (audit entry to history line; API model to report tally), Interceptor chain (identity → loading → problem), smart/presentational split, signals with computed guards, Map lookups instead of repeated list scans.

How to check:
  Build: in apps/ui-hw-bss-datasetup, `npx ng build` (passed: no errors, no warnings).
  Dev server: started with `npx ng serve --port 4200` in the background from apps/ui-hw-bss-datasetup, output in apps/ui-hw-bss-datasetup/ng-serve.log. It is still running. Open http://localhost:4200/setups.
  Browser check (headless Chrome via puppeteer-core): `node C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\ui-check\check.js 1` and `node C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\ui-check\detail.js` (a temporary folder). Results against setup #1 (MAPPING, Phase 02): setup list 1 row; plans 22 rows (15 plans + 7 base mappings); foundation 9 rows; plan-year (cohorts) 1 row; validation 1 stored run, 9 checks; review 10 rows; history 11; windows 9; carriers 5; active plans 8; rules 69; audit 11. No console errors, page errors or failed API calls. As Admin, Re-pull BPL opens the confirmation and Cancel closes it. As Viewer, Foundation shows the read-only notice and no edit buttons.
  Standards check (check-standards ui, whole repo): grep found no `any`/`$any`, no HttpClient outside core/api (it is only registered in app.config.ts), no API service injected outside a *.facade.ts, no component without OnPush, one `.subscribe` (in core/calls.ts, behind takeUntilDestroyed), and every effect writes only inside `untracked`. No MUST violations.

Not done:
  Models are not checked against an OpenAPI file: docs/api/openapi.yaml does not exist and project.yml has no `openapi` path (N5: "models typed from the OpenAPI").
  Modal accessibility (focus moved into the dialog, Escape to close, focus returned after closing) was not added. It was missing before this work order and is outside its scope.
  Section 9 tooling (angular-eslint, a Prettier check) is not set up in the UI repo.

Assumptions:
  A1 These actions now ask for confirmation (N7): Re-pull BPL, Approve setup, Approve rule, Retire rule, Delete or End a configuration row, Delete or End availability, Remove a manual going-away plan. Not confirmed, because they are reversible or already have a reason dialog: Complete phase, Confirm going-away, Retry, Return, Cancel setup. Impact if wrong: add or remove calls to `confirmations.ask(...)`.
  A2 N4 is met with a 2 px accent loading bar under the header, fed by loadingInterceptor. Status polling is marked BACKGROUND so it does not flash the bar. This is the only visible change. Impact if wrong: remove the bar from app.ts; the interceptor stays.
  A3 Upload inputs are cleared as soon as a file is picked, not after the response. The result table is unchanged.
  A4 API methods that no screen used were dropped (checks, validation-report, going-away list, create benefit type). They can be added back when a screen needs them.

Questions:
  [Nice to know] Tech-lead note says the dev proxy maps `/v1`. proxy.conf.json actually maps `/api-bs-hw-bss-datasetup` to http://localhost:8080. It works; only the note is out of date.
  [Nice to know] TDD 8.2 is behind the backend the UI calls (all of these calls succeed): /setup-requests/{id}/base-mappings (TDD #14 says /base-plan-mappings), /setup-requests/{id}/bpl-carriers (TDD #13 says /bpl-carriers?setupRequestId=), PUT /validation-rules/{id} (TDD #21 says PATCH), and endpoints not listed in TDD 8.2: /config-resources, /validation-rules/test, /validation-rules/{id}/versions, /setup-requests/{id}/issues/resolve, /setup-requests/{id}/phase-history, /setup-requests/{id}/plans/{code}/new-name. This is a document gap, not a UI change.

Next:
  backend-engineer or tech lead: write docs/api/openapi.yaml from the running backend and bring TDD 8.2 in line with it. Then ui-engineer checks core/models.ts against it.
  ui-engineer: accessibility of the Modal (focus trap, Escape, focus return) and angular-eslint/Prettier setup, if the user wants them.
