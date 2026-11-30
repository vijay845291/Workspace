# Yearly benefit plan setup: process flow

Summary diagram: `process-flow-phases.png` / `.svg`, one card per phase, drawn by `tools/draw_process_flow.py --cards`.
The detailed diagram used in the PRD is `benefit-plan-lifecycle-house.png` (walkthrough in `benefit-plan-lifecycle.md`).
The earlier swimlane versions with roles are in `archive/diagrams-superseded-29-Nov-2026/`.

## In one sentence
Each year, for each exchange and quarter, the business team takes the new plans from BPL, checks and adjusts them in BSS, a second person approves, and the system then switches everything live at once.

## Who does what
| Role | What they do |
|---|---|
| **Admin** | Opens the renewal window. When something goes wrong, can retry, cancel or re-pull a setup. |
| **Requester** (Admin or CDM) | Starts the setup. |
| **Business team** (CDM or Business) | Does the work in phases 02, 03 and 04. |
| **System** | Loads the plans, runs the checks, makes the setup live and confirms the result. |
| **Reviewer** (CDM or Business, not the requester) | Approves the setup or sends it back. |
| **Everyone** | Sees what is live, read only. |

## Phase 01: Start and load
- **1.1 Open the renewal window.** An Admin opens a window for one exchange, one quarter and one plan year, for at most three months. No window exists until an Admin opens it.
- **1.2 Create the setup.** The requester starts the setup while the window is open and enters the first day of the new plan year. Only one setup can be open for the same exchange, quarter and plan year.
- **1.3 Read plans from BPL and check them.** The system reads the plans from BPL (it never changes BPL) and checks the whole response. If BPL cannot be read or the data is invalid, nothing is loaded and an Admin retries.
- **1.4 Sort each plan.**
  - **New:** added, but hidden from everyone until step 6.1.
  - **Continuing:** nothing to do. If its carrier changed in BPL, a warning is shown.
  - **Renamed:** the new name applies from the first day of the new plan year.
  - **Going away:** proposed for ending; nothing ends yet.

  The system suggests a carrier for each new plan where it can.

## Phase 02: Benefit types and carriers
- **2.1 Benefit types.** For a benefit type that is new in BPL, the business team maps it to an existing type, keeps it as is, or creates a new BSS type and maps it to that.
- **2.2 Carriers.** A BPL carrier that has no offering carrier yet gets one. Carriers can also be renamed (the old name is kept in history), and a carrier that nothing uses can be removed.
- **Checks pass?** The screen shows the checks for this phase. "Complete" stays unavailable until they pass. If not, the list says what to fix.

## Phase 03: Plan mapping
- **3.1 Assign carriers.** Every new plan gets an offering carrier. The team can select all plans of one BPL carrier and assign one carrier to all of them at once.
- **3.2 Decide going-away plans.** For each plan, or many at once: confirm it, or keep it with a reason. Confirmed plans will end on the last day of the current plan year.
- **3.3 Check base plans.** Correct the base plan of new plans one at a time, for a selection, or by uploading a file.
- **Checks pass?** As in phase 02. This phase also re-checks phase 02.

## Phase 04: Plan-year setup
- **4.1 Add the new plan year** to the quarter's cohort. This unlocks the other sections.
- **4.2 Update rules and bundles,** only where something changes. Everything else carries over without copying.
- **4.3 Update defaults and supplements,** only where something changes.
- **Checks pass?** As before. This phase also re-checks phases 02 and 03.

## Phase 05: Review and approve
- **5.1 Run all checks and compare.** The system runs every check and compares the new year with the same quarter last year and with the most recent quarter of the exchange. Any difference that nobody made through the setup blocks approval. From here the setup is locked.
- **5.2 Approve?** A reviewer who did not create the setup approves it. If BPL changed since the plans were loaded, approval is blocked until an Admin re-pulls.
  - **No:** the reviewer returns it, with a reason, to phase 02, 03 or 04. Work already done is kept.

## Phase 06: Activate
- **6.1 Activate.** In one step, the system makes all new plans visible together, ends the confirmed going-away plans on the last day of the current plan year, and gives renamed plans their new names. If anything fails, nothing changes and an Admin tries again.
- **6.2 Reconcile and close.** The system confirms that what went live matches exactly what was approved, stores the report and closes the setup.

## Live
**Live offering.** Everyone can see the live plans, carriers, bundles and rules for each exchange, quarter and plan year, read only. A nightly check watches for changes made outside the setup.

## Other paths (not drawn)
- **Cancel:** before going live, an Admin can cancel a setup. Its new plans are removed (they were never visible), and a report lists the configuration changed during the setup.
- **Re-pull:** if BPL changes after loading, an Admin re-pulls. New and dropped plans are updated, work on unchanged plans is kept, and the setup goes back to phase 03.
