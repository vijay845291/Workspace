# Work order WO-13: The new Phase 02 (Foundation) and Phase 03 (Plan mapping) screens

| Field | Value |
|---|---|
| Agent | ui-engineer |
| Skill | build-ui (feature), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 29-Nov-2026 |

## Goal
Build the approved screens in the real app, matching the mock the user approved: `docs/ui-mock/plan-mapping.html`, open it in a browser. The design is `docs/design/Benefit types, carriers and plan mapping.md` (sections 4, 5 and 7, slices U2 to U6). The decisions are D-27 and D-28 in `decisions.md`.

## What the user explicitly asked for (do not deviate)
- **Keep the existing setup header and phase cards** (`phase-tracker.ts`) exactly as they are. Only the Foundation and Plan mapping tabs change.
- **Plan table columns:** Plan ID, Name, Benefit type, Offering carrier, **Region** (not Situs) and Status, plus the view columns. **No Suggestion column. No BPL carrier column.** BPL carrier stays only in the "Select all of BPL carrier" selector and in the drawer.
- **Going away:** an "Ends on" column, read-only, showing the last day of the current plan year (D-27), with bulk Confirm and Keep (one reason for all selected). Place "Ends on" next to Decision, so it is visible without scrolling.
- **Base mappings view:** a CSV upload with per-row results, plus "Set base plan" for the selected rows (DD-10 bulk), plus per-row edit in the drawer.

## Slices (design 7)
- **U2:** shared pieces: the checks panel using `GET …/reports/checks?phase=`, selection that survives paging, and the bulk bar. Reuse the shared table and header filter from WO-07.
- **U3:** the Phase 03 work screen:
  - tiles Unresolved, Going away, Renamed, New, Continuing, Base mappings and Carrier changed, each filtering the table;
  - the table with header filters, 50 rows per page, select all matching and select all of a BPL carrier;
  - the bulk bar: assign a carrier limited to that BPL carrier's offering carriers; Confirm, Keep or Reset going-away through the new bulk PATCH; end plans;
  - the drawer;
  - the blocker panel with links that filter the table;
  - "Complete Phase 03" unavailable, with the reason, while a blocking check fails.
- **U4:** Phase 02:
  - the checks panel;
  - the carriers table, with plans without a carrier shown in grey as Phase 03 information (DD-3);
  - add, rename, availability and ZIP CSV, and **Remove** for an unused carrier (DD-9; a 409 `carrier-in-use` shows its references);
  - benefit types: map, keep, or **create a BSS type and map to it** (DD-2).
- **U5:** the Base mappings view, CSV upload and bulk "Set base plan" (DD-10).
- **U6:** the Carrier changed tile and view from `previousBplCarrier`. It is amber information with no assign action (DD-5 a).
- **Also:** the live Plans and Active plans pages read every page through `allPages`, so they show all 1,039 live plans. Remove the truncation note (`plans.facade.ts:61`).

## API notes (from WO-12)
- `POST …/going-away` takes `planCodes[]`; the old single `planCode` is gone.
- `PATCH …/going-away` makes a bulk decision; PENDING resets it.
- `previousBplCarrier` is left out of the plan JSON when it has no value.
- Every all-or-nothing refusal lists the blocking plans in `plans`; show them.
- The contract is `docs/api/openapi.yaml` v1.1 (44 operations).

## Constraints
- Coding standards N1–N9: page → facade → API service, OnPush, signals, no `any`, takeUntilDestroyed. Shared components, not copies.
- Accessibility: popovers and the drawer close on Escape and return focus.
- **8080 runs the new backend on the user's live setup #1** (TN-III Q1 2027, Phase 03, 1,163 plans). Browser checks make **GET requests only** there; block every non-GET request in the scripts.
  - To exercise the actions, start a copy on 8082: `java -jar apps/api-bs-hw-bss-datasetup/run/app.jar --spring.profiles.active=local --server.port=8082 "--spring.datasource.url=jdbc:h2:file:<scratch>/bss;MODE=MySQL;DATABASE_TO_LOWER=TRUE"`, using a **new** scratch folder.
  - Run a second dev server on 4201 with a proxy to 8082, then stop both.
  - Do **not** overwrite `target/*.jar` or `run/app.jar`.
- The dev server on 4200 (PID 16672) is the user's; reuse it for the GET-only checks.
- Do not change backend code or Word files. Do not commit.

## Done when
- [ ] U2 to U6 and the live-page fix are built, matching the mock and the explicit user points above.
- [ ] Every action exercised on 8082 with a 2027 setup:
  - bulk assign by BPL carrier;
  - bulk Confirm of all going-away plans in one request, then Keep with a reason;
  - the CSV with accepted, skipped and rejected rows;
  - bulk set base plan;
  - create and map a benefit type;
  - remove an unused carrier, and see the 409 for a used one;
  - the blocker panel clears and Complete becomes available.
- [ ] GET-only check on 8080 / 4200: setup #1 renders with 1,163 plans, the tile counts match, and Region shows.
- [ ] `ng build` passes; `check-standards ui` finds no MUST violations.
- [ ] Screenshots in the scratchpad `wo13` folder; the handover lists the changes and any difference from the mock.

## Handover

```
Done:              U2 to U6 and the live-page fix are built. Phase 03 is now one work screen with the blocker panel, 7 tiles, the work
                   table, the bulk bar, the drawer and the base plan CSV. Phase 02 is redesigned with the blocker panel, the carriers
                   table, benefit-type create and map, and Remove carrier. "Complete Phase 02/03" follows the checks (X2).
                   Every required action was exercised on 8082 through 4201. The GET-only check of setup #1 on 4200/8080 passes.
                   ng build passes with no warnings. check-standards ui: no MUST violations.

Outputs (apps/ui-hw-bss-datasetup/src/app/):
  New:
  - core/checks.ts - ChecksState (discriminated union), isBlocking/isWarning, rowValues (planCode / bplCarrier link targets)
  - shared/table/work-grid.ts, work-grid.model.ts - app-work-grid: an owner-controlled grid (filters, sort, page, selection and
    expanded rows are models). It has header filters (the existing header-filter.ts), filter chips with "Clear filters",
    selection by id across pages, Shift-click range, "select all n that match", the row action, expandable rows,
    appCell/appRowDetail templates and page sizes 25/50/100
  - shared/blocker-panel.ts - app-blocker-panel: blocking lines with links (plans / BPL carriers / other tab), passes and warnings collapsed, Re-check
  - shared/summary-tiles.ts - app-summary-tiles (aria-pressed)
  - shared/side-drawer.ts, shared/focus.ts - app-side-drawer (480 px). Escape closes it, Tab stays inside, and focus returns to the opener
  - pages/setup/plan-rows.ts - adapter and Strategy table: views, columns per view, status/decision chips, tiles
  - pages/setup/bulk-bar.ts - app-bulk-bar (presentational): assign / set base plan / confirm / keep / reset / remove / end / keep only ...
  - pages/setup/plan-drawer.ts - app-plan-drawer: new plan (carrier, name, category, flags, associated type-ahead, regions editor,
    base plan), going away (decision and reason, remove manual), renamed (new name / keep current), continuing (end; carrier-change notice)
  - pages/setup/base-upload.ts - app-base-upload (CSV drawer content)
  - pages/setup/benefit-type-dialog.ts - Map to... / + New benefit type (keep, map, create and map; code ^[A-Z0-9]{2,10}$)
  Changed:
  - core/models.ts (previousBplCarrier, PlanBulkChanges, NewBenefitType, base-mappings target, Problem.references); core/labels.ts (plural)
  - core/api/setup-request.api.ts (checks(); addGoingAway(planCodes[]); decideGoingAwayMany); plan.api.ts (changeMany(changes);
    live() and active() read every page through allPages); benefit-type.api.ts (create); carrier.api.ts (remove, silent so the page shows the 409)
  - pages/setup/setup.facade.ts - checks per phase (one run per phase at a time with switchMap; re-run 1 s after every change), completeGate
  - pages/setup/setup-shell.ts - Complete button: "Check and complete" / "Checking..." / disabled "Blocked by n checks · see why" /
    enabled "All Phase 0n checks pass" with a confirmation. The header and phase cards are unchanged
  - pages/setup/plan-mapping.facade.ts, plan-mapping.ts - rewritten (design 4.3)
  - pages/setup/foundation.facade.ts, foundation.ts - rewritten (design 4.2)
  - shared/modal.ts - Escape closes it and focus returns (applies to every dialog in the app); shared/upload-results.ts - optional Plan ID column
  - pages/offering/plans.facade.ts, plans.adapter.ts, plans-page.ts, pages/active-plans.facade.ts - all live pages; truncation note removed
  - styles.css - work-screen tokens (blocker panel, tiles, toolbar, bulk bar, drawer)
  Removed: pages/setup/going-away-panel.ts, pages/setup/base-mapping-table.ts (replaced by the views and the drawer)
  Evidence (scratchpad wo13\): shots\ (20 screenshots), check-live.js (GET-only), act-p02*.js and act-p03*.js (8082 actions),
    base-plans-sample.csv, backend8082.log, h2\ (scratch database; it can be deleted)

How to check:
  - cd apps/ui-hw-bss-datasetup; npx ng build  (passes, no warnings). Note: with only about 470 MB free, ng build ran out of memory while my
    second dev server and backend were also running. It passes now that they are stopped.
  - GET-only on 4200/8080 (node check-live.js; 0 non-GET requests, 0 errors):
    - plans read in 2 GETs (page 0 and 1, size 1000);
    - tiles: Unresolved 7, Going away 50 (50 to decide · end 31 Dec 2026), Renamed 40, New 124 (7 without a carrier), Continuing 949,
      Base mappings 124, Carrier changed 10 (amber, "EyeMed -> VSP" and "Guardian -> MetLife");
    - All plans 1,163;
    - columns: Plan ID, Name, Benefit type, Offering carrier, Region, Status (plus the view columns); no Situs, Suggestion or BPL carrier column;
    - Going away view: Decision, Ends on, Source, Reason, Decided by;
    - the page is 1,315 px tall (it was 90,000);
    - Plans page: 1,039 plans with no truncation note; Active plans: 1,039;
    - no sideways scroll at 1440, 768 or 375 px;
    - Escape closes the filter popover and the drawer, and focus returns to the funnel or the row button.
  - Actions on 8082 (fresh H2, window 29 Nov 2026 to 31 Jan 2027, Q1 2027 setup by asmith), all through the UI:
    - Phase 02:
      - FND-02 blocks and Complete is disabled with "Blocked by 1 check";
      - "Show Oscar Health" filters and expands the carriers table;
      - adding "Oscar Health" gives the toast "15 plans without a carrier got a suggestion";
      - name check: "aetna" gets the amber "Close to Aetna Illinois" hint; "Aetna Texas" gets the FND-04 error and Save is disabled;
      - the unused "aetna" is removed (DELETE 204);
      - "Zeta Vision" (0 plans, 1 availability row) gives DELETE 409, and the dialog lists "1 availability row";
      - VISP is created and VIS2 mapped to it (POST 201, PATCH 200), and VISP now has the 4 plans;
      - Re-check shows all pass; Complete Phase 02 asks for confirmation, then 200 and the app opens Plan mapping.
    - Phase 03:
      - mixed selection of 5 plans: "Assign offering carrier" is disabled with the reason (3 BPL carriers) and "Keep only ..." buttons;
      - Keep only Kaiser Permanente leaves 2 plans; the select lists only the 3 Kaiser carriers; Assign to 2 confirms (KP-1153, KP-1154);
      - "Select all of BPL carrier: UnitedHealthcare" selects 2 plans, which are assigned;
      - AE-1104 is assigned through its row select.
    - Going away:
      - the header box selects all 50; "Confirm (50)" sends exactly one request, PATCH /setup-requests/1/going-away (200);
        Ends on shows 31 Dec 2026;
      - Keep (2) is disabled until a reason is entered; then both plans show Kept with the reason.
    - End plans (1) on a continuing plan: Going away shows 51, and the plan is Confirmed, Ended manually. From the drawer,
      "Remove from going away" returns the count to 50.
    - Base mappings:
      - the CSV (base-plans-sample.csv) gives 3 accepted, 1 skipped (No change) and 4 rejected, each with the backend's reason;
      - "Set base plan (2)" changes BS-1057 and BS-1058 to B-WO13-BULK;
      - a drawer save of AE-1102 sends PATCH /plans/AE-1102 (200).
    - Re-check shows "All Phase 03 checks pass · 18 blocking checks pass · 2 warnings", and Complete Phase 03 is enabled
      ("All Phase 03 checks pass"). I did not complete it.
    - Viewer: the notice shows; there are no checkboxes, carrier selects, bulk bar or Complete button.
  - 8082 and 4201 are stopped. 8080 (PID 15740) and 4200 (PID 16672) were not touched, and neither jar was rebuilt.

Not done:
  - Overview "What needs attention" grouped by phase with severity: it is in the design's U4 row but not in this work order's U4 list. Not changed.
  - A bulk refusal (400/404/409 with `plans`) was not triggered through the UI. The UI prevents the known cases (mixed BPL carriers,
    wrong kinds). When one happens, problemInterceptor shows the toast with the listed plans, and the list reloads with the selection kept.

Differences from the mock:
  - Buttons and chips use the app's existing tokens (teal primary button, rounded chips). The grid, tiles and blocker panel use the
    mock's blue read-only palette, as data-grid already does.
  - Carrier changed is built as decided (DD-5 a): an amber tile "keep their current carrier (warning)", no assign action, and a
    drawer notice. The mock showed DD-5 b (red, assign).
  - Benefit types: there is no "Created in this setup" chip; the API cannot tell (gap G-A). Created types show "In BSS".
  - The carriers detail row shows plans and earlier names but not "n availability rows". The list endpoint has no availability, and one
    GET per carrier would be N+1. The rows are shown in the Availability drawer.
  - Status values on the carriers table are "Mapped" / "Not mapped" without the count, so the filter has two values. The names are in the next column.
  - "Decided by" shows the user (a filterable value list); the date is in the drawer.
  - "Download results" builds the CSV in the browser (shared upload-results), with plan_code added; it does not use `Accept: text/csv`.
  - The pager shows "7 plans" when everything fits on one page.

Assumptions:
  A1 The checks of every phase already shown re-run 1 s after any change on any tab. The Foundation tab runs P02 and P03 (for the
     "Next: Phase 03 will need ..." line, shown only while the setup is in Phase 02). Impact: one extra checks call per change.
  A2 The Complete gate applies to Phase 02 and Phase 03 only. Phase 04 completion keeps its button, because it runs full validation.
     Impact: none on Phase 04.
  A3 "Check and complete": if the run has blocking failures, the app opens the tab and focuses the blocker panel; otherwise the
     completion confirmation opens.
  A4 "Select all of BPL carrier" adds the rows shown (view, rule chip, search and header filters), with counts in the options.
  A5 "Keep the current name" sends the current name as newName, which the backend treats as continuing (as before WO-13).
  A6 The regions editor sends the whole regions list only when it changed. A new row starts with the plan's situs.
  A7 The shared modal now closes on Escape and returns focus everywhere in the app. Impact: every dialog gains this behaviour.
  A8 Remove is offered only when the setup-scope planCount is 0. Other references give the 409 dialog with plain names per table.
  A9 "Remove from going away (n)" sends one DELETE per entry, one after the other (the design's call). It is not all or nothing;
     if one fails, the earlier ones stay removed and the list reloads.
  A10 The default view is chosen once, on the first load. I fixed a bug found in testing: before the fix, the view jumped to Going away
      when the last unresolved plan was assigned.

Questions:
  [Nice to know] 8080 still shows rule titles with "on S" (BAS-01, NAM-01, FND-05). WO-12's rule script (its step 2) appears not to be
    run on 8080 yet. On 8082 the plain wording shows. Impact: wording in the blocker panel on setup #1 only.

API gaps (backend-engineer):
  G-A BenefitType has no field that says a type was created in this setup (design 4.2, the "Created in this setup" chip). Suggestion:
      `createdInSetup: boolean` with setupRequestId, from the audit of POST /benefit-types. Small; the UI shows "In BSS" until then.

Patterns used: Facade per feature (PlanMappingFacade, FoundationFacade, SetupFacade for checks and the Complete gate). Adapter
  (toPlanRow, carrier rows, benefit-type rows). Strategy tables (VIEWS and EXTRA columns per view; bulk actions by the
  BulkSelection discriminated union). Smart and presentational split (pages and facades, against grid, drawers, bar, dialog
  and panel components). Interceptor chain (problemInterceptor shows `plans`). switchMap per phase for checks. Sequential concat for
  going-away removals.

Next:
  - Tech lead: run WO-12 step 2 (rule script) on 8080 so the blocker panel shows plain wording.
  - backend-engineer: gap G-A.
  - ui-engineer (small, optional): the Overview "What needs attention" grouped by phase (design U4 row).
  - verify-app: an end-to-end pass of AC-11 to AC-19 on a scratch copy.
```
