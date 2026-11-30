# Work order WO-10: Plan mapping plan-cap fix (slice U1) and the mock of the new Phase 02 and 03 screens

| Field | Value |
|---|---|
| Agent | ui-engineer |
| Skill | build-ui (fix), mock-ui |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 29-Nov-2026 |

## Part 1: Fix now (slice U1 of the design; no decision needed)
- **The bug.** Plan mapping loads only the first 1,000 of a setup's plans (`core/api/plan.api.ts:7,23`). On the user's setup #1 (1,163 plans), UH-1164 and UH-1165 cannot be assigned, the tab counts are wrong (5 unresolved instead of 7), and 7 going-away cards show no plan name.
- **The fix.** Load every page, as the design's DD-8 option a says, wherever a screen needs the whole set for a setup: plan mapping, going away, base mappings and the Foundation counts. Keep one shared helper, not copies.
- **Check** against 8080 with **GET requests only**. The user's setup #1 is live data in Phase 03; do not change it. The checks:
  - 1,163 plans load;
  - the unresolved count on the Plan mapping tab equals Overview (7);
  - the going-away cards show plan names.
- `ng build` passes, and `check-standards ui` finds no MUST violations.

## Part 2: Mock for the user's approval (design sections 4.1 to 4.3)
- **Read** `docs/design/Benefit types, carriers and plan mapping.md` in full, and build what it designs.
- **Output:** `docs/ui-mock/plan-mapping.html`, one self-contained file in the same visual language as the approved `docs/ui-mock/live-offering.html`: palette, filter bar, column-header filters, chips and tiles.
- **Screens:**
  - **Phase 03 work screen:**
    - summary tiles (New 124, Continuing 949, Renamed 40, Going away 50, Unresolved 7) that filter the table;
    - one table with header filters, paged at 50 rows;
    - selection that survives paging, with "select all matching" and "select all of this BPL carrier";
    - a bulk bar that offers only what fits the selection (a mixed-carrier selection, Aetna 3 + Kaiser 2, explains why carrier assignment is not offered);
    - the side drawer for a new plan;
    - the blocker panel: PLN-01 (7), BAS-01 (7) and PLN-05 (50), each link filtering the table, plus the all-pass state;
    - "Complete phase" disabled with the reason, until the blockers clear.
  - **Going away view:** an "Ends on 31 Dec 2026" column, read-only, with bulk Confirm and Keep (one reason for all selected). This is the user's decision D-27.
  - **Renamed view:** old and new names.
  - **Phase 02:**
    - the carriers table, with Oscar Health "Not mapped" and the grey "Without a carrier (Phase 03)" column as information, not a blocker;
    - benefit types showing the recommended DD-2 option b (create a BSS type as the mapping target), visibly marked "pending decision DD-2".
- **Data:** the counts and plan codes from the design and the architect's GET snapshots in `C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\wo09\data\` (`bpl.json`, `oc.json` and the others). Use invented names only where the snapshot has none.
- **Pending decisions:** where a screen depends on a decision still open (DD-2 to DD-10), show the **recommended** option and label it "pending DD-n", so the user can see it and decide.
- **Check** the mock with puppeteer: no console errors, and no sideways scroll at phone width. Screenshots go in the scratchpad `wo10` folder.

## Constraints
- Coding standards N1–N9 for the Part 1 code. The mock is plain HTML, CSS and JS, self-contained.
- Do not change the backend, Word files or decision files. Do not commit.

## Done when
- [ ] Part 1 fixed and checked (1,163 plans; counts match Overview), with a clean build and standards check.
- [ ] The mock covers every listed screen and state, with pending decisions labelled.
- [ ] The handover lists the files changed, the screenshots, and anything in the design that was unclear.

## Handover

```
Done:              Part 1: Plan mapping now reads every page of the setup's plans through one shared helper (1,163 of 1,163 load on setup #1); build passes, no MUST violations.
                   Part 2: docs/ui-mock/plan-mapping.html, the Phase 03 work screen and the Phase 02 Foundation screen with every listed state, built from the wo09 GET snapshots.
                   Mid-task change from the user (relayed): DD-10 decided as bulk. The mock adds a Base mappings view with a CSV upload (per-row results) and "Set base plan" for the selected rows, labelled "decided DD-10 (bulk)".
Outputs:           apps/ui-hw-bss-datasetup/src/app/core/api/http.ts - new allPages() helper: reads page 0, then reads the other pages in parallel (forkJoin) and joins them in page order
                   apps/ui-hw-bss-datasetup/src/app/core/api/plan.api.ts - new PlanApi.allOfSetup(id, includes) built on allPages (size 1000); MAX_PLAN_PAGE comment corrected
                   apps/ui-hw-bss-datasetup/src/app/pages/setup/plan-mapping.facade.ts - load() uses allOfSetup; plan mapping, going away and base mappings all read the full list
                   docs/ui-mock/plan-mapping.html - self-contained mock (239 KB; the 1,163 plans are inlined as data)
                   scratchpad\wo10\template.html + build-mock.js - mock source; build-mock.js injects the wo09\data snapshots into the template
                   scratchpad\wo10\check-u1.js, shoot-mock.js, overflow.js - browser checks; shots\ holds 27 screenshots (u1-* for Part 1, m01-m19 for the mock)
How to check:      Part 1: http://localhost:4200/setups/1/plans. The pills read All 1163, New 124, Continuing 949, Renamed 40, Going away 50, Unresolved 7 (Overview: Unresolved 7). UH-1164 and UH-1165 are listed, and all 50 going-away cards have a name (VS-1016, VS-1022 and VS-1001 included). The network shows two GETs: page=0 and page=1, size=1000. check-u1.js output: 0 console errors, 0 non-GET requests.
                   Mock: open docs/ui-mock/plan-mapping.html. Use the mock bar to switch Phase 02/03 and CDM/Viewer, and the "Mixed-carrier selection", "All checks pass" and "Reset" examples. shoot-mock.js: 0 console errors, 0 network requests, no sideways scroll at 375 px or 768 px, drawer overflow 0.
                   Build: npx ng build passes. check-standards ui (whole repo): no any; every component OnPush; no HttpClient or API service in components; every subscribe uses takeUntilDestroyed or calls(); every effect writes through untracked(); no TODO. No MUST or SHOULD violations.
Not done:          The live-offering plan reads have the same 1,000 cap and are not changed (outside WO-10: the WO named the setup screens). TN-III Q1 2026 has 1,039 live plans. PlanApi.live() and PlanApi.active() still read one page, so Plans and Active plans show 1,000 (Plans shows its "shown of total" note). Each fix is one line with allPages, plus removing the truncation note in plans.facade.ts:61.
Assumptions:       A1 Foundation counts needed no change: they come from GET /setup-requests/{id}/bpl-carriers, which the server computes, not from the plan list (foundation.facade.ts:44). Impact if wrong: none found; Foundation already showed Aetna 3, Kaiser 2, UnitedHealthcare 2.
                   A2 The mock's Phase 02 state is setup #1 as it was before Oscar Health had an offering carrier (the Osacar 2 carrier and its suggestions are removed). So the Phase 02 "Next: Phase 03 will need" line reads 22 plans, not the design's 7. That matches p03-checks-in-p02.json (BAS-01/PLN-01 22). Impact: wording only.
                   A3 Regions, reasons, decided-by and every decision are sample values (the snapshots hold none). Plans, names, carriers, suggestions, base plans, benefit types, going-away entries and the 10 carrier-change plans (SCENARIO-Q1-2027.md) are snapshot data.
                   A4 FND-04 in the "Add offering carrier" drawer: a name equal to an existing one, ignoring case and spaces, is an error. A name that contains another name, or is contained in one ("aetna" vs "Aetna Texas"), gives a soft amber hint.
Questions:         [Assumption] Design 4.2 calls the soft hint "differs only in case or spacing", but its example ("aetna" vs "Aetna Texas") is containment - the mock treats containment as the hint - confirm the rule for U4.
                   [Nice to know] Design 4.3 lists a "Class" column for the All view; it would repeat the Status chip, so the mock shows Status only.
                   [Nice to know] The Going-away view has 12 columns. At 1440 px "Ends on" (D-27) sits at the right edge of a horizontal scroll. Options: hide Benefit type and Situs in that view, or place Ends on next to Decision. Recommendation: place Ends on next to Decision.
                   [Nice to know] The check descriptions in rules.yml use the shorthand "on S" (BAS-01, NAM-01, FND-05). The blocker panel will show them as they are; the mock uses plain wording. The rule library wording needs a fix (solution-architect).
Decisions needed:  None new. Pending decisions are labelled in the mock with their recommended option: DD-2 (create a BSS type in "Map to…" and "+ New benefit type"), DD-3 (grey "Without a carrier (Phase 03)" column and the information line), DD-4 (the FND-01 to FND-06 note in the P03 panel), DD-5 ("Carrier changed 10" tile and view, assigning a carrier of the new BPL carrier), DD-6 (no accept step; note in the rename drawer), DD-7 (bulk going-away bar) and DD-9 ("Remove" only on the unused "aetna"). DD-10 is labelled "decided DD-10 (bulk)".
API gaps:          G1 (DD-10 bulk) POST /v1/uploads has target enum [bundle-plans, carrier-availability] only (openapi.yaml:1106). The CSV upload needs a target base-mappings (columns plan_code, base_plan_code, base_plan_description; new plans of the setup only; per-row ACCEPTED/SKIPPED/REJECTED). backend-engineer.
                   G2 (DD-10 bulk) PATCH /v1/plans bulk takes only changes.offeringCarrierId. "Set base plan for the selected rows" needs changes.baseMapping { basePlanCode, basePlanDescription } there, all or nothing. backend-engineer.
                   G3 Already in the design: A1 to A3 (bulk going-away PATCH, list POST, PENDING reset) and A5 (UI checks()), before U3 can be built as mocked.
Design updates:    The design document still recommends DD-10 (a) "no bulk" and says the base mapping table goes away (4.3 "What goes away", DD-10, 5 A-table, slice plan). With DD-10 decided as bulk it needs a Base mappings view (as mocked: a seventh tile), the upload target and the bulk PATCH field, and a slice entry (backend first, then UI). solution-architect.
Next:              1) The user reviews docs/ui-mock/plan-mapping.html and decides DD-2 to DD-9. 2) solution-architect updates the design and contract for DD-10 bulk (G1, G2). 3) backend-engineer: slice B1, plus G1 and G2. 4) ui-engineer: U2 shared components, then U3/U4 from the approved mock. Optional now (ui-engineer): the live-offering page cap (Not done).
```
