# Benefit types and carriers and Plan mapping: findings and redesign (Phase 02 and Phase 03)

| Field | Value |
|---|---|
| Work order | WO-09 (findings and options); WO-11 (decided design, contract, rule and document change lists) |
| Status | **Decided, 29-Nov-2026.** The user approved the mock `docs/ui-mock/plan-mapping.html` (as adjusted: the existing phase cards in the header, Region instead of Situs, no Suggestion column, no BPL carrier column) and took the recommended options: DD-1 a (D-27); DD-2 b, DD-3 a, DD-4 a, DD-5 a now (b after a data-model review), DD-6 a, DD-7 a, DD-8 a, DD-9 b, DD-10 b (D-28). The contract deltas are applied to `docs/api/openapi.yaml` v1.1. No code, `rules.yml` or Word file is changed by this document. |
| Sources | PRD FR-07 to FR-14, FR-21, FR-22, BR-02, BR-03, BR-05, BR-07 to BR-09, BR-13 to BR-15, AC-11 to AC-19, Appendix B; TDD 8.1.2 to 8.1.4, 8.1.7, 8.2, 8.5, 10; `docs/api/openapi.yaml`, `docs/api/API design.md`; the approved mock; UI and backend code; `rules.yml`; Liquibase changelogs 001 and 002; `mock-bpl/SCENARIO-Q1-2027.md` |
| Evidence folder | `C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\wo09\` (screenshots in `shots\`, API answers in `data\` for 8080 and `data8082\` for the scratch copy, scripts `shoot.js` and `try8082.sh`) |
| Data looked at | The user's setup #1, TN-III Q1 2027 on port 8080, read with GET requests only (status MAPPING, Phase 03). Actions were tried on a scratch copy on port 8082 with the same demo data, then the copy was stopped. |

Terms used in this document:
- **Plan-year start date**: the first day of the new plan year (1 Jan 2027 here). **Last day of the current plan year**: the day before it (31 Dec 2026).
- **Exit check**: a blocking rule that must pass before "Complete phase" succeeds (FR-09, FR-14, FR-21).
- **Work table**: the one plan table of the new Phase 03 screen (section 4.2).
- **Unresolved plan**: a new plan without an offering carrier (rule PLN-01).

---

## 1. Summary

1. **The exit checks work as specified.** Phase 02 completed correctly: FND-02 was the only Phase 02 blocker and it passed once Oscar Health had an offering carrier. Phase 03 cannot complete today: PLN-01, BAS-01 and PLN-05 block it. The "unresolved but able to move on" experience has three causes (F3):
   - the screens show Phase 03 counts in red during Phase 02 without saying they belong to Phase 03;
   - the screens never show the exit checks before the user presses "Complete";
   - Plan mapping loads only the first 1,000 of the setup's 1,163 plans, so its counts disagree with the Overview tab.
2. **Plan mapping does not scale to about 1,100 plans.** The page is 90,000 pixels tall. All 1,000 rows are drawn at once. The base plan table starts 83,000 pixels down. The going-away column holds 50 cards. There are no column filters and no "select all" (F1, F4, F5).
3. **The redesign (decided):**
   - **Phase 03** becomes one work screen: seven summary tiles (including Base mappings and Carrier changed), one work table built on the shared header filters, selection across pages, a bulk-action bar, a detail drawer, a CSV upload for base plans, and a blocker panel whose links filter the table to the offending plans.
   - **Phase 02** gets the same blocker panel and a clear split: what blocks Phase 02, and what is only information for Phase 03. It can create a BSS benefit type as a mapping target and remove an unused offering carrier.
   - "Complete phase" is disabled, with the reason shown, until the checks pass. Completing Phase 03 also re-runs the Phase 02 checks.
   - The setup header and its phase cards (`phase-tracker.ts`) stay as they are; only the Benefit types and carriers and Plan mapping tabs change.
4. **The API changes are small** (section 5, applied in `openapi.yaml` v1.1): two new methods on existing paths (bulk going-away PATCH, carrier DELETE), a list on the manual going-away POST, `baseMapping` on the bulk plan PATCH, a `base-mappings` CSV upload target, a stricter benefit-type create, and a read-only `previousBplCarrier` on plans. No new path; 44 operations.
5. **The going-away end date is decided** (DD-1): confirmed plans end on the last day of the current plan year, the screen shows that date read-only, and there are no user-entered end dates.
6. **Rule library and documents:** section 9 lists the rule changes for the backend engineer (DD-4 stage change, PLN-03 by BR-14, BPL-05 carrier change, plain wording instead of "S"); section 10 gives the exact PRD and TDD wording for the tech lead.

---

## 2. Findings

Screenshots are in `...\scratchpad\wo09\shots\`. Code references are relative to `apps/ui-hw-bss-datasetup/src/app/` (UI) or `apps/api-bs-hw-bss-datasetup/src/main/` (API).

### F1 "Ugly": layout, density and hierarchy of Plan mapping

Measured on setup #1 at 1440 x 900 (shoot.js output):

| # | Problem | Evidence |
|---|---|---|
| F1.1 | **The page is 89,998 px tall: about 100 screens.** All rows are rendered at once with no paging. | Measured `scrollHeight`; `pages/setup/plan-mapping.ts:54` (`@for` over every visible plan) |
| F1.2 | **Three jobs are stacked on one page, so the user must scroll to find each one.** The plan table holds 1,000 rows. The base plan table starts at 83,224 px. Going away sits in a side column 8,719 px tall. | `shots/04-plan-mapping-viewport.png`, `shots/10-base-mapping-table.png`, `shots/08-going-away-panel.png`; `plan-mapping.ts:88-97` |
| F1.3 | **No hierarchy of work.** "All" is the default view, so 818 continuing plans (nothing to do) bury the 7 unresolved plans, 50 going-away decisions and 40 renamed plans. The class pills look the same whether a class needs work or not. | `shots/04-plan-mapping-viewport.png`; `plan-mapping.facade.ts:30` (`filter = 'ALL'`) |
| F1.4 | **Low density.** Nine columns at a 960 px minimum width. The Name column wraps to three lines, so each row is about 80 px tall and about 10 rows fit on a screen. | `shots/04-plan-mapping-viewport.png`; `plan-mapping.ts:51` |
| F1.5 | **No column filters or sorting.** The only filter is one search box (plan code or name). The Plans and Rules screens already have sortable headers with filter funnels (`shared/table/data-grid.ts`, `header-filter.ts`). | `shots/12-plans-screen.png` compared with `shots/04-plan-mapping-viewport.png` |
| F1.6 | **Unresolved plans show an empty carrier dropdown.** The "Unresolved" option is disabled, so the box renders blank, with "No suggestion" under it. Nothing in the row stands out as needing work. | `shots/06-plan-mapping-mixed-selection.png`; `plan-mapping.ts:67-71` |
| F1.7 | **Plans are missing (a correctness bug, not only a layout problem).** The screen loads one page of 1,000 plans: `MAX_PLAN_PAGE = 1000`, and the API maximum is also 1,000. Setup #1 has 1,163 plans. The pills read All 1000, New 107, Renamed 32, Going away 43 and Unresolved 5. The true counts are 1163, 124, 40, 50 and 7. Plans UH-1085 onwards are invisible, including the unresolved UH-1164 and UH-1165, so the user cannot assign them. Seven going-away cards show no plan name because those plans fall beyond row 1,000. | `core/api/plan.api.ts:7,23`; `plan-mapping.facade.ts:83`; `data/plans0.json` (`totalElements` 1163, `totalPages` 2); shoot.js pill output; `shots/08-going-away-panel.png` (VS-1016, VS-1022, VS-1001 have no name) |
| F1.8 | **Modal for every edit.** Edit plan, new name, keep and base plan each open a modal. The associated-plan picker is a native select of every plan in the setup. | `plan-mapping.ts:101-156`, `:107-110` |

### F2 Benefit types: Phase 02 cannot create one

| # | Finding | Evidence |
|---|---|---|
| F2.1 | **The PRD does not ask for "create".** FR-07 says users see each BPL type as "in BSS" or "new" and can map a new one to an existing BSS type. BR-08 says new BPL types are added to BSS as they are, automatically at load (FR-05). So the missing button is a **scope question for the user (DD-2), not a bug**. | PRD 7.3 FR-07, 6 BR-08, 7.2 FR-05; AC-11 |
| F2.2 | **The capability exists in the backend and the contract, but the UI dropped it.** `POST /v1/benefit-types` exists and is audited. WO-02 dropped the UI method because no screen used it. | `controller/BenefitTypeController.java:36-41`; `service/impl/BenefitTypeServiceImpl.java:52-60`; `docs/api/openapi.yaml` `createBenefitType`; `work-orders/WO-02-ui-layering.md:85` (A4); `core/api/benefit-type.api.ts` (only `list` and `map`) |
| F2.3 | **The mapping control is only on new BPL types, and the choice is hidden in a dropdown.** "Keep VIS2" is the default, and nothing records that the user chose to keep a new type. The list of targets excludes other new types (correct by FND-03). A type created in BSS through the POST would be a valid target, because the service returns `newInSetup = false`. | `pages/setup/foundation.ts:66-71`; `foundation.facade.ts:196`; `BenefitTypeServiceImpl.java:59,63-72` |

### F3 "Unresolved, but we were able to move to the next step"

**Verdict:** the exit checks are not wrong. The screen shows counts that belong to a later phase, Phase 03 (rule PLN-01), without saying so, and it never shows the exit checks before "Complete". A display bug (F1.7) then makes the Phase 03 counts disagree between tabs.

| # | Evidence |
|---|---|
| F3.1 | **Phase 02 completed with no blocker.** The P02 run on 8080 shows 7 rules passed and 0 blocking (`data/runs.json`, run 2, 28-Nov 18:27:39). Audit entry 135 records Phase 02 completed by jdoe at the same time (`data/setup1.json > phaseHistory`). |
| F3.2 | **At that moment the Benefit types and carriers screen showed red "Unresolved" chips:** Aetna 3, Kaiser Permanente 2, UnitedHealthcare 2 (`shots/03-foundation-viewport.png`; `pages/setup/foundation.ts:35`). These count new plans without an offering carrier, which is **PLN-01, a Phase 03 rule**. FND-02 asks only that every BPL carrier used by a new plan has at least one offering carrier (`resources/validation/rules.yml:88-94`; `service/support/BuiltInRules.java:161-166`). The screen does not say the count belongs to Phase 03. |
| F3.3 | **The Overview tab mixes phases.** It shows a red "Unresolved 7" tile and a "What needs attention" list. That list mixes Phase 02 items (new benefit type VIS2), Phase 03 items (7 plans without a carrier, 50 going-away) and BPL-05 warnings, with no phase label and no severity (`shots/02-overview.png`; `pages/setup/overview.ts:30,45-46`). |
| F3.4 | **Reproduced on 8082** (`try8082.out`, `data8082/`):<br>1. "Complete Phase 02" gives 422 with FND-02 (Oscar Health) only.<br>2. After creating "Oscar Health", Complete gives 200 while 7 plans are still unresolved.<br>3. "Complete Phase 03" gives 422 with PLN-01 (7), BAS-01 (7) and PLN-05 (50).<br>4. After confirming all 50 going-away plans, it gives 422 with PLN-01 and BAS-01.<br>So the Phase 03 gate holds (AC-19). |
| F3.5 | **No preview of the checks.** `GET .../reports/checks?phase=` exists and answers in about 0.06 s for P02 and 1.2 s for P03 on 1,163 plans (8082). The UI dropped the method (WO-02 A4), so the user learns about blockers only from the 422 modal after pressing Complete (`pages/setup/setup-shell.ts:179-188`). The "Complete Phase 0n" button is always enabled (`setup-shell.ts:150-152`). |
| F3.6 | **The counts disagree between tabs.** Overview says 7 unresolved (from the load summary); Plan mapping says 5 (F1.7). A user who fixes the 5 visible plans and presses Complete gets a 422 for plans the screen cannot show. |
| F3.7 | **One real gap in the gates.** Phase 02 screens stay editable during Phase 03 (`service/impl/WorkflowServiceImpl.java:95`, editable when the current phase is the same or later). But completing Phase 03 runs only P03-tagged rules (`model/Stage.java:17-22`). A Phase 02 rule broken during Phase 03 is caught only at Phase 04 completion (FR-22). The services block most such edits, so the risk is low, but "blocking issues always stop the phase" is not guaranteed. See section 6, change X1. |
| F3.8 | **Outside this scope.**<br>- PLN-03 SQL matches "the same plan in other quarters" by **plan code**. BR-13 says plan codes are never shared between quarters, and BR-14 says the match is by benefit type and description. The warning can never fire (`rules.yml` PLN-03).<br>- FND-07 is tagged P02 and P03, but the PRD Appendix B says 02 only. This is harmless. |

### F4 Going away: no bulk decision, no end date shown for all

| # | Finding | Evidence |
|---|---|---|
| F4.1 | **One card per plan, with no bulk action.** 50 cards, each with its own Confirm and Keep. Deciding 50 plans takes 50 clicks; Keep opens a modal for each plan with its own reason. | `pages/setup/going-away-panel.ts:22-37`; `shots/08-going-away-panel.png` |
| F4.2 | **The API is per plan only.** 50 PATCH calls took 3.5 s on 8082, plus 50 user clicks. The going-away list is one JSON column on `setup_request`, and every call rewrites it. | `try8082.out`; `service/impl/PlanMappingServiceImpl.java:217-229`; TDD 8.1.1 |
| F4.3 | **The end date appears only once, as sentence text** ("Confirmed plans end on 31 Dec 2026 at activation"). It is not a column, so the user cannot see per plan what will happen. The user's request to "update the end date to all" is answered by DD-1: the date is fixed by BR-07 and BR-02 and is shown read-only per plan. | `going-away-panel.ts:20` |
| F4.4 | **No filter, sort or search on going-away entries.** The "Going away" pill filters the main table, but the decisions live only in the side panel, so the two never line up. | `shots/07-plan-mapping-going-away-filter.png` |
| F4.5 | **"End another plan" is a native select of every continuing plan** (about 989), one plan at a time. | `going-away-panel.ts:41-46` |

### F5 Carrier assignment: no "all plans of this BPL carrier"

| # | Finding | Evidence |
|---|---|---|
| F5.1 | **Rows can only be ticked one by one.** There is no "select all", no "select all filtered", no "select all of this BPL carrier", and no BPL-carrier filter. | `plan-mapping.ts:52-56` |
| F5.2 | **A mixed selection gives a dead end.** The bar says "Select plans of one BPL carrier to assign them together", but offers no way to narrow the selection. | `shots/06-plan-mapping-mixed-selection.png`; `plan-mapping.ts:40-46`; `plan-mapping.facade.ts:93-98` |
| F5.3 | **The backend already does the right thing:**<br>- one `PATCH /v1/plans` call assigns the carrier to all plans or none;<br>- it refuses a carrier not mapped to every plan's BPL carrier (400 `carrier-not-allowed`, with the rejected plans);<br>- it updates the base mapping carrier too (AC-15).<br>Only the UI is missing. | `try8082.out` (AE-1102 with KP-1153 to Aetna Texas gives 400, `plans: [KP-1153]`); `PlanMappingServiceImpl.java:79-83,119-135` |

### Other findings the redesign touches

| # | Finding | Evidence |
|---|---|---|
| F6 | **BR-15 carrier change is not handled.** 10 continuing plans whose BPL carrier changed (EyeMed to VSP, Guardian to MetLife) load as CONTINUING with no warning and keep their 2026 offering carrier. BPL-05 compares only benefit type, situs and category. | `SCENARIO-Q1-2027.md` "Known gap"; TDD 8.1.3; PRD BR-15, OI-19 |
| F7 | **A mistaken offering carrier cannot be removed.** Setup #1 has "aetna" (0 plans) next to "Aetna Illinois" and "Aetna Texas", and "Osacar 2" for Oscar Health. A rename is possible; removal is not. FND-04 ignores case but not near-duplicates. | `data/oc.json`, `data/bpl.json` |
| F8 | **A large load-summary JSON comes with every setup read on the Overview tab.** It holds every plan's classification: 64 KB for setup #1. It is acceptable, but the new tiles should use the plan list the screen already loads. | `data/setup1.json` |

---


## 3. Decisions (all decided)

The user decided every option on 29-Nov-2026: DD-1 in D-27, DD-2 to DD-10 in D-28. Each one took the recommended option, except DD-5, where the user took (a) now and (b) after a data-model review, and DD-10, where the user took (b) bulk (Q-17: SMEs receive base plan corrections for dozens of plans each year).

| DD | Question | Decided option | What it means for the build | Rejected options |
|---|---|---|---|---|
| DD-1 | End date of going-away plans | **a.** BR-07 and BR-02 unchanged | Confirmed plans end on the last day of the current plan year (31 Dec 2026 for setup #1), at activation. The screen shows that date read-only per plan, with bulk Confirm and bulk Keep (one reason for all selected). No user-entered end dates. | b. earlier end date with a reason; c. other |
| DD-2 | Creating benefit types in Phase 02 | **b.** Create a BSS benefit type as a mapping target | "Create a BSS benefit type and map to it" in the Map dialog, and a "+ New benefit type" button on the card. Uses `POST /v1/benefit-types` (A7). PRD FR-07 changes (section 10). | a. no create; c. full maintenance |
| DD-3 | Unresolved plans shown during Phase 02 | **a.** Phase 03 information | Grey column "Without a carrier (Phase 03)" and an information line. Only FND failures are red. | b. block Phase 02; c. hide |
| DD-4 | Completing Phase 03 re-runs the Phase 02 rules | **a.** Yes | `Stage.P03` selects rules tagged P02 or P03 (X1). PRD FR-14 and FR-22 change (section 10). | b. re-check only at Phase 04 |
| DD-5 | BR-15 carrier change on a continuing plan | **a now; b after a data-model review** | Now: the load records issue CARRIER_CHANGED, BPL-05 reports it as a warning (also in Phase 03), the plan list returns `previousBplCarrier`, and the plan keeps its offering carrier. A "Carrier changed" tile shows these plans as information. Later (b): a data-model review of a second dated plan row, then PLN-08 and the assignment. | c. going away plus a new plan |
| DD-6 | Renamed plans: "accept names" | **a.** No separate accept step | Completing Phase 03 is the recorded acceptance. The Renamed view shows current and new name. | b. "Mark reviewed" flag and NAM-02 |
| DD-7 | API shape for bulk going-away decisions | **a.** `PATCH /v1/setup-requests/{id}/going-away` | One request, all or nothing (A1). | b. UI loops the item PATCH; c. field on `PATCH /v1/plans` |
| DD-8 | Loading 1,100 to 3,000 plans | **a.** Client loads every page | Done in WO-10 (U1). Filters, sort and paging run in the browser. | b. server-side paging with facets |
| DD-9 | Removing a mistaken offering carrier | **b.** Delete when unused | `DELETE /v1/offering-carriers/{id}` (A8). PRD FR-08 changes. | a. rename only |
| DD-10 | Base plan corrections in bulk | **b.** CSV upload and bulk edit of selected rows | A Base mappings tile and view, "Bulk update base plans…" (CSV, per-row results) and "Set base plan (n)…" for the selected rows (G1, G2). PRD FR-13 changes. | a. inline only |

Other choices settled by the approved mock (WO-10 questions):
- **Similar-name hint** when adding an offering carrier: a name equal to an existing one, ignoring case and spaces, is an error (FND-04). A name that contains another name, or is contained in one ("aetna" and "Aetna Texas"), gives a soft amber hint.
- **No "Class" column** in the All view: the Status chip already shows the class.
- **Going away view:** "Ends on" sits next to "Decision", so it is visible without scrolling.

---

## 4. Interaction design (as approved)

**Visual language.**
- **Components:** the shared read-only grid (`shared/table/data-grid.ts`) with sortable headers, filter funnels (`header-filter.ts`) and the pager "1 – 50 (of N)"; the area tiles of the home page and the Overview tab; the cards and chips of the setup pages.
- **Look:** light, calm and elegant (D-18).
- **Colours:** red only for blocking items, amber for decisions waiting and warnings, blue for information.
- **Setup header:** unchanged. The existing header with the phase cards (`pages/setup/phase-tracker.ts`) stays; only "Complete Phase 0n" in it changes (section 4.1). The redesign changes only the Benefit types and carriers and Plan mapping tabs.

### 4.1 Shared pieces for both phases

**Blocker panel** (new shared component `app-blocker-panel`, built on `shared/check-list.ts`):
- **Where:** at the top of the Benefit types and carriers and Plan mapping tabs, under the tab bar.
- **Data:** `GET /v1/setup-requests/{id}/reports/checks?phase=P02|P03` (A5). With DD-4, the P03 answer also holds the Phase 02 (FND) checks.
- **When it runs:** when the tab opens; one second after every successful change on the tab; when the user presses "Re-check". It shows "Checked 10:42", with a spinner while running (P03: 1.1 to 1.4 s on setup #1).
- **Content:**

  | State | Shows |
  |---|---|
  | Blocking failures | A red header "3 checks block Phase 03", then one line per failing blocking check: rule ID, title (`description`), the number of rows, and a link "Show 7 plans". |
  | Errors | A rule that could not run (ERROR) is listed as blocking, with "Rule could not run: ask an Admin". |
  | Passing checks and warnings | Collapsed: "9 blocking checks pass · no warnings". Warnings that fire (for example BPL-05 carrier changed, PLN-03) are listed amber inside, with their links. |
  | All pass | A green line "All Phase 03 checks pass". |
- **Links:** rows with `planCode` filter the work table to exactly those plans (filter chip "PLN-01: 7 plans ×"); `bplCarrier` rows filter the Phase 02 carriers table; an FND check shown on the Plan mapping tab links to the Benefit types and carriers tab (rule ID prefix, `setup-tabs.ts tabOfRule`).
- **Phase 03 preview in Phase 02:** Benefit types and carriers shows a quiet line "Next: Phase 03 will need 7 plans without a carrier and 50 going-away decisions. These do not block Phase 02." (from `checks?phase=P03`, which answers in Phase 02 too). Information only (DD-3).

**"Complete Phase 0n" in the setup header** (`setup-shell.ts`, X2):
- Disabled while the latest blocker-panel result for the current phase has a blocking FAIL or ERROR, with "Blocked by 3 checks · see why" next to it (the link scrolls to the panel, or opens the tab that holds it).
- Enabled when the checks pass, with "All Phase 03 checks pass". A confirm dialog says the server runs the checks again. The server gate stays authoritative: if the data changed meanwhile, the existing 422 dialog still appears.
- Before the first check result the button reads "Check and complete": it runs the checks, then completes only if they pass.
- Hidden for the Viewer role.

**Detail drawer** (new shared `app-side-drawer`): a right-hand drawer, 480 px wide, that replaces the edit modals; the table and its selection stay visible behind it; Esc closes it and focus returns to the row.

### 4.2 Phase 02: Benefit types and carriers

```
[ Blocker panel: "1 check blocks Phase 02 — FND-02: BPL carrier Oscar Health has no offering carrier  [Show]" ]
[ Information: "Next: Phase 03 will need 7 plans without a carrier · 50 going-away decisions. These do not block Phase 02." ]

Carriers                                                                        [ + Offering carrier ]
  ▸ | BPL carrier ▾▿ | Status ▾▿          | New plans | Without a carrier (Phase 03) | Offering carriers                              |
  ▸ | Oscar Health   | Not mapped (red)   |    15     |   15 (grey)                  | —                                              | [Add offering carrier]
  ▾ | Aetna          | Mapped (3) (green) |     3     |    3 (grey)                  | Aetna Illinois · Aetna Texas · aetna (0 plans) | [Add offering carrier]
        Aetna Texas   12 plans  No earlier names  0 availability rows   Rename · Availability
        aetna          0 plans  No earlier names  0 availability rows   Rename · Availability · Remove

Benefit types                                 Show [ All | New in BPL ]       [ + New benefit type ]
  Code | Name           | Source                        | Plans in setup | Uses               | Action
  VIS2 | Vision Plus    | New from BPL (blue)           |       4        | VIS2 (kept as new) | [Map to…]
  VISP | Vision Premium | Created in this setup (grey)  |       0        | —                  |
  VIS  | Vision         | In BSS (grey)                 |      11        | —                  |
```

**Carriers:**
- Header filters: text on BPL carrier, values on Status. "Not mapped" (red) is FND-02; "Without a carrier (Phase 03)" is grey (DD-3) with the foot note "assign these plans in Plan mapping; they do not block Phase 02".
- **Add offering carrier** (drawer): BPL carrier pre-filled and read-only when opened from a row, otherwise a select; name (unique, checked as the user types, FND-04, with the similar-name hint of section 3); optional exclusive medical plan (FR-08). After saving, the toast says how many plans without a carrier got a suggestion (BR-09). `POST /v1/offering-carriers`.
- **Rename** (drawer): the new name starts on the plan-year start date; the old name stays in the history (BR-03). `PATCH /v1/offering-carriers/{id}`.
- **Availability** (drawer): rows in effect on the plan-year start date; add a row; delete a row; "Upload ZIP availability…" opens the existing CSV upload with per-row results (FR-35).
- **Remove** (DD-9): shown only for a carrier with 0 plans. A confirm dialog: "aetna has no plans, base mappings, availability, carrier rules or bundle plans. The removal is audited." `DELETE /v1/offering-carriers/{id}?setupRequestId=` (A8). A 409 `carrier-in-use` shows the counts from `references` (for example carrier rules, which the plan count does not show).

**Benefit types:**
- "Show: New in BPL" filters to the types added by this load. Source chips: "New from BPL" (blue), "Created in this setup" (grey), "In BSS" (grey).
- **Map to…** (dialog, new BPL types only): "Keep VIS2 as a new type"; "Map to VIS – Vision" for each BSS type that is not itself mapped (FND-03); "Create a BSS benefit type and map to it" (DD-2) with code (2 to 10 capital letters or digits), name and optional display order. Create-and-map is `POST /v1/benefit-types?setupRequestId=` then `PATCH /v1/benefit-types/VIS2?setupRequestId=` with `mappedBenefitTypeCode` (A7). The setup's plans of that type follow the mapping (AC-11).
- **+ New benefit type** (DD-2): the same create fields without the mapping.

### 4.3 Phase 03: Plan mapping (one work screen)

```
[ Blocker panel: 3 checks block Phase 03 — PLN-01 Every new plan has an offering carrier (7) [Show 7 plans]
                                           BAS-01 Every new plan has a base plan mapping with a carrier (7) [Show 7 plans]
                                           PLN-05 Every going-away proposal is decided; kept plans have a reason (50) [Show 50 plans]
                                           Checked 10:42 [Re-check] ]

[ Tiles ]  Unresolved 7   Going away 50        Renamed 40        New 124          Continuing 949   Base mappings 124    Carrier changed 10
           need a carrier 50 to decide ·       new names from    7 without a      nothing to do    base plans of the    keep their current
                          end 31 Dec 2026      1 Jan 2027        carrier                           new plans            carrier (warning)

[ Toolbar ]  Search plan ID or name …   Unresolved · 7 plans   [PLN-01: 7 plans ×] Clear filters   Show all 1,163 plans
             (Base mappings view: [Bulk update base plans…])   Select all of BPL carrier [Choose… ▾]   Rows 50 ▾
[ Bulk bar, when a selection exists ]  12 selected · All 12 are new plans of Aetna   Assign offering carrier [Aetna Texas ▾] [Assign to 12]   Clear selection
[ Work table: ☐ | Plan ID ▾▿ | Name ▾▿ | Benefit type ▾▿ | Offering carrier ▾▿ | Region ▾▿ | Status ▾▿ | view-specific columns | › ]
                                                                                              1 – 50 (of 124)  ‹ ›
```

**Data:** the full plan list from `GET /v1/plans?setupRequestId=&size=1000&include=regions,baseMapping`, every page (DD-8, done in U1); the going-away list from `GET /v1/setup-requests/{id}?include=goingAway`; the offering carriers from `GET /v1/offering-carriers?setupRequestId=` (names for the carrier column and the per-BPL-carrier selects). Tile counts come from the loaded list, so they always equal the table.

**Tiles** (same component as the Overview tiles), in this order:

| Tile | Counts | Line under the count | Tone |
|---|---|---|---|
| Unresolved | new plans without an offering carrier | "need a carrier", or "every new plan has a carrier" | red when above 0 (blocking) |
| Going away | going-away entries | "n to decide · end 31 Dec 2026", or "all decided · …" | amber while any is pending |
| Renamed | continuing plans with a new name, not going away | "new names from 1 Jan 2027" | blue |
| New | new plans | "n without a carrier" | neutral |
| Continuing | continuing plans, not going away | "nothing to do" | muted |
| **Base mappings** (DD-10, the seventh tile with Carrier changed) | new plans (their base plan mappings) | "base plans of the new plans" | blue |
| **Carrier changed** (DD-5 a) | continuing plans with `previousBplCarrier`, not going away | "keep their current carrier (warning)" | amber when above 0, muted at 0 |

- Clicking a tile sets the view, and the tile shows as pressed (`aria-pressed`). Clicking it again returns to All.
- **Default view:** the first of Unresolved, Going away (only while a decision is pending), Renamed, New that has plans; otherwise All.
- The blocker-panel links set the matching view and a rule filter chip.

**Work table** (new shared component `app-work-grid`, section 4.4):
- Page size 50, with a choice of 25, 50 or 100. One line per row: names are cut with an ellipsis and shown in full on hover and in the drawer. About 15 rows fit on a screen.
- **Common columns (approved):** Plan ID (monospace) · Name ("Current name" in the Renamed view) · Benefit type · Offering carrier · Region · Status ("Decision" in the Going away view).
  - **Region** replaces Situs: the plan's regions in effect on the plan-year start date (`include=regions`), as small tags. Situs stays in the drawer.
  - **No Suggestion column** and **no BPL carrier column.** The BPL carrier stays in the drawer, in the toolbar selector "Select all of BPL carrier" (limited to the current view, with counts), and in the bulk-bar summary and "Keep only …" buttons. The suggestion source stays in the plan's audit entry.
  - **Offering carrier** of a new plan (edit roles, Phase 03): a compact select of that BPL carrier's offering carriers only (FR-10); an unresolved plan shows a red "Unresolved" chip next to "Assign…", never an empty box. Read-only states show the carrier name, or the red chip.
- **Header filters:** text "contains" on Plan ID, Name, Region and the text columns of a view (base plan code and descriptions, new name, reason); value lists on Benefit type, Offering carrier (including "(none)"), Status, Source, Decided by and BPL carrier change. Sort on every column.
- **View-specific columns:**

  | View (tile) | Extra columns | Row action (drawer) |
  |---|---|---|
  | Unresolved, New | Base plan code; Base description (FR-13) | Edit new plan: offering carrier (only that BPL carrier's), name, category, flags, associated plan (type-ahead after two characters, not a select of every plan), regions, base plan code, base plan description, offering plan description; plan ID, quarter, benefit type, BPL carrier, situs and dates read-only (FR-11, FR-13, AC-16, AC-18) |
  | Going away | Decision (Pending / Confirmed / Kept); **Ends on**: "31 Dec 2026" for Confirmed, "—" otherwise (read-only, DD-1); Source (No longer in BPL / Ended manually); Reason; Decided by (user and date) | Decide one plan (Pending, Confirm, Keep with a reason); "Remove from going away" for a manual entry |
  | Renamed | New name (from 1 Jan 2027) | Correct the new name, or "Keep the current name" (the plan becomes continuing) (FR-12, DD-6) |
  | Continuing | — | End this plan (manual going away, with a reason) |
  | **Base mappings** (DD-10) | Base plan code; Base plan description; Offering plan description | as New |
  | **Carrier changed** (DD-5 a) | BPL carrier change ("EyeMed → VSP": `previousBplCarrier` → `bplCarrier`) | Read-only notice: "The BPL carrier changed from EyeMed to VSP. The plan keeps its offering carrier until carrier changes are handled (BR-15, open item OI-19)." Plus "End this plan", as Continuing. |
  | All | — (the Status chip shows the class) | as per the row's class |

**Selection** (the fix for F5):
- A checkbox on every row (edit roles, Phase 03 only); the header checkbox selects the current page; Shift-click selects a range.
- After a page is selected: "All 50 plans on this page are selected. Select all 124 plans that match the filters".
- The selection is kept as plan codes, so it survives paging, sorting, filtering and view changes. "12 selected (3 not in this view)" makes hidden selections visible.
- "Select all of BPL carrier [▾]" in the toolbar adds every plan of that BPL carrier in the current view and filters.

**Bulk bar.** The actions depend on the selection. Every action shows the count and a confirm with up to 5 example plan codes; every action is one request, all or nothing, and a refusal lists the plans from `plans`.

| Selection | Actions | Request |
|---|---|---|
| New plans of **one** BPL carrier | Assign offering carrier [that BPL carrier's offering carriers] → "Assign to n". In the Base mappings view also "Set base plan (n)…". | `PATCH /v1/plans?setupRequestId=` `{ planCodes, changes: { offeringCarrierId } }` (AC-15) |
| New plans of **several** BPL carriers | Assign disabled, with the reason "the selection has 2 BPL carriers: Aetna (3), Kaiser Permanente (2). An offering carrier belongs to one BPL carrier (FR-10)"; buttons "Keep only Aetna (3)", "Keep only Kaiser Permanente (2)". In the Base mappings view "Set base plan (n)…" still works. | none |
| New plans, Base mappings view: **Set base plan (n)…** (DD-10) | Dialog: one base plan code and one base plan description for all, both required | `PATCH /v1/plans?setupRequestId=` `{ planCodes, changes: { baseMapping: { basePlanCode, basePlanDescription } } }` (G2) |
| Going-away entries | **Confirm (n)**: "n plans end on 31 Dec 2026, the last day of the current plan year, at activation". **Keep (n)…**: one reason for all, required (BR-07, AC-17). **Reset to pending**. **Remove from going away (n)** only when all are manual entries. | `PATCH /v1/setup-requests/{id}/going-away` (A1); Remove: `DELETE .../going-away/{code}` once per entry |
| Continuing, renamed or carrier-changed plans | **End plans (n)…**: one reason, required; they end on 31 Dec 2026 at activation and appear in the Going away view as Confirmed (BR-07, FR-12) | `POST /v1/setup-requests/{id}/going-away` `{ planCodes, reason }` (A2) |
| Mixed kinds | "No action fits every selected plan", with "Keep only new plans (n)", "Keep only going-away plans (n)" and similar buttons | none |

**Bulk update base plans (CSV)** (DD-10, Base mappings view, edit roles, Phase 03):
- "Bulk update base plans…" in the toolbar opens a drawer: columns `plan_code, base_plan_code, base_plan_description`; applies to the new plans of this setup, from the plan-year start date; a file input (`.csv`).
- The result shows chips "n accepted · n skipped · n rejected", a table Line · Plan ID · Result · Reason, and "Download results" (the same call with `Accept: text/csv`). It reuses `shared/upload-results.ts`.
- `POST /v1/uploads?target=base-mappings&setupRequestId=` (G1). After an upload with accepted rows, the list and the checks reload.

**Read-only states:** with the Viewer role, before Phase 03, or while the setup is AWAITING_APPROVAL or ACTIVATING: no checkboxes, no bulk bar, no upload or Complete button; the carrier column shows text; the drawer opens read-only; the existing notice explains why (FR-23).

**Locked or stale data:** a 423 or a 409 `stale-update` reloads the list and keeps the selection.

**What goes away:** the separate base plan table (`base-mapping-table.ts`, replaced by the Base mappings view), the going-away side panel (`going-away-panel.ts`) and the four edit modals. Their content moves into the views and the drawer. Nothing in FR-10 to FR-13 is lost.

### 4.4 Components the engineers build

| Component | What it is | Based on |
|---|---|---|
| `app-work-grid` (shared/table) | Grid with an optional selection column (by row id, across pages), cell templates (chip, select, tags, link), a row action, page size choice and the filter-chip row. Client-side filtering, sort and paging over the full row set. | `table.model.ts` (`applyFilters`, `sortRows`, `distinctValues`) and `header-filter.ts`, unchanged. `data-grid.ts` stays the read-only grid of the read screens. |
| `app-blocker-panel` (shared) | Checks of one phase, with links that emit `{ planCodes }`, `{ bplCarrier }` or a tab | `check-list.ts`, labels |
| `app-summary-tiles` (shared) | Clickable count tiles | Overview tiles, `area-tile.ts` |
| `app-side-drawer` (shared) | Drawer replacing the modals | `modal.ts` (focus trap, Esc) |
| `app-bulk-bar` (pages/setup) | Actions computed from the selection | none |
| `app-base-upload` (pages/setup) | The base plan CSV drawer content | `upload-results.ts` |
| `PlanMappingFacade` | Holds the full plan list (DD-8), going-away list, carriers, view, filters, selection and checks; bulk calls | existing facade |
| `FoundationFacade` | Adds checks, create benefit type (DD-2), remove carrier (DD-9) | existing facade |
| `SetupFacade` / `setup-shell.ts` | The Complete button state from the latest check result (X2) | existing |
| API services | `SetupRequestApi.checks(id, phase)`; in `SetupPlanApi` a bulk decide, `addGoingAway(planCodes, reason)` and a bulk change; `BenefitTypeApi.create`; `CarrierApi.remove`; a base-mappings method in `UploadApi` | existing `core/api/*.api.ts` |

The backend follows controller → service → DAO → repository and the UI follows page → facade → API service, as in `coding-standards.md` (A2, N9).

---

## 5. API changes (applied to `docs/api/openapi.yaml` v1.1)

These follow decision D-25: reuse resources, add fields or filters, and add a new endpoint only with a written reason. **No new path; two new methods on existing paths; 44 operations.** The change log is in `docs/api/API design.md` section 12. Redocly lint: valid, no errors, no warnings.

| # | Change | Operation (`operationId`) | Decision | Reason |
|---|---|---|---|---|
| A1 | Bulk decision: `GoingAwayBulkDecision { planCodes[1..], decision: CONFIRMED\|KEPT\|PENDING, reason? }`. KEPT needs a reason (400 `reason-required`). Unknown codes: 404 with `plans`. All or nothing. 200 with the whole list. | new `PATCH /v1/setup-requests/{id}/going-away` (`decideGoingAwayPlans`) | DD-7 a | Principle 3: bulk PATCH on the collection, as `PATCH /v1/plans`; one transaction and one write of the JSON list |
| A2 | `GoingAwayCreate { planCodes[1..], reason }` instead of `{ planCode, reason }`. All or nothing; 409 `duplicate` and 400 list the plans in `plans`. | `POST .../going-away` (`addGoingAwayPlan`) | DD-7 a | Same resource, a list instead of one item; the UI is the only caller and changes in the same slice |
| A3 | PENDING accepted (reset) | `PATCH .../going-away/{code}` (`decideGoingAwayPlan`) | DD-7 a | The contract and the service disagreed (`PlanMappingServiceImpl.java:219`) |
| A4 | `CheckResult`: `description` is the rule title; rows name their record with `planCode`, `bplCarrier`, `carrierId` or `benefitTypeCode` | schema only | — | Stable link targets without a new field |
| A5 | `checks` documented for the blocker panel: every check of the phase, passing ones included; P03 includes the P02 rules | `GET .../reports/{kind}` (`getSetupReport`) | DD-4 a | Exists; the UI uses it again (reverses WO-02 A4) |
| A6 | No change: the UI reads every page with `size=1000&include=regions,baseMapping` | `GET /v1/plans` | DD-8 a | Two calls at setup #1 (0.13 s, 730 KB, measured 29-Nov on 8080) |
| A7 | `setupRequestId` required; `BenefitTypeCreate` requires `code` (`^[A-Z0-9]{2,10}$`) and `name` | `POST /v1/benefit-types` (`createBenefitType`) | DD-2 b | Audit against the setup (BR-12), the Phase 02 edit rule and 423 (FR-23); no UI caller today, so nothing breaks |
| A8 | Remove an unused carrier: 204; 409 `carrier-in-use` with `references` per table; 423; audited | new `DELETE /v1/offering-carriers/{id}` (`removeOfferingCarrier`) | DD-9 b | Same resource, a new method |
| A9 (reduced) | `Plan.previousBplCarrier` (setup scope; null unless a continuing plan's BPL carrier changed) | schema `Plan` | DD-5 a | The Carrier changed tile and column need it. The rest of A9 (filter, assignment) waits for DD-5 b |
| G1 | `target=base-mappings`: columns `plan_code`, `base_plan_code`, `base_plan_description`; the setup's new plans only; per row ACCEPTED, SKIPPED (no change) or REJECTED with the reason | `POST /v1/uploads` (`uploadCsv`) | DD-10 b | Same upload resource, a new target |
| G2 | `PlanBulkChange.changes` takes `offeringCarrierId`, `baseMapping { basePlanCode, basePlanDescription }`, or both; new plans only; all or nothing | `PATCH /v1/plans` (`bulkChangePlans`) | DD-10 b | Same bulk PATCH |
| — | `Problem.plans` (codes that blocked an all-or-nothing request) and `Problem.references` (`carrier-in-use`); `Issue.code` CARRIER_CHANGED; `Conflict` adds `carrier-in-use` | schemas | — | The UI lists the blocking plans; the service already sends `plans` for `carrier-not-allowed` |

**Behaviour the backend engineer implements with these deltas:**
- **A1, A2:** one audit entry per plan (`going_away_plans`, CREATE or UPDATE, before and after), as the item operations do. A2 entries get source MANUAL, decision CONFIRMED, `decidedBy` and `decidedAt`, and classification GOING_AWAY in the load summary, as today's single POST. Each plan must be an active open-ended plan of the quarter and not a new plan of the setup (400 `validation-failed` with `plans`).
- **A8:** "unused" means no row on any date in `offering_benefit_plan` (any quarter), `offering_base_benefit_plan_mapping`, `offering_carrier_availability`, `carrier_rule` or `bundle_plan`. The carrier's `offering_carrier_name` rows are deleted with it. The audit entry (DELETE) holds the carrier and its names. Phase 02 edit rule, as create and rename.
- **G1:** a new `UploadTarget.BASE_MAPPINGS("base-mappings", "offering_base_benefit_plan_mapping")` with its own row handler (Strategy, P10), Phase 03 edit rule. Row rules as in the contract. The mapping row that starts on the plan-year start date changes in place (it belongs to a new plan, so there is no earlier row to end); the mapping carrier and the offering plan description stay. One audit entry per accepted row (UPLOAD).
- **G2:** for `baseMapping`, the same update as the single-plan `PATCH /v1/plans/{code}` `baseMapping`, for every listed plan, in one transaction; one audit entry per plan. Reads and writes are set-based (one query for the plans, one for the mappings, batched updates; P12).
- **DD-5 a (R3):** at load, a continuing or renamed plan whose BPL carrier (snapshot) differs from the `bpl_carrier` of its current offering carrier gets issue CARRIER_CHANGED, message "BPL carrier changed from EyeMed to VSP; the plan keeps its offering carrier (BR-15)". CARRIER_CHANGED joins the load issues that a re-pull rebuilds (`LoadServiceImpl.LOAD_ISSUES`). `Plan.previousBplCarrier` is computed on read for the setup scope from the same comparison (one carrier query for the page, no per-row query). One support method serves both, so the rule lives in one place.

**Data model:** no table change (R1). Going-away decisions stay in `setup_request.going_away_plans` (JSON); the carrier-change issue is part of the load summary JSON. The v4 DBML and `docs/BSS Database Review.md` do not change. DD-5 (b) needs a design-db review first (R2: a second dated row of the same plan in a quarter, activation, CMP-01 and REC-04).

---

## 6. Exit-check changes (decided)

| # | Change | Rule(s) | Phase | Source | Owner |
|---|---|---|---|---|---|
| X1 | (DD-4) Completing Phase 03, and `checks?phase=P03`, also run the Phase 02 rules: `Stage.P03.tags() = {P02, P03}` | FND-01 to FND-06 (blocking), FND-07 (warning) | 03 | FR-14, FR-22 (changed, section 10); TDD 8.1.7 | backend (B2) |
| X2 | The UI disables "Complete" while the latest check of the current phase has a blocking FAIL or ERROR (section 4.1). The server gate is unchanged. | all | 02, 03 (04 may follow) | FR-21 (changed, section 10) | UI (U4) |
| X3 | (DD-5 b, later) New PLN-08 | PLN-08 | 03, 04 | BR-15 | after the data-model review |
| X4 | PLN-03 matches the same plan in the other quarters of the exchange by benefit type and plan description (BR-14), not by plan code | PLN-03 (warning) | 03 | BR-13, BR-14 | backend (B2), section 9 |
| X5 | FND-07 "When": the library keeps P02 and P03 (the warning is useful after carrier assignment); the PRD Appendix B is aligned to "02, 03". With X1, P03 would select it anyway. | FND-07 (warning) | 02, 03 | PRD Appendix B (changed, section 10) | tech lead (PRD) |

Which rules gate which phase after X1:

| Phase completion | Blocking rules that must pass |
|---|---|
| Phase 02 | FND-01 to FND-06 |
| Phase 03 | FND-01 to FND-06; BPL-04, BPL-06, BPL-07; PLN-01, PLN-02, PLN-04, PLN-05; NAM-01; REG-01; BAS-01 to BAS-03 |
| Phase 04 | as today: the Phase 02, 03 and 04 rules (FR-22), then full validation |

---

## 7. Slice plan (refreshed)

Each slice can be built, run and checked on its own. **Done:** U1 (load every plan, WO-10). Backend slices come first where a UI slice needs them; each agent builds in the order shown. Actions are tried on a scratch copy, never on the user's setup on 8080.

**Backend (backend-engineer):**

| Order | Slice | Content | Depends on | Done when |
|---|---|---|---|---|
| 1 | **B1 Bulk going away** | A1, A2, A3 (controller, service, DAO); audit per plan | none | 50 decisions in one request, all or nothing; KEPT without a reason gives 400; PENDING resets; POST with 3 plans adds 3 CONFIRMED manual entries; a duplicate gives 409 with `plans` |
| 2 | **B2 Exit checks and rule library** | X1 (`Stage.P03`); the rule changes of section 9 (PLN-03 with the new `:other_q` parameter, BPL-05 stages and title, plain wording, comments) in `rules.yml`; section 9.3 for existing databases | none | `checks?phase=P03` on setup #1 lists FND-01 to FND-07 too; no rule title or problem text says "S"; the new PLN-03 passes the SQL guard and runs on setup #1 |
| 3 | **B3 Bulk base plans** | G1 (`base-mappings` upload target), G2 (`baseMapping` in the bulk PATCH) | none | The mock's sample file (8 rows) gives 3 accepted, 1 skipped, 4 rejected with the reasons of the contract; a bulk PATCH of 2 new plans changes both mappings, and a list with one continuing plan changes none |
| 4 | **B4 Benefit types and carriers writes** | A7 (benefit type create), A8 (carrier removal) | none | On a scratch copy "aetna" (0 plans) is removed (204); a used carrier gives 409 `carrier-in-use` with counts; create without `setupRequestId` gives 400; code "vi" gives 400 |
| 5 | **B5 Carrier change warning** | DD-5 a: issue CARRIER_CHANGED at load, BPL-05 reports both issue codes, `Plan.previousBplCarrier` | B2 (BPL-05 stage and title) | After a re-pull of a scratch copy of setup #1, the 10 scenario plans (`SCENARIO-Q1-2027.md`) carry `previousBplCarrier` and appear as BPL-05 warnings in `checks?phase=P03` |

**UI (ui-engineer):**

| Order | Slice | Content | Depends on | Done when |
|---|---|---|---|---|
| 1 | **U2 Shared components** | `app-work-grid`, `app-blocker-panel`, `app-summary-tiles`, `app-side-drawer`; `SetupRequestApi.checks()` (A5) | none | Components used by U3 to U6; keyboard and focus checks (Esc, focus return, `aria-pressed`, `aria-sort`) |
| 2 | **U3 Phase 03 work screen** | Section 4.3 for the Unresolved, Going away, Renamed, New, Continuing and All views: five tiles (the other two come with U5 and U6), the approved columns, selection, bulk bar (assign, going-away bulk, end plans), drawer; remove the side panel, the base table and the modals | U2, B1 | AC-15, AC-16, AC-17, AC-18 and AC-19 walk-through on setup #1 data; no page taller than two screens; no BPL carrier, Situs or Suggestion column |
| 3 | **U4 Gate in the shell and the Phase 02 redesign** | X2; section 4.2 including create benefit type (DD-2) and Remove carrier (DD-9); DD-3 wording; the Overview "What needs attention" grouped by phase with severity | U2, B4 (B2 for the FND checks at P03) | Complete disabled with the reason; AC-11, AC-12 and AC-14 walk-through; on a scratch copy VISP is created and VIS2 mapped to it, and "aetna" is removed |
| 4 | **U5 Base mappings view and CSV** | The Base mappings tile and view, "Set base plan (n)…", the "Bulk update base plans…" drawer with results and download (DD-10) | U3, B3 | The sample file shows 3 accepted, 1 skipped, 4 rejected; a bulk set on 2 plans updates both rows; the BAS checks re-run |
| 5 | **U6 Carrier changed tile and view** | The Carrier changed tile, view, column and drawer notice (DD-5 a) | U3, B5 | The 10 scenario plans show "EyeMed → VSP" and similar; the tile is amber; no assign action on them |

**Later, not in this plan:** DD-5 (b): a design-db review by the solution-architect (a second dated row of the same plan in a quarter), then PLN-08, the assignment of a carrier of the new BPL carrier, and the activation change (backend, then UI).

---

## 8. Traceability

| Requirement | Design section | Component / endpoint | Rule |
|---|---|---|---|
| FR-07, BR-08, AC-11 | 4.2 Benefit types; DD-2 | `FoundationFacade`; `GET`, `POST` (A7), `PATCH /v1/benefit-types` | FND-01, FND-03 |
| FR-08, BR-09, AC-12, AC-13 | 4.2 Carriers; DD-9 | `/v1/offering-carriers…` including `DELETE` (A8), `/bpl-carriers`, `/uploads?target=carrier-availability` | FND-02, FND-04 to FND-07 |
| FR-09, AC-14 | 4.1, 6 | blocker panel; `reports/checks?phase=P02`; transitions | FND-01 to FND-06 |
| FR-10, AC-15 | 4.3 Selection, Bulk bar | `app-work-grid`, `app-bulk-bar`; `PATCH /v1/plans` `offeringCarrierId` | PLN-01, PLN-02, BAS-02 |
| FR-11, AC-16 | 4.3 drawer (New) | `PATCH /v1/plans/{code}` | REG-01, PLN-04 |
| FR-12, BR-05, BR-07, AC-17 | 4.3 Going away, Renamed, Continuing views; DD-1, DD-6, DD-7 | `PATCH` (A1, A3), `POST` (A2) and `DELETE .../going-away` | PLN-05, NAM-01 |
| FR-13, AC-18 | 4.3 Base mappings view and CSV; DD-10 | `PATCH /v1/plans/{code}` and `PATCH /v1/plans` `baseMapping` (G2); `POST /v1/uploads?target=base-mappings` (G1) | BAS-01 to BAS-03 |
| FR-14, FR-21, AC-19 | 4.1, 6 | blocker panel; disabled Complete; transitions 422 | FND (X1), BPL-04, BPL-06, BPL-07, PLN, NAM, REG, BAS |
| FR-22, AC-26 | 6 X1 | `Stage.tags()` | FND at P03 and P04 |
| FR-23 | 4.3 read-only states | `requireEditable`; 423 | — |
| FR-35 | 4.2 availability upload; 4.3 base plan CSV | `POST /v1/uploads` | — |
| BR-02, BR-03 | DD-1; 4.3 "Ends on" | — | DAT-03, REC-02 |
| BR-12 | 5 (audit per plan and per row) | audit service | — |
| BR-13, BR-14 | 6 X4; 9.1 | — | PLN-03 |
| BR-15, OI-19 | DD-5 a; 4.3 Carrier changed; 5 A9, R3 | load (issue CARRIER_CHANGED); `Plan.previousBplCarrier` | BPL-05 (PLN-08 later) |

---

## 9. Rule library changes (for the backend engineer, slices B2 and B5)

The backend engineer owns `apps/api-bs-hw-bss-datasetup/src/main/resources/validation/rules.yml`; this section lists the changes and does not edit the file. Every table and column below was checked against the running schema (`db/changelog/001-bss-master-setup.sql` and `002-workflow-additions.sql`), which is what the rules run on. The v4 DBML is the target model and is not built yet.

### 9.1 Rule changes

| # | Rule | Change | Source |
|---|---|---|---|
| RC-1 | (all P02 rules) | No rule change. Code: `Stage.P03.tags()` returns `{P02, P03}`, as P04 returns P02 to P04. Comment at the top of `rules.yml`: "stages: … P02/P03/P04 (phase exit; P03 also runs P02 rules, P04 also runs P02 and P03 rules) …". Javadoc of `Stage` to match. | DD-4, X1, FR-22 |
| RC-2 | PLN-03 | New title, fix and SQL below. New engine parameter `:other_q`: the other OE quarters of the setup's exchange (`Exchanges.otherQuartersOf(q)`), a list bound like `:confirmed` (`'~'` when empty). Add it to `SqlGuard.PARAMETERS`, to `ValidationServiceImpl.context()` and to the parameter comment at the top of `rules.yml` ("`:other_q` other OE quarters of the exchange (list; '~' when none)"). | X4, BR-13, BR-14; the same match as the carrier suggestion (TDD 8.1.4) |
| RC-3 | BPL-05 | Title "Continuing plans whose BPL benefit type, situs, category or carrier differ from BSS"; stages `[LOAD, P03, P05]`, so the warning shows in the Plan mapping blocker panel; fix "Review with BPL. Continuing plans keep their BSS attributes and offering carrier until carrier changes are handled (OI-19, BR-15)". Code: `BuiltInRules` BPL-05 returns the issues ATTRIBUTE_CHANGED **and** CARRIER_CHANGED, each row with `plan_code`, `code` (the issue code) and `issue` (the message). | DD-5 a, R3 |
| RC-4 | FND-07 | No change (stages stay `[P02, P03]`); the PRD is aligned instead (X5). | X5 |

PLN-03, new definition:

```yaml
- id: PLN-03
  area: PLANS
  title: The same plan in the other quarters of the exchange (same benefit type and plan description) has the same carrier and situs
  severity: WARNING
  stages: [P03]
  kind: SQL
  fix: Check the carrier and situs with the other quarter; plans of different quarters have different plan IDs (BR-13)
  sql: |
    SELECT p.offering_benefit_plan_code AS plan_code, o.open_enrollment_quarter AS other_quarter,
           o.offering_benefit_plan_code AS other_plan_code, p.benefit_type_code, p.name,
           p.offering_carrier_id AS carrier_id, o.offering_carrier_id AS other_carrier_id,
           p.situs, o.situs AS other_situs
    FROM offering_benefit_plan p
    JOIN v_offering_benefit_plan_active o
      ON o.open_enrollment_quarter IN (:other_q)
     AND o.benefit_type_code = p.benefit_type_code
     AND UPPER(TRIM(o.name)) = UPPER(TRIM(p.name))
     AND o.end_date >= :s
    WHERE p.setup_request_id = :id
      AND p.offering_carrier_id IS NOT NULL
      AND (COALESCE(o.offering_carrier_id, -1) <> p.offering_carrier_id
           OR COALESCE(o.situs, '') <> COALESCE(p.situs, ''))
    ORDER BY 1, 2
```

Why this shape:
- It matches by benefit type and plan description, trimmed and ignoring case, in the other quarters of the same exchange: BR-14, and the same match the carrier suggestion uses (`PlanRepository.carrierOfSamePlanInOtherQuarter`). The plan code is not compared (BR-13).
- `v_offering_benefit_plan_active` leaves out the plans of another setup that is not activated yet (BR-06).
- New plans without a carrier are left out: PLN-01 already blocks them, and repeating them as warnings adds noise.
- Benefit type is no longer a difference to report, because it is part of the match. The PRD Appendix B already says "same carrier and situs".

Columns used, all in the running schema: `offering_benefit_plan` (`offering_benefit_plan_code`, `open_enrollment_quarter`, `name`, `benefit_type_code`, `offering_carrier_id`, `situs`, `end_date`, `setup_request_id`) and the view `v_offering_benefit_plan_active` (`SELECT p.*` of the same table, changelog 002).

### 9.2 Plain wording instead of "S"

Replace the shorthand in titles, fixes and problem texts; the blocker panel shows the titles to users. The SQL parameters (`:s`, `:s1`) stay.

| Rule | Field | Today | New |
|---|---|---|---|
| (header comment) | `:s`, `:s1`, `:prior_s` | "first day of the new plan year (S)", "S - 1", "S - 1 year" | "first day of the new plan year", "last day of the current plan year (the day before :s)", ":s minus one year" |
| FND-05 | title | Each offering carrier has exactly one name in effect on S | Each offering carrier has exactly one name in effect on the first day of the new plan year |
| NAM-01 | title | Every plan active on S has a name on S, and renamed plans have their new name from S | Every plan active on the first day of the new plan year has a name on that day, and renamed plans have their new name from that day |
| NAM-01 | problem texts | 'No name in effect on S'; 'Renamed plan has no name from S' | 'No name on the first day of the new plan year'; 'Renamed plan has no name from the first day of the new plan year' |
| REG-01 | problem text | 'No region in effect on S' | 'No region on the first day of the new plan year' |
| BAS-01 | title | Every new plan has a base plan mapping in effect on S with a carrier | Every new plan has a base plan mapping with a carrier on the first day of the new plan year |
| BAS-01 | fix | Correct the base plan mapping in Plan mapping › Base plans | Correct the base plan mapping in Plan mapping › Base mappings |
| COH-02 | title | The cohort has the plan year S to plan-year end, and the previous plan year ends on S − 1 | The cohort has the new plan year (first to last day), and the previous plan year ends on the last day of the current plan year |
| COH-02 | problem texts | 'No plan year from S to the plan-year end'; 'An earlier plan year overlaps S'; 'Gap: no plan year ends on S − 1' | 'No plan year from the first to the last day of the new plan year'; 'An earlier plan year overlaps the first day of the new plan year'; 'Gap: no plan year ends on the last day of the current plan year' |
| RUL-01 | title | Exactly one rule set is in effect on S for the cohort | Exactly one rule set is in effect for the cohort on the first day of the new plan year |
| RUL-02 | title | No duplicate rule flag or config key in a rule set on S | No duplicate rule flag or config key in a rule set on the first day of the new plan year |
| RUL-04 | title | No duplicate carrier rule (rule set, carrier, benefit type) on S | No duplicate carrier rule (rule set, carrier, benefit type) on the first day of the new plan year |
| BUN-02 | problem text | 'Bundle not in effect on S' | 'Bundle not in effect on the first day of the new plan year' |
| NAI-01 | title and fix | … cohort bundle in effect on S | … cohort bundle in effect on the first day of the new plan year |
| DIS-03 | title | Each bundle disability option points to an option in effect on S | Each bundle disability option points to an option in effect on the first day of the new plan year |
| DAT-03 | title | Records changed by the setup end on S − 1 or start on S | Records changed by the setup end on the last day of the current plan year or start on the first day of the new plan year |
| REC-02 | title | Every confirmed going-away plan ends on S − 1 | Every confirmed going-away plan ends on the last day of the current plan year |
| REC-03 | title | Every renamed plan shows its new name from S | Every renamed plan shows its new name from the first day of the new plan year |

Found by a search for a stand-alone "S" outside SQL parameters and comments (`rules.yml` lines 118, 240, 246, 252, 265, 279, 333, 339, 343, 346, 352, 362, 386, 445, 539, 543, 607, 679, 757, 766). Code comments that say "S" are not shown to users and may stay.

### 9.3 Reaching existing databases

`RuleSeeder` adds only rules that are not yet in the library; a rule already there changes only through the rule library (a new version, approved by a second Admin, FR-42). So editing `rules.yml` changes new databases only. The local H2 database on 8080 is a file (`target/localdb`) that holds the user's setup #1, so it keeps the old PLN-03, BPL-05 and titles after a restart. RC-1 (`Stage`) and the BPL-05 code of RC-3 take effect at once because they are code. The new BPL-05 stages and title, PLN-03 and the wording need new rule versions in an existing database. How to apply them there is decision W-1 in the WO-11 handover.

---

## 10. PRD, TDD and E2E wording (for the tech lead)

Exact wording for the Word files. Text in **bold** is new; the rest is today's text, shown for placement.

### 10.1 PRD

| Item | New wording |
|---|---|
| Version line | 1.2 · Draft for review · 29 Nov 2026 (Phase 02 and 03 redesign: FR-07, FR-08, FR-12 to FR-14, FR-21, FR-22, BR-15, Appendix B) |
| FR-07 | Benefit types: users see each BPL benefit type marked “in BSS” or “new”, and can map a new one to an existing BSS type**, or create a BSS benefit type (code, name and optional display order) and map the new one to it. Creating a benefit type is recorded (BR-12).** |
| FR-08 | Carriers: users see each BPL carrier with its offering carriers, create offering carriers (unique names) for new or unmapped BPL carriers, rename carriers (history kept), **remove an offering carrier that no plan, base plan mapping, availability row, carrier rule or bundle plan uses (recorded, BR-12),** and manage optional ZIP availability one row at a time or by CSV upload. |
| FR-12 (recommended; not in the work order) | Users decide each going-away proposal (confirm or keep with reason)**, one plan at a time or many at once with one reason for all kept plans,** add manual going-away plans (with reason**, one or many at once**), and review or correct renamed plans’ new names. **Confirmed plans show their end date, the last day of the current plan year.** |
| FR-13 | Users review and correct each new plan’s base plan code and base and regional descriptions**: one plan at a time, for many selected plans at once (one base plan code and description for all), or by CSV upload (plan code, base plan code, base plan description) with a result per row: accepted, skipped (no change) or rejected with the reason.** |
| FR-14 | Exit “All plans mapped”: the blocking **Benefit types and carriers,** BPL, plan, name, region and base-plan rules (**FND,** BPL, PLN, NAM, REG, BAS) pass. |
| FR-21 | A user completes a phase with “Mark phase complete”. **The phase screen shows the phase’s checks before that, and “Mark phase complete” stays unavailable, with the reason, while a blocking check fails.** If a blocking check **still** fails **when the user completes the phase**, the phase stays open and each failure links to the record to fix (E2). |
| FR-22 | Phases are completed in order. Earlier phases stay editable until review; **completing Phase 03 re-checks Phase 02, and** completing Phase 04 re-checks Phases 02 and 03. |
| BR-15 | (today’s text, then) **Until carrier changes are built (OI-19), the load reports a continuing plan whose BPL carrier changed as a warning (BPL-05), shown again in Phase 03, and the plan keeps its offering carrier.** |
| OI-19, proposed answer | No; warn only (BPL-05)**, including a changed BPL carrier. Handling a carrier change as BR-15 says (end the row, add a new one) follows a data-model review.** |
| Appendix B, BPL-05 | Continuing plans: BPL benefit type, situs**, category and carrier** equal BSS · Warning · Load, **03,** 05 |
| Appendix B, FND-07 | A carrier with plans in a state has availability there (when used) · Warning · 02**, 03** |
| Appendix B, PLN-03 | No change needed. The PRD already says “The same plan (BR-14) in other quarters of the exchange has the same carrier and situs”; the rule library is corrected to match (section 9). |
| Proposed ACs (next free numbers) | **AC-57:** Given new BPL type VIS2. When a user creates BSS type VISP and maps VIS2 to it. Then VISP exists, the setup’s VIS2 plans use VISP, and the creation is recorded. (FR-07) · **AC-58:** Given offering carrier “aetna” with no plans and “Aetna Texas” with plans. When a user removes each. Then “aetna” is removed and recorded; removing “Aetna Texas” is refused with the reason. (FR-08) · **AC-59:** Given 40 new plans. When a user sets one base plan for 12 selected plans, and uploads a base plan CSV with a changed, an unchanged, an unknown-plan and a continuing-plan row. Then the 12 mappings change together; the CSV rows are accepted, skipped, rejected and rejected, each with a reason. (FR-13) · **AC-60:** Given a blocking Phase 03 check fails. When the user opens Plan mapping. Then the failing check is shown with a link to its plans, and “Mark phase complete” is unavailable with the reason. (FR-21) |

### 10.2 TDD

| Section | New wording |
|---|---|
| Version line | 2026.11.29 (Phase 02 and 03 redesign: 8.1.3, 8.1.7, 8.2, 8.5, 10) |
| 8.1.3 Classification, new bullet | **For each CONTINUING or CONTINUING_RENAMED plan whose BPL carrier differs from the bpl_carrier of its current offering carrier → issue CARRIER_CHANGED (BPL-05, warning); the plan keeps its offering carrier (PRD BR-15, OI-19). The plan list returns the old BPL carrier as previousBplCarrier.** |
| 8.1.7, Parameters | (add) **:other_q, the other OE quarters of the setup’s exchange (PLN-03, PRD BR-14).** |
| 8.1.7, Triggers | … phase complete (rules tagged with that phase; **completing Phase 03 also runs the Phase 02 rules, and completing Phase 04 the Phase 02 and 03 rules; the same selection answers GET …/reports/checks?phase=, which the screens run before completion**) … |
| 8.2 row 4 | /setup-requests/{id}/reports/{kind}: validation, reconciliation, cancel, preview, checks?phase= · GET · Reports · checks and preview may run the rule engine; 404 until a stored report exists; **the Benefit types and carriers and Plan mapping screens run checks?phase= to show the checks and keep “Complete” unavailable while a blocking check fails** |
| 8.2 row 5 | /plans (…), PATCH /plans (bulk **carrier assignment, or base plan code and description**), PATCH /plans/{code}?setupRequestId= (…) · GET, PATCH · … · Carrier must map to the plan’s BPL carrier; **bulk changes are all or nothing and apply to new plans only;** key fields read only; … |
| 8.2 row 6 | /setup-requests/{id}/going-away **(POST: one or many plans with one reason; PATCH: many plans with one decision)**, /going-away/{planCode} · POST, PATCH, DELETE · Going-away decisions (read through include=goingAway) · Reason required for KEPT and MANUAL; **bulk requests are all or nothing; PENDING resets a decision; confirmed plans end on the last day of the current plan year** |
| 8.2 row 11 | /benefit-types, /benefit-types/{code} · GET, POST, PATCH · Benefit types; the mapping is a field · Mapped target exists and is not itself mapped; **POST needs setupRequestId; code 2–10 capital letters or digits** |
| 8.2 row 12 | /offering-carriers (…), /offering-carriers/{id} (…), /offering-carriers/{id}/availability, /{availabilityId} · GET, POST, PATCH, DELETE · Carriers, names, ZIPs · Unique name; ZIP 5 or 9 digits; **DELETE /offering-carriers/{id} only when nothing refers to the carrier (409 carrier-in-use)** |
| 8.2 row 23 | /uploads?target=bundle-plans\|carrier-availability**\|base-mappings** · POST (multipart) · CSV uploads · 400 upload-rejected; per-row results as JSON or CSV; **base-mappings: plan_code, base_plan_code, base_plan_description, new plans of the setup only** |
| 8.5, new row | **carrier-in-use · 409 · Removing an offering carrier that a plan, base plan mapping, availability row, carrier rule or bundle plan refers to · This carrier is in use and cannot be removed** |
| 10, replace the rows “Benefit types”, “Carrier mapping and ZIPs”, “Setup plans”, “Going-away and renamed” and “Regional mapping” with two rows | **Benefit types and carriers · 02 · Checks panel (blocking checks with links; Phase 03 preview as information); carriers table (BPL carrier, status, new plans, plans without a carrier as Phase 03 information, offering carriers; add, rename, availability and ZIP CSV, remove an unused carrier); benefit types (map a new type, keep it, or create a BSS type and map to it)** |
| | **Plan mapping · 03 · Checks panel; tiles Unresolved, Going away, Renamed, New, Continuing, Base mappings, Carrier changed; one table (plan ID, name, benefit type, offering carrier, region, status, plus view columns) with column filters, selection across pages and “select all of a BPL carrier”; bulk assign carrier, confirm / keep / reset going-away, end plans, set base plan; base plan CSV upload; detail drawer** |
| 10, row “Setup list / setup page” | Create, filter, phase stepper, issues, history**; “Complete phase” unavailable, with the reason, while a blocking check of the phase fails** |

### 10.3 E2E (found while checking; not in the work order)

| Item | Today | New |
|---|---|---|
| Validation table, row “Phase 02, 03, 04 complete” | Rules of that phase | Rules of that phase**; Phase 03 also re-runs the Phase 02 rules, and Phase 04 the Phase 02 and 03 rules** |
