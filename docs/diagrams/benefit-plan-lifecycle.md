# Benefit Plan Lifecycle

Diagram (PRD section 5): `benefit-plan-lifecycle-house.png` / `.svg`, drawn by `tools/draw_lifecycle_house.py` in the E2E and TDD house style. The steps come from `tools/draw_lifecycle.py`, which also drew the earlier colourful version (now in `archive/diagrams-superseded-29-Nov-2026/lifecycle-options/`).
Each step below is one card in the diagram, left to right within its phase.

**In one sentence:** each year, for each exchange and quarter, the business team takes the new plans from BPL, checks and adjusts them in BSS, a second person approves, and the system then switches everything live at once.

## 01 Start and load (steps 1.1 – 1.5)
1. **Open renewal window.** An Admin opens a window for one exchange, quarter and plan year, for at most three months. No window exists until an Admin opens one.
2. **Create setup** *(Pending)*. An Admin or CDM user starts the setup while the window is open and enters the first day of the new plan year. Only one setup can be open for the same exchange, quarter and plan year.
3. **Scheduler picks it up** *(In progress)*. The oldest waiting setup is taken first; a lock makes sure only one load runs at a time.
4. **Read-only BPL call** *(E1)*. The system reads the plans from BPL, checks the whole response and keeps a snapshot of it. BPL is never changed. If BPL cannot be read or the data is invalid, nothing is loaded.
5. **Load and sort plans.** Every plan is sorted:
   - **New:** added, but hidden until activation;
   - **Continuing:** nothing to do;
   - **Renamed:** the new name applies from the first day of the new plan year;
   - **Going away:** proposed for ending.

   A carrier is suggested for each new plan where possible.

**→ Phase 02.**

## 02 Benefit types and carriers (steps 2.1 – 2.3)
1. **New benefit type?**
   - *Yes:* map it to an existing BSS type, keep it, or create a new BSS type and map to that.
   - *No:* reuse the benefit types already in BSS.
2. **BPL carrier not mapped?**
   - *Yes:* create an offering carrier for it (unique name, ZIP availability optional).
   - *No:* reuse the existing mapping. Carriers can be renamed (the old name is kept in history), and a carrier nothing uses can be removed.
3. **Checks pass** *(E2)*. The screen shows the benefit type and carrier checks; the phase can only be completed when they pass.

**→ Phase 03.**

## 03 Plan mapping (steps 3.1 – 3.4)
1. **Assign carriers** *(Bulk)*. Every new plan gets an offering carrier. Select all plans of one BPL carrier and assign one carrier to all of them at once.
2. **Decide going-away plans** *(Bulk)*. Confirm, or keep with a reason, for one plan or many at once. Confirmed plans end on the last day of the current plan year.
3. **Base to regional plans** *(Bulk)*. Correct base plans one at a time, for a selection, or by uploading a file.
4. **Checks pass** *(E2)*. The mapping checks, plus the Phase 02 checks again.

**→ Phase 04.**

## 04 Plan-year setup (steps 4.1 – 4.6)
Only what changes from last year is entered; everything else carries over without copying.
1. **Add new plan year** to the quarter's cohort. This comes first and unlocks the rest.
2. **Offering rules:** rule sets, rule flags, rule configs and carrier rules.
3. **Bundles:** bundle plans and NAICS default bundles.
4. **Life and disability:** options and default plans.
5. **Supplements:** excess options and voluntary plan types.
6. **Checks pass** *(E2)*. The plan-year checks, plus the Phase 02 and 03 checks again.

**→ Phase 05.**

## 05 Review and approve (steps 5.1 – 5.4)
1. **Full validation** *(E2)*. Every rule of the rule library runs.
2. **Compare.** The new year is compared with the same quarter last year and with the latest quarter of the exchange. A difference that nobody made through the setup blocks approval.
3. **Preview** *(Awaiting approval)*. The reviewer sees all new, continuing, renamed and going-away plans and every change. The setup is locked.
4. **Approve?** A reviewer who did not create the setup decides.
   - *Yes:* continue to activation. Approval is refused if BPL changed since loading; an Admin re-pulls first.
   - *No (E3):* returned with a reason to phase 02, 03 or 04; work already done is kept.

**→ Phase 06.**

## 06 Activate and reconcile (steps 6.1 – 6.3)
1. **Activate as one step** *(E4)*. All new plans go live together, confirmed going-away plans end on the last day of the current plan year, and renamed plans take their new names. If anything fails, nothing changes.
2. **Reconcile.** The system confirms that what went live matches exactly what was approved.
3. **Setup complete** *(Completed)*. The report is stored with the setup.

**Live offering.** From then on, everyone can see the live plans, carriers, bundles and rules (read only).

## Exception handling: controlled retry
| Code | What happens | What to do |
|---|---|---|
| E1 | BPL cannot be read or sends invalid data; nothing is loaded | An Admin retries; the setup goes back to Pending |
| E2 | A check fails | Fix what the list shows; the checks run again |
| E3 | The reviewer returns the setup | Rework in phase 02, 03 or 04, then submit again |
| E4 | Activation fails; it rolls back and nothing changes | An Admin retries the activation |

**Also:**
- **Re-pull.** If BPL changes after loading, an Admin re-pulls. Work on unchanged plans is kept, and the setup goes back to phase 03.
- **Cancel.** Before activation, an Admin can cancel. The setup's new plans are removed; they were never visible.
