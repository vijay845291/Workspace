# Work order WO-09: Design for Phase 02 (Foundation) and Phase 03 (Plan mapping)

| Field | Value |
|---|---|
| Agent | solution-architect |
| Skill | write-tdd (design part), review-docs |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 29-Nov-2026 |

## Why
The user ran the 2027 TN-III Q1 setup on the large data set (1113 BPL plans; see `apps/api-bs-hw-bss-datasetup/src/main/resources/mock-bpl/SCENARIO-Q1-2027.md`). Their feedback, word for word:
> "Plan Mapping tab is looking very ugly. and there is no option to create benefit types. there was showing numbers as highlighted with unresolved but we were able to move to next step. going away also there was no option to update the enddate to all going away plans. assign carriers, select all with in selected carrier. … design properly."

At this scale (124 new plans, 50 going away, 40 renamed, 22 unresolved), the Phase 02 and 03 screens must let a business user work in bulk, see clearly what blocks the phase, and never be surprised.

## Ask
**Design only, for the user's review.** Do not change code. Write `docs/design/Benefit types, carriers and plan mapping.md` in plain wording, covering:

1. **Findings.** Walk through the current Phase 02 and 03 screens and flows. Use the browser (puppeteer-core, Chrome) against `http://localhost:4200` and read the code: `apps/ui-hw-bss-datasetup/src/app/pages/setup/foundation*`, `plan-mapping*`, `going-away-panel.ts`, `base-mapping-table.ts`, and the backend exit checks. List each problem with evidence (a screenshot path or `file:line`). These must be covered:
   - **F1 "ugly":** layout, density and hierarchy problems of Plan mapping with ~1100 plans.
   - **F2 benefit types:** Phase 02 cannot create a benefit type. `POST /v1/benefit-types` exists in the contract; WO-02 dropped the UI method. Check FR-07 and BR-08.
   - **F3 unresolved but able to continue:** find exactly where. Either a phase completes while blocking issues show (a missing or wrong exit check against FR-09, FR-14 and FR-21), or the screen shows counts that belong to a later phase without saying so. State which, with evidence.
   - **F4 going away:** there is no bulk decision and no way to set an end date for all.
   - **F5 carrier assignment:** there is no "select all plans of this BPL carrier, then assign one offering carrier".
2. **Rule conflicts for the user to decide,** each with options and a recommendation. At least:
   - **End date of going-away plans.** BR-07 and BR-02 say confirmed plans end on the last day of the current plan year, but the user asks to "update the end date". Options: (a) keep the rule, with the screen showing that date read-only plus bulk confirm; (b) allow an earlier end date, within limits, with a reason; (c) other.
   - Anything else the redesign touches, such as BR-15 carrier change, which is a known gap (loads as continuing today).
3. **The interaction design**, screen by screen:
   - **Phase 02:** benefit types (list, "new in BPL", create, map, keep); carriers (BPL carriers with their offering carriers, create, rename, availability); a clear "what blocks this phase" summary.
   - **Phase 03:** one clear work screen.
     - Summary tiles per classification (New, Continuing, Renamed, Going away, Unresolved) that filter the list.
     - The plan table with the shared column-header filters and multi-select.
     - **Bulk actions:**
       - select all, all filtered, or all of one BPL carrier;
       - assign an offering carrier, limited to that BPL carrier's mappings;
       - going away: confirm or keep (with one reason) for all selected;
       - renamed: accept names;
       - base mapping corrections.
     - A blocker panel listing the failing exit checks, each with a link that filters the table to the offending rows.
     - "Complete phase" disabled with the reason until the checks pass.
   - Use the existing visual language: home, Plans and Rules screens; shared table, header filter and scope bar components; `docs/ui-mock/live-offering.html`.
4. **API changes needed,** following the consolidated-API principles (D-25: reuse resources, add fields or filters, a new endpoint only with a written reason). Bulk operations should be one request each (for example `PATCH /v1/plans` already does bulk carrier). List each change as a contract delta to `docs/api/openapi.yaml`, plus any data or rule change.
5. **Exit-check changes,** if F3 shows a gap: which rule runs at which phase, so blocking issues always stop the phase.
6. **A slice plan** for the engineers: UI slices, backend slices, and their order.

## Inputs
- PRD (`docs/text/BSS Data Setup - PRD.md`): FR-07 to FR-14, FR-21 and FR-22, BR-03, BR-05, BR-07, BR-08, BR-09 and BR-13 to BR-15, AC-11 to AC-19, Appendix B rules FND, PLN, NAM, REG and BAS.
- TDD (`docs/text/BSS Data Setup - Technical Design Document (TDD).md`): 8.1.2 to 8.1.4, 8.2 and 10.
- The contract: `docs/api/openapi.yaml` and `docs/api/API design.md`.
- The UI code and the backend code (read only).
- **The running app.** 8080 has the user's own setup data, so make **GET requests only** and change nothing. If you need to try actions, start a copy on 8082 with a scratch H2 folder under the scratchpad, then stop it.

## Done when
- [ ] The design document exists, with findings F1 to F5 backed by evidence.
- [ ] Every rule conflict has options and a recommendation.
- [ ] The screen designs, API deltas, exit-check changes and slice plan are written.
- [ ] No code, data or Word file changed.
- [ ] The handover lists the decisions the user must make and what the ui-engineer needs for the mock.

## Handover
Done:              The design for Phase 02 and Phase 03 is written and ready for the user's review. Findings F1 to F5 (plus F6 to F8) have evidence from screenshots, API answers and file:line references. It also covers 10 decisions (DD-1 already decided), the screen designs, API deltas A1 to A9, exit-check changes X1 to X5, a slice plan and a traceability table. No code, data or Word file changed. Only GET requests were made on 8080. The 8082 scratch copy was used and then stopped (port free).
Outputs:           docs/design/Benefit types, carriers and plan mapping.md - the design document
                   C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\wo09\shots\ - 15 screenshots (8080, read-only, non-GET requests aborted by the script)
                   ...\scratchpad\wo09\data\ (8080 GETs) and \data8082\ plus try8082.out (actions on the scratch copy)
How to check:      Read section 1 (summary), 2 (F3 verdict) and 3 (decisions) first. Re-run the evidence with `node shoot.js` in the wo09 folder (read-only against 8080).
Not done:          - The OpenAPI deltas are described in section 5 but not applied to docs/api/openapi.yaml; that is done once the user picks the decisions (slice B1 and later).
                   - No mock: it is the next step for the ui-engineer.
Assumptions:       A1 - The PRD's largest load (about 3,000 plans) is the volume to design for. The client loads every page: 3 calls of up to 1,000 plans, about 580 KB each with base mappings. If real volumes are much larger, DD-8 (b), server-side paging, is needed.
                   A2 - DD-1 was relayed by the tech lead as the user's decision of 29-Nov-2026. It is recorded as decided in the design; the tech lead records it in decisions.md.
Questions:         [Assumption] The PRD Appendix B FND-07 "When" says 02, but the library says 02 and 03. The design recommends aligning the PRD (X5). Impact: wording only.
                   [Nice to know] Do SMEs correct base plans for dozens of plans each year? If yes, add the CSV option of DD-10.
Decisions needed:  DD-2 Create benefit types - a keep the PRD / b create a BSS type as a mapping target / c full maintenance - recommend b (PRD FR-07 change)
                   DD-3 Unresolved counts in Phase 02 - a label them as Phase 03 information / b block Phase 02 / c hide - recommend a
                   DD-4 Phase 03 completion re-runs the Phase 02 rules - a yes / b no - recommend a
                   DD-5 BR-15 carrier change - a warn only / b implement BR-15 with a first / c going away plus new - recommend b, with a as the first step (needs a data-model review)
                   DD-6 Renamed "accept names" - a no separate step / b a reviewed flag plus a rule - recommend a
                   DD-7 Bulk going-away API - a PATCH on the going-away collection / b the UI loops / c fold into PATCH /v1/plans - recommend a
                   DD-8 Plan loading - a the client loads every page / b server-side paging - recommend a
                   DD-9 Remove a mistaken offering carrier - a rename only / b delete when unused - recommend b (PRD FR-08 change)
                   DD-10 Base plan corrections - a inline per row / b CSV upload - recommend a
                   (DD-1 going-away end date: decided, option a)
Next:              1. ui-engineer: slice U1 now (bug fix: Plan mapping shows only 1,000 of 1,163 plans, so UH-1164 and UH-1165 cannot be assigned); it needs no decision.
                   2. ui-engineer: mock-ui of the Phase 03 work screen and the Phase 02 screen (sections 4.1 to 4.3). The mock needs:
                      - setup #1 counts: 1,163 plans; New 124; Continuing 949; Renamed 40; Going away 50; 7 unresolved (AE-1102 to AE-1104, KP-1153, KP-1154, UH-1164, UH-1165); BPL carriers and offering carriers from data/bpl.json and data/oc.json;
                      - the blocker states PLN-01 (7), BAS-01 (7) and PLN-05 (50), and the all-pass state;
                      - a mixed-carrier selection (Aetna 3 + Kaiser 2);
                      - the Going away view with "Ends on 31 Dec 2026" read-only, plus bulk Confirm and Keep;
                      - the Renamed view with old and new names;
                      - the drawer for a new plan;
                      - the Phase 02 carriers table with Oscar Health "Not mapped" and the grey "Without a carrier (Phase 03)" column.
                   3. backend-engineer: B1 and B2 after DD-7 and DD-4.
                   4. solution-architect: X4 (PLN-03) as a rule-library change; data-model review for DD-5 b.
