# BSS Data Setup: end-to-end process

How the yearly benefit-plan data setup runs, from the start to live plans. Source: PRD v1.4 (sections 5 to 7) and the Complex E2E Solution.

**Scope of one setup:** one exchange, one OE quarter and one plan year.

---

## Step 1: Open the renewal window (Admin)
- An Admin opens a renewal window for an exchange, OE quarter and plan year.
- The Admin enters an open date and a close date.
- A window lasts at most three months.
- No window exists until an Admin creates one.

## Step 2: Create the setup (Admin or CDM)
- While the window is open, a user creates a setup:
  - chooses the exchange, OE quarter and plan year;
  - enters the plan-year start date, for example 1 Jan 2027.
- Only one setup is allowed per exchange, quarter and plan year.
- The setup starts in Phase 01.

## Step 3: Phase 01, Pull and load (system, automatic)
- The system picks up new setups automatically, oldest first.
- It reads from BPL: plans, carriers, benefit types, regions and base plans.
- It checks the whole response first. If the data is invalid, nothing is loaded and the setup shows the reason (exception E1).
- It loads the data and classifies every plan once:
  - **New:** not yet in BSS.
  - **Continuing:** same plan code, same name.
  - **Continuing – renamed:** same plan code, new name. The plan does not end; the new name goes to the name history.
  - **Going away:** in BSS but no longer in BPL.
- It adds new BPL benefit types as they are.
- It suggests an offering carrier for each new plan, taken first from the same plan in another quarter (matched by benefit type and description).
- It proposes the going-away plans.
- It runs the BPL checks and shows a load summary.

## Step 4: Phase 02, Benefit types and carriers (CDM / Business)
- **Benefit types:**
  - every BPL benefit type is shown as "in BSS" or "new";
  - a new one is mapped to an existing BSS benefit type, or a new BSS benefit type is created and the new one is mapped to it.
- **Carriers:**
  - each BPL carrier (company level, for example Kaiser Permanente) maps to one or more offering carriers (region level, for example Kaiser California);
  - offering carriers can be created or renamed (history kept);
  - an unused offering carrier can be removed;
  - ZIP availability is managed one row at a time or by CSV upload.
- The phase's checks are shown on the screen. "Mark phase complete" stays unavailable while a blocking check fails.
- **Exit:** "Benefit types and carriers ready".

## Step 5: Phase 03, Plan mapping (CDM / Business)
- Plans are listed by classification, with a filter for unresolved plans.
- **Assign offering carriers** one plan at a time or in bulk. Only carriers mapped to the plan's BPL carrier can be chosen.
- **Correct new plans:** name, category, flags, associated plan and regions. Plan code, quarter and dates are fixed.
- **Going-away plans:**
  - confirm each plan, or keep it with a reason;
  - one plan at a time, or many at once with one reason;
  - other plans can be ended manually, with a reason;
  - a confirmed plan shows its end date: the last day of the current plan year.
- **Renamed plans:** review or correct the new names.
- **Base plans:** correct each new plan's base plan code and descriptions:
  - one plan at a time;
  - many selected plans at once;
  - by CSV upload, with a result per row (accepted, skipped or rejected).
- Completing the phase checks Phase 02 again.
- **Exit:** "All plans mapped".

## Step 6: Phase 04, Plan-year setup (CDM / Business)
- Every screen shows the new plan year and marks records that continue from the prior year.
- Only differences are changed. Nothing is copied: records with an open end date (31-Dec-9999) continue as they are.
- Changing a record that is already in effect ends it on the last day of the current plan year and adds the new version from the plan-year start date.
- Work areas:
  - **Cohort:** add the new plan year to the quarter's cohort.
  - **Rules:** rule sets, rule flags and configs, carrier rules, primary carrier links.
  - **Bundles:** bundles, cohort bundles, bundle plans (search, filters, CSV upload) and NAICS default bundles. New plans are offered only through bundle plans.
  - **Disability and life:** disability options and option plans, bundle disability options, life and disability default plans.
  - **Supplemental:** excess options and voluntary plan types.
- Completing the phase checks Phases 02 and 03 again.
- **Exit:** "Setup complete". Full validation then starts automatically.

## Step 7: Phase 05, Review and approve (reviewer)
- **Full validation** runs every rule in the rule library.
  - With no blocking failure, the setup becomes "Awaiting approval".
  - With a blocking failure, the setup stays in Phase 04 and each failure links to the record to fix (exception E2).
- **Comparisons:**
  - year over year: the same quarter on the last day of the current plan year against the new plan year;
  - the most recent quarter of the same exchange: for example, Q2 is compared with Q1, Q1 with Q4 of the previous plan year, and SY with SM.
  - Every difference is marked explained (made by the BPL load or by a recorded change) or unexplained. An unexplained difference blocks approval.
- **Preview** for the reviewer:
  - New, Continuing, Renamed and Going-away plans;
  - every configuration change;
  - the comparisons;
  - all warnings, with the going-away share shown prominently.
- While the setup waits for approval, its data cannot be changed.
- **Decision:**
  - **Approve:** done by a CDM or Business user who did not create the setup (four-eyes). Approval is blocked if BPL changed after the pull.
  - **Return:** with a reason, to Phase 02, 03 or 04; completed work is kept (exception E3).

## Step 8: Phase 06, Activate and reconcile (system, automatic)
- **Activation** runs in one transaction:
  - all new plans become active together on the plan-year start date;
  - confirmed going-away plans end on the last day of the current plan year;
  - renamed plans take their new names.
- If anything fails, nothing changes and an Admin can retry (exception E4).
- The system refuses to activate a setup that changed after approval.
- Downstream products (plan mapping, bundles, BSS core) are notified and see only active plans.
- **Reconciliation** runs the comparison again; the result must match what was approved.
- The report is stored with the setup, and the setup becomes **Completed**.

## Step 9: Live offering (everyone, read only)
- The home page shows one tile per exchange and OE quarter for a chosen plan year. The default is the plan year in effect today.
- Each tile shows:
  - the plan-year dates;
  - the number of active plans, carriers, bundles and rules;
  - the setup that activated it, with who approved it and when.
- Opening a tile shows the quarter's live plans and configuration, read only.
- A quarter that is still being set up shows "setup in progress".

---

## Exceptions at any point (Admin)
- **E1, BPL load failed:** retry; BPL is read again without creating duplicate plans.
- **E2, blocking check failed:** the phase stays open, and each failure links to the record to fix.
- **E3, returned by the reviewer:** the setup goes back to Phase 02, 03 or 04, and its work is kept.
- **E4, activation failed:** nothing changes; retry.
- **Re-pull** when BPL changes after the pull:
  - new plans are added;
  - dropped new plans are removed;
  - dropped continuing plans become going-away proposals;
  - renames are applied;
  - other work is kept, and the setup returns to Phase 03.
- **Cancel** before activation: the setup's plans are removed (they were never active), the setup is Cancelled, and a report lists the configuration changes for manual review.

## Automatic validation points
- After every BPL load and re-pull.
- When Phase 02, 03 or 04 is completed.
- Before approval (full validation).
- After activation (reconciliation).
- Every night, across all quarters and plan years.

## Date rules
- New plans, names and configuration start on the **first day of the new plan year**.
- Anything that stops ends on the **last day of the current plan year**.
- Open-ended records end on **31-Dec-9999**.
- Every change is recorded with who, when, and the old and new values.
