# Work order WO-11: Update the design and the contract for the approved Phase 02 and 03 redesign

| Field | Value |
|---|---|
| Agent | solution-architect |
| Skill | write-tdd (API part), define-validation-rules |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 29-Nov-2026 |

## Goal
The user approved the mock `docs/ui-mock/plan-mapping.html` and the recommended options. **D-28** in `decisions.md` lists them: DD-2 b, DD-3 a, DD-4 a, DD-5 a now, DD-6 a, DD-7 a, DD-8 a, DD-9 b, **DD-10 b (bulk)**. D-27 (going-away end date) also applies. Bring the design and the API contract in line, so the backend and UI engineers can build without guessing.

## Ask
1. **Update `docs/design/Benefit types, carriers and plan mapping.md`:**
   - Mark every DD decided, as D-28 says.
   - **DD-10 bulk** (Q-17): the Base mappings view (seventh tile), the CSV upload and the bulk edit of selected rows.
   - **Table columns as approved:** Region instead of Situs; no Suggestion column; no BPL carrier column. BPL carrier stays in the "select all of BPL carrier" selector and in the drawer.
   - Keep the existing setup header and phase cards (`phase-tracker.ts`); the redesign changes only the Foundation and Plan mapping tabs.
   - Refresh the slice plan.
2. **Apply the contract deltas to `docs/api/openapi.yaml`:**
   - A1 to A9 from the design, limited to the options the user took;
   - **G1:** `POST /v1/uploads?target=base-mappings`, with columns `plan_code`, `base_plan_code` and `base_plan_description`. It applies to the setup's new plans only and returns per-row ACCEPTED, SKIPPED or REJECTED;
   - **G2:** `PATCH /v1/plans` bulk accepts `changes.baseMapping { basePlanCode, basePlanDescription }`, all or nothing;
   - the **DD-9 delete** of an unused offering carrier;
   - the **DD-2 create** of a benefit type as a mapping target;
   - the **DD-5 a** carrier-changed warning: classification or issue on the load summary;
   - whatever the UI needs to show the checks before completing (A5).

   Keep to D-25: reuse resources; add an endpoint only with a written reason. Lint with Redocly (0 errors). Update `docs/api/API design.md`: the count and the change log.
3. **Exit and validation rules:**
   - **X1 to X5:** DD-4 re-runs FND-01 to FND-06 when Phase 03 completes; FND-07 phase wording.
   - **X4:** fix PLN-03 so it matches plans across quarters by benefit type + description (BR-14), not by plan code.
   - Replace the "on S" shorthand in the `rules.yml` descriptions (BAS-01, NAM-01, FND-05 and any others) with plain wording such as "on the first day of the new plan year".
   - Write the rule changes as a list for the backend engineer. Do not edit `rules.yml`; the backend engineer owns it.
4. **PRD and TDD change list** for the tech lead: FR-07 (create benefit type), FR-08 (delete unused carrier), FR-13 (bulk base plans), FR-21 (checks shown before Complete), BR-15 (warning first), Appendix B (FND-07, PLN-03), TDD 8.2 rows and 10. Give the exact wording; the tech lead edits the Word files.

## Constraints
- Design and contract only. No Java, Angular, `rules.yml` or Word changes.
- 8080 holds the user's setup #1 (Phase 03). Make GET requests only.
- Windows, 4 GB RAM. Do not commit.

## Done when
- [ ] Design updated, with every DD marked decided.
- [ ] `openapi.yaml` holds every delta, and the lint passes.
- [ ] `API design.md` change log and count updated.
- [ ] Rule change list (X1 to X5, PLN-03, wording) written.
- [ ] PRD and TDD wording list written.
- [ ] The handover gives the slice list for the backend (B-slices) and the UI (U-slices), in order.

## Handover

```
Done:              Design brought in line with D-27/D-28 and the approved mock (every DD decided; Base mappings view, CSV and bulk
                   edit; approved columns; header unchanged; slice plan refreshed). Contract v1.1 applied and linted (44 operations,
                   29 paths, no new path). Rule change list, and exact PRD / TDD (and one E2E) wording written into the design.
Outputs:           docs/design/Benefit types, carriers and plan mapping.md - sections 1, 3 to 10 rewritten: 3 decisions, 4 interaction design as approved,
                     5 API deltas as applied (+ backend behaviour), 6 exit checks, 7 slice plan, 8 traceability,
                     9 rule library changes (for backend), 10 PRD/TDD/E2E wording (for the tech lead). Section 2 (findings) unchanged.
                   docs/api/openapi.yaml - v1.1: new PATCH .../going-away (decideGoingAwayPlans), GoingAwayCreate.planCodes[],
                     PENDING reset, checks documented, CheckResult row keys, PlanBulkChange.changes.baseMapping (+ BaseMappingBulkChange),
                     uploads target base-mappings, new DELETE /offering-carriers/{id} (removeOfferingCarrier), BenefitTypeCreate
                     required fields + setupRequestId required, Plan.previousBplCarrier, Issue code CARRIER_CHANGED,
                     Problem.plans / Problem.references, Conflict adds carrier-in-use
                   docs/api/API design.md - status line, summary counts (42 -> 44), section 3 rows #9/#10/#17/#26/#35 and new #43/#44,
                     section 5 reasons for the two new methods, 8.1 note, new section 12 change log
How to check:      npx -y @redocly/cli@latest lint docs/api/openapi.yaml  -> "Your API description is valid", 0 errors, 0 warnings
                   grep -c operationId docs/api/openapi.yaml -> 44
                   Design: sections 3 (decisions), 4.3 (tiles, columns, bulk bar, CSV), 5 (deltas), 7 (slices), 9 (rules), 10 (wording)
                   PLN-03 SQL (design 9.1) ran on H2 2.3.232 (MySQL mode) built from changelogs 001 + 002 with 9 test plans:
                     1 expected row only (case-insensitive name match, different carrier); ended, pending-setup, other-type and
                     carrier-less plans excluded. Script: scratchpad\wo11\pln03-run.sql
                   8080 was read with GET only: checks?phase=P03 (1.1-1.4 s warm, 4.7 s first call), P02 0.02 s;
                     plans size=1000 include=regions,baseMapping 2 pages 0.13 s / 730 KB; setup?include=loadSummary 60 KB.
Not done:          rules.yml, Java, Angular and Word files - out of scope (backend engineer B2/B5; tech lead for Word).
                   DD-5 (b) data-model review - waits for its own work order (design-db).
Assumptions:       A1 previousBplCarrier is computed on read (offering carrier's bpl_carrier vs the snapshot BPL carrier), not stored;
                      the load also records issue CARRIER_CHANGED for BPL-05. Impact if wrong: a stored map on the load summary instead; contract unchanged.
                   A2 Bulk "Set base plan" needs both code and description (as the mock). Impact: make one optional in BaseMappingBulkChange.
                   A3 Any offering carrier with no reference on any date may be removed, not only carriers created by this setup.
                      Impact: add a "created by this setup" condition to A8.
                   A4 Create-and-map a benefit type is two calls (POST, then PATCH); a failed PATCH leaves an unused type that the user
                      can still pick. Impact: an optional mapFrom field on the POST if atomic is wanted.
                   A5 Base-mapping CSV matches plan codes ignoring case and outer spaces (the mock upper-cases them).
                   A6 With DD-5 a, the Carrier changed tile is amber information with no assign action (the mock showed DD-5 b: red with
                      assign). Impact: tone and actions only.
                   A7 PLN-03 skips new plans without a carrier (PLN-01 already blocks them).
Questions:         [Nice to know] TDD 8.1.7 names the rule parameters :setup_id, :quarter, :prev_quarter, :cohort_id, :s_minus_1; the code
                      and rules.yml use :id, :q, :prev_q, :cohort, :s1. Current assumption: the code is right - align the TDD wording when
                      8.1.7 is edited for :other_q (design 10.2). Impact: wording only.
                   [Nice to know] The first checks?phase=P03 call on 8080 took 4.7 s (warm 1.1-1.4 s). The blocker panel shows a spinner;
                      no change proposed.
Decisions needed:  W-1 How the rule changes reach existing databases (design 9.3): RuleSeeder adds only missing rules, and 8080 is a file
                      H2 with setup #1. Options: (a) new rule versions through the rule library (PATCH + approval by a second Admin, FR-42)
                      for PLN-03, BPL-05 and the retitled rules; (b) a one-off Liquibase changeset adding version 2 approved by SYSTEM
                      (fast; skips the four-eyes step; pre-production only); (c) reset the local database (loses setup #1).
                      Recommendation: (a) - it is what production will do and it keeps the audit trail; the backend engineer scripts it
                      and tries it on a scratch copy; the user (or tech lead) runs it on 8080.
                   W-2 PRD FR-12 (bulk going-away decisions, end date shown): not in the work order's list. Options: (a) add the wording
                      in design 10.1; (b) leave FR-12, since "decide each" is met by bulk too. Recommendation: (a), so AC-17 and the
                      bulk screen trace to a requirement.
Next:              backend-engineer: B1 bulk going away -> B2 exit checks and rule library (+ W-1) -> B3 bulk base plans (G1, G2)
                     -> B4 benefit-type create and carrier removal -> B5 carrier change warning (DD-5 a).
                   ui-engineer: U2 shared components + checks() -> U3 Phase 03 work screen (after B1) -> U4 shell gate + Phase 02
                     redesign (after B4) -> U5 Base mappings view and CSV (after B3) -> U6 Carrier changed tile (after B5).
                   tech lead: apply design section 10 to the PRD, TDD and E2E Word files; record W-1 and W-2.
                   solution-architect (later): design-db review for DD-5 (b).
```
