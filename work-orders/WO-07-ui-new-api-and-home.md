# Work order WO-07: UI on the new API, the home page and the read-only screens

| Field | Value |
|---|---|
| Agent | ui-engineer |
| Skill | build-ui (feature + refactor), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 28-Nov-2026 |

## Goal
1. **Move every screen to the new API.** The backend now serves only the approved contract (`docs/api/openapi.yaml`, 42 operations), and the old endpoints are gone, so today's UI breaks wherever it calls a removed path.
2. **Build the approved home page and read-only screens** exactly as in the mock the user approved: `docs/ui-mock/live-offering.html`. Open it in a browser and copy its look, layout and behaviour. The mock's data is invented; the real screens use the API.

## Inputs
| Key | Path |
|---|---|
| Contract | `docs/api/openapi.yaml` (authoritative), review in `docs/api/API design.md` (section 8.1: every UI method → new operation) |
| Old → new path map and field renames | `work-orders/WO-06-api-implementation.md`, "Handover" (setup reads need `include=`; plans `planCode` → `code`, `renamedTo` → `newName`; carriers `names` → `nameHistory` with `include=nameHistory`; transitions; reports; uploads; counts) |
| Approved mock | `docs/ui-mock/live-offering.html` |
| Requirements | PRD FR-46 / AC-56 and TDD section 10 (screens), in `docs/text/` |
| Frontend | `apps/ui-hw-bss-datasetup` (Angular 20, facades per N9) |

## Scope
**A. API migration (all screens)**
- Rewrite `core/api/*.api.ts` to the new operations and update `core/models.ts` to the contract's schemas, keeping strict types.
- Workflow buttons call `transitions`.
- Reports and checks come from `reports/{kind}`.
- Uploads go through `POST /v1/uploads?target=`.
- The plan-year setup uses `config-resources?…&counts=true` (one call instead of 17).
- Every existing screen works again: setup list and page, all phase tabs, carriers, windows, rule library, audit, validation.

**B. Home page, which becomes the app's start route**
- **Title:** "Welcome to BSS Data Setup".
- **Area tiles,** each with an icon, a title, a description and an optional one-line stat. No sub-links on the tiles. The tiles: Setups, Renewal windows, Plans, Carriers, Rules and configs, Offering overview, Validation rule library, Audit log.
- **Summary panel on the right** for the plan year in effect: quarters live, live plans, setups in progress, windows open, last activation. Use real data from `/v1/offerings`, `/v1/setup-requests` and `/v1/renewal-windows`.
- **"For internal use only"** orange corner, as in the mock.
- Keep the existing top navigation only if it does not crowd the page. The mock has none; Home is reached through the brand and breadcrumbs. Choose the cleaner one and say which.

**C. Plans page (read only)**
- **Scope bar:** Exchange, Quarter, Plan year, and one **Plan** picker (type-ahead) that narrows every tab. Also the quarter's status chip and a "Read only" marker.
- **Tabs with counts:**
  - Full plans;
  - Bundle plans;
  - Default plans (life and disability defaults of the bundles);
  - Base to regional plan mappings.
- **Column-header filters:** a funnel per filterable column, "contains" for text columns, a checkbox list (multi-select, select all, clear, search when long) for value columns. The funnel is filled when active; a "Clear filters" link sits above the table. Sort arrows on headers, paging "1 – 10 (of N)".
- **A quarter that is not LIVE** shows the "setup in progress" or "no plan year" message and no data (BR-06).

**D. Rules and configs page (read only).** Same scope bar without the plan picker. Tabs: Rule sets, Rule flags and configs, Carrier rules, NAICS defaults. Same header filters.

**E. Offering overview.** Plan-year picker, and one tile per exchange and quarter from `/v1/offerings`: Live, Setup in progress or Not set up, plan-year dates, counts. A Live tile opens Plans for that quarter.

**Build once.** The header filter popover, the scope bar and the tabbed read-only table are shared components used by Plans and Rules (and reusable by other screens later), not copies.

## Constraints
- Coding standards N1–N9: page → facade → API service, OnPush, signals, no `any`, and `takeUntilDestroyed`.
- Accessibility: popovers close on Escape and on an outside click, and return focus.
- Use only the backend's new API. No hard-coded data where an endpoint exists. If the contract lacks something a screen needs, list it as an API gap; do not invent data.
- **The backend on 8080 is the new build** (PID 29336, fresh demo database: TN-III Q1 2026 is LIVE; there are no windows or setups until you create them). Do not stop or restart it. To exercise setup screens, create a window (at most 3 months long) and a setup as ADMIN or CDM through the API or the UI.
- The dev server on 4200 (PID 17800) is already running; reuse it.
- Memory is tight (4 GB). If `ng build` runs out of memory, wait and retry.
- Do not change backend code or Word files. Do not commit.

## Done when
- [ ] No UI call uses a removed endpoint. Every `core/api` method maps to an operation in `openapi.yaml`.
- [ ] Every existing screen works against 8080. Browser check: setup list, create a setup, setup page phases (load, foundation, plan mapping, plan year), validation, review; carriers, windows, rule library, audit.
- [ ] Home, Plans, Rules and configs, and Offering overview match the mock, with real data.
- [ ] The plan picker narrows every tab, and the header filters work (text and value lists).
- [ ] A non-LIVE quarter shows no data.
- [ ] `check-standards ui`: no MUST violations. `npx ng build`: no errors.
- [ ] Screenshots of home, Plans (with a filter active) and Rules go in the scratchpad. The handover lists the files changed, API gaps found, and anything that differs from the mock and why.

## Handover

**Done:** Every UI call now uses the new contract (all 42 operations; no removed path is left). All existing screens work against 8080, and a full setup ran through the UI from window to activation. Home is now the start route. Plans, Rules and configs, and Offering overview are built as in the approved mock, on real data. The header filter popover, the scope bar and the tabbed read-only table are shared components.

**Outputs** (all under `apps/ui-hw-bss-datasetup/src/app/`):

- *Contract layer*
  - `core/models.ts`: rewritten from the contract's schemas. Discriminated unions for `TransitionRequest`, `DataScope`, `RuleChange` and `RuleTestRun`.
  - `core/load.ts` (new): the `Load<T>` state union.
- *API services* (`core/api/`), one per contract tag:
  - New: `plan.api.ts`, `upload.api.ts`, `offering.api.ts`.
  - Rewritten: `setup-request.api.ts`, `carrier.api.ts`, `benefit-type.api.ts`, `configuration.api.ts`, `rule.api.ts`, `http.ts`.
  - Deleted: `setup-plan.api.ts`, `active-plan.api.ts`.
  - Comments only: `validation.api.ts`, `audit.api.ts`, `renewal-window.api.ts`.
- *Shared components* (new):
  - `shared/table/table.model.ts`: pure filter and sort functions.
  - `shared/table/header-filter.ts`: the filter popover.
  - `shared/table/data-grid.ts`: sort, header filters, "Clear filters", and paging "1 – 10 (of N)".
  - `shared/table/tabbed-table.ts`: tabs with counts, keyboard arrows, and the not-live message.
  - `shared/scope-bar.ts`, `shared/page-panel.ts` (breadcrumb, panel, "For internal use only" corner, Back), `shared/crumbs.ts`, `shared/offering-status.ts`.
- *New pages*:
  - Home: `pages/home.ts`, `pages/home.facade.ts`, `pages/area-tile.ts`.
  - `pages/offering/live-scope.facade.ts`: the scope and the BR-06 rule, shared by Plans and Rules.
  - Plans: `plans.adapter.ts`, `plans.facade.ts`, `plans-page.ts`.
  - Rules and configs: `rules-configs.adapter.ts`, `rules-configs.facade.ts`, `rules-configs-page.ts`.
  - Offering overview: `offering-overview.facade.ts`, `offering-overview.ts`, `offering-tile.ts`.
- *Changed*:
  - `app.ts`: the header has no top nav; the brand links Home.
  - `app.routes.ts`: Home on `/`. New routes `/plans`, `/rules-and-configs` and `/offering`. The library moves to `/validation-rules`, and `/rules` redirects there.
  - `styles.css`: `--ro-*` tokens from the mock.
  - Setup pages: `setup/setup.facade.ts`, `setup-shell.ts`, `overview.facade.ts`, `overview.ts`, `foundation.facade.ts`, `foundation.ts`, `plan-mapping.facade.ts`, `plan-mapping.ts`, `base-mapping-table.ts`, `going-away-panel.ts`, `plan-year.facade.ts`, `plan-year.ts`, `review.facade.ts`, `review.ts`, `validation.facade.ts`.
  - Other pages: `active-plans.*`, `carriers.*`, `rules.*`, `setup-list.*`, `windows.*`, `audit-log.ts`.
- *Browser scripts and screenshots* are in `C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\ui-check\`:
  - Scripts: `wo07-readonly.js`, `wo07-readonly2.js`, `wo07-sort.js`, `wo07-flow.js`, `wo07-flow2.js`, `wo07-flow3.js`.
  - Required screenshots: `wo07-home.png`, `wo07-plans-filter.png` (Benefit type filter active), `wo07-rules.png`.
  - More screenshots: `wo07-overview-2027.png`, `wo07-plans-in-setup.png`, `wo07-plans-not-live.png`, `wo07-plans-picker.png`, `wo07-completed.png`, `wo07-home-mobile.png`, plus one per setup tab.

**UI method to contract operation:**

| UI method | Operation |
|---|---|
| `SetupRequestApi.list`, `create` | `listSetupRequests`, `createSetupRequest` |
| `SetupRequestApi.get(id, include)` | `getSetupRequest`. The setup facade sends `loadSummary,goingAway`; the Overview sends `phaseHistory`. |
| `SetupRequestApi.transition` | `transitionSetupRequest`, for all 7 events |
| `SetupRequestApi.report(kind)` | `getSetupReport`: preview, reconciliation, cancel (validation and checks are typed) |
| `SetupRequestApi.addGoingAway`, `decideGoingAway`, `removeGoingAway` | `addGoingAwayPlan`, `decideGoingAwayPlan`, `removeGoingAwayPlan` |
| `PlanApi.ofSetup`, `live`, `active` | `listPlans` in its three scopes |
| `PlanApi.change` | `changePlan`: fields, `newName` or `baseMapping` |
| `PlanApi.changeMany` | `bulkChangePlans` |
| `CarrierApi.list`, `get` | `listOfferingCarriers` (`include=nameHistory`), `getOfferingCarrier` (`include=nameHistory,availability`) |
| `CarrierApi.create`, `change` | `createOfferingCarrier`, `changeOfferingCarrier` |
| `CarrierApi.addAvailability`, `removeAvailability` | `addCarrierAvailability`, `removeCarrierAvailability` |
| `CarrierApi.bplCarriers` | `listBplCarriers` |
| `BenefitTypeApi.list`, `map` | `listBenefitTypes`, `changeBenefitType` |
| `ConfigurationApi.catalog(scope, counts)` | `listConfigResources`: Phase 04 makes one call with `counts=true` |
| `ConfigurationApi.rows` | `listConfigRows`. Phase 04 now reads only the open table, the cohort tables and the tables the open table refers to; it used to read all 17. |
| `ConfigurationApi.create`, `change`, `remove`, `end` | `createConfigRow`, `changeConfigRow`, `deleteConfigRow`, `endConfigRow` |
| `UploadApi.upload` | `uploadCsv`, with targets `carrier-availability` and `bundle-plans` (the target comes from the catalog's `uploadTarget`) |
| `OfferingApi.get` | `getOfferings` |
| `RuleApi.list`, `withVersions`, `create` | `listValidationRules`, `getValidationRule` (`include=versions`), `createValidationRule` |
| `RuleApi.change` | `changeValidationRule`: changed fields only, or the status APPROVED or RETIRED |
| `RuleApi.testRun` | `testValidationRule`, with either `ruleId` or `draft` |
| `ValidationApi.run`, `runs`, `detail` | `startValidationRun`, `listValidationRuns`, `getValidationRun` |
| `AuditApi.search` | `searchAuditLog` |
| `RenewalWindowApi.list`, `create`, `changeDates` | `listRenewalWindows`, `createRenewalWindow`, `changeRenewalWindow` |

**How to check:**

- **Build:** in `apps/ui-hw-bss-datasetup`, `npx ng build` finishes with no errors and no warnings. `npx tsc --noEmit -p tsconfig.app.json --noUnusedLocals --noUnusedParameters` is clean.
- **Browser checks:** run `node wo07-readonly2.js` (read-only screens) or `node wo07-flow.js` (existing screens) in the `ui-check` folder.
- **What the checks showed:**
  - Every `/v1` call answered 2xx, except the expected 422 exit checks.
  - The UI run went:
    1. Window created.
    2. Setup #1 created and loaded.
    3. Foundation: carrier created, availability added, CSV uploaded (1 accepted, 1 rejected).
    4. P02 completed.
    5. Plan mapping: bulk carrier, new name, base mapping and going-away decision.
    6. P03 completed.
    7. Cohort plan year added.
    8. Bundle-plan row ended (with confirmation).
    9. Bundle-plans CSV uploaded.
    10. P04 completed; the setup is AWAITING_APPROVAL.
    11. Approved by asmith (CDM; 202).
    12. Completed; the reconciliation report shows.
  - Validation run, preview, history, carriers, rule library (versions and test run), audit log and active plans all load.
  - Plans for TN-III Q1:
    - 2026 counts are 8 / 6 / 0 / 8; 2027 counts are 14 / 5 / 0 / 14.
    - Value and text filters work, and their funnels are filled when active.
    - Escape closes the popover and returns focus to the funnel; an outside click also closes it.
    - "Clear filters", sorting (`aria-sort`) and paging work.
    - The plan picker narrows every tab: KP-1001 gives 1 / 1 / 0 / 1.
  - TN-III Q2 2026 shows "No 2026 plan year…". TN-III Q2 2027 (setup #2 in progress) shows "The 2027 setup … is in progress…"; it shows no table and makes no data calls.
  - Rules 2027: 1 / 4 / 1 / 1.
  - Overview 2027: Q1 Live with counts and "Activated by setup #1 · approved by asmith"; Q2 Setup in progress.
- **check-standards ui:** no MUST violations.
  - No `any`.
  - No `HttpClient` or API service in a component; `foundation.ts` imports one type only.
  - OnPush on every component.
  - Every `subscribe` uses `takeUntilDestroyed` or `calls()`.
  - No effect writes a signal it reads; writes are in `untracked`.
  - No TODO and no commented-out code.

**Not done:**

- No Word file or backend change, as required.
- The "Plans" column on the setup list is replaced by "BPL loaded" (see API gap G1).

**Differences from the mock, and why:**

- **M1.** Exchange codes (TN-III) instead of names (TriNet III). No endpoint returns the names (G2).
- **M2.** Dates use the app's existing format ("1 Jan 2026") instead of "01/01/2026", to stay consistent with every other screen.
- **M3.** The ribbon (#c2570c) and the status chip text (Live #276b43, Setup #8f560c, Not set up #5f6b7a) are a little darker than the mock, so that the text reaches the WCAG AA 4.5:1 contrast (the mock's orange gives 2.9:1). The fonts are the app's.
- **M4.** The Offering overview's Live tile adds one line, "Activated by setup #n · approved by X, date", or "Not activated by a setup (migrated data)". FR-46 and AC-56 require it. Other tiles show plan-year dates only when the API gives them (G3).
- **M5.** The Rules and configs columns follow the data model, because the mock's rule-set "name" and "applies to" do not exist:
  - Rule sets: rule set, OE quarter, bundles, effective date.
  - Flags and configs: key, kind, value, description, rule set, effective date.
  - Carrier rules: carrier, benefit type, rule, restriction, primary carrier, HQ state, plan deselection.
  - NAICS defaults: NAICS code, default bundle, effective date.
- **M6.** Default plans has no "Use" column; nothing in the data feeds it.
- **M7.** The header keeps the local user switcher (the sign-in stand-in) in place of the mock's static name.
- **M8.** The Plans page adds a link, "Active plans on a date", to the consumer view (FR-30), which no longer has a nav entry.
- **M9.** Top navigation: I chose the mock's cleaner layout with no top nav. Home is reached through the brand and the breadcrumbs ("Home › Setups › Setup #1 · …") on every page.

**Assumptions:**

- **A1.** Home "in progress" counts the statuses PENDING, IN_PROGRESS, MAPPING, CONFIGURING and RETURNED, as the setup list does. It counts over the first 200 setups, the contract's page limit (G4). If wrong, only the tile and summary counts change.
- **A2.** "Last activation" is the COMPLETED setup with the latest `activatedAt` (`sort=activatedAt,desc`, which the service accepts; the contract does not list sortable fields). If wrong, one summary line changes.
- **A3.** Bundle plans expands each base plan code to its regional plans through `plan.baseMapping.basePlanCode`. Default plans narrows to the bundles that hold the chosen plan, through its base plan, or to rows whose default plan code is the chosen plan. If wrong, only the rows these two tabs show change.
- **A4.** Header filters work in the browser over the quarter's loaded plans (one page of up to 1000). The contract has only `search`. Above 1000 plans a note says "Showing the first N of M". If wrong, very large quarters are partly shown.
- **A5.** The rule library route is renamed to `/validation-rules`, so that "rules" does not clash with "Rules and configs"; `/rules` redirects. If wrong, it is one route line.
- **A6.** The Windows and Setup list exchange lists, and the Active plans quarter list, now come from `/v1/offerings` tiles instead of hard-coded arrays. If wrong, the old arrays come back.

**API gaps (for the backend-engineer):**

- **G1.** `GET /v1/setup-requests` allows no includes, so the setup list cannot show the per-setup plan counts it used to show. Suggestion: add `counts` (New, Continuing, Renamed, Going away) to the list item.
- **G2.** No endpoint gives exchange display names (PRD Appendix A).
- **G3.** `OfferingTile.planYearStartDate` and `planYearEndDate` are null for quarters that are IN_SETUP or NOT_SET_UP, so those tiles show no dates; the mock shows them. The setup's or window's dates could fill them.
- **G4.** There is no count by status for setups. Home counts over one page of at most 200.
- **G5.** The contract does not document the sortable fields of `listSetupRequests` (as with D3 for plans).

**Questions:**

- [Nice to know] Should Active plans (FR-30, consumer view) get its own Home tile? Today it is reached from the Plans page; this order lists 8 tiles. A tile would add a ninth.

**Decisions needed:**

- **Palette.** The new screens use the mock's blue tokens (`--ro-*`); the setup and other existing screens keep the earlier teal accent. Options:
  - (a) move the whole app to the mock palette;
  - (b) keep the mix;
  - (c) put the new screens in teal.

  Recommendation: (a), as a small follow-up. The tokens are already in `styles.css`.

**Data left on 8080:**

- Window 1 and setup #1, TN-III Q1 2027: COMPLETED, so 2027 Q1 is LIVE.
- Carrier "HighMark Pennsylvania WO7" (#100), with PA availability.
- Window 2 and setup #2, TN-III Q2 2027: in progress.

**Next:**

- verify-app (verification agent): end-to-end check of roles and exception paths on the new UI.
- backend-engineer: G1, G3 and G4 if the user wants them.
- frontend engineer: the palette follow-up, once decided.
