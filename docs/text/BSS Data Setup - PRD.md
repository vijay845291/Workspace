<!-- Generated from BSS Data Setup - PRD.docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS Data Setup – Product Requirements Document (PRD)

| Product | BSS Next Generation (APM0002504) – yearly benefit plan data setup |
|---|---|
| Version / Status | 1.8 · Draft for review · 6 Dec 2026. Changes are listed in the change history (Appendix D). |
| Primary Author | Vijay Kudikala |
| Related documents | BSS Data Setup – Complex E2E Solution (architecture) · BSS Data Setup – Technical Design Document (build design) · BSS Data Setup – API Specification (contract) |

This PRD states what the business needs and how it will be accepted. Architecture choices are in the Complex E2E Solution; data model, APIs, events and infrastructure are in the TDD.

# 1. Overview

| Every plan year, BSS plans, plan mappings, carriers and bundles must be set up for five exchanges and every open-enrollment (OE) quarter. Today this is a manual, engineer-run process built on spreadsheets, a code generator and hand-edited SQL (section 2).<br>The new setup is a guided six-phase workflow in the BSS UI, run by the business once per exchange, OE quarter and plan year. Plan data comes from the Benefit Plan Library (BPL). Business users map it to BSS carriers, change only what differs from the prior year, and approve it. The system then activates the whole setup at once and reconciles it against the prior year, with no engineer, file or manual SQL involved. |
|---|

# 2. Problem to solve

## 2.1 Current yearly setup process and execution details

| Process step | Execution details | What goes wrong / risks |
|---|---|---|
| Collect inputs | Insurance Services provides the DRT and ACA Excel workbooks. PeopleSoft provides two extracts: plan-year and regional plans. | Inputs arrive as separate files, versions drift, and there is no reliable record of which versions were used for a setup. |
| Prepare configuration | An engineer edits the configuration with the prior plan-year reference, funding-level amount, starting identifier numbers, input folder, and author. | Values are entered by hand without confirmation or review. A typo, stale value, or wrong year can affect all generated output. |
| Clean inputs | The engineer checks the DRT workbook for duplicate headers and renames them manually so the generator can use them. | Header changes are slow and error-prone. A missed or incorrect rename can map data to the wrong field. |
| Generate | A standalone generator reads the workbooks and configuration, then produces SQL and Liquibase changelogs. | The generator depends on the earlier inputs and configuration being correct; bad values can flow into every output file. |
| Compare | Generated files are compared manually with the prior year’s files for the same exchange and quarter. Differences are emailed to a domain expert for review. | Comparisons take time, and decisions about what to carry forward can be left in email without a consistent record. |
| Deploy and validate | Files are deployed to a test environment and checked against a written checklist using a long SQL script, edited for each run. | A missed edit can make the script check the wrong quarter or year and give a false pass. Checks vary by person, and problems or fixes may not be recorded consistently. |
| Repeat for every exchange and quarter | The full process repeats for each of the five exchanges and each OE quarter. Plan-to-employee mappings are compared manually with the prior year. | The effort multiplies across runs and depends on a few people. It is difficult to track who completed each setup and when. |

## 2.2 Challenges with the legacy Setup API and data access

- Oversized responses — The API returns overly large responses filled with repeated text, empty placeholder fields, and data the caller never uses.

- Inconsistent formats — The same type of value appears in different formats across records.

- One API doing many jobs — One setup API handles many different tasks instead of focusing on one clear responsibility.

- No easy filtering — Clients cannot easily ask for only the required data, so extra processing is needed.

- Higher failure risk — If one step fails, the full setup flow can be affected because many actions are tied together.

- Direct PeopleSoft reads — PeopleSoft tables are read by Setup operations. DCP does not allow this kind of direct access.

# 3. Goals, non-goals and success measures

| Goals | Non-goals (this release) |
|---|---|
| 1. Business users run the yearly setup end to end, without engineers.<br>2. BPL is the single source of plans, carriers and benefit types.<br>3. Only differences from the prior year are entered; everything else continues.<br>4. Nothing is offered to clients until the setup is approved and activated.<br>5. Validation and comparison with the prior year are automatic and stored.<br>6. Every action is recorded: who, what, when. | Writing to BPL.<br>Mapping one base plan to the plans of every OE quarter.<br>Carrier ZIP availability from BPL (CSV until BPL provides it).<br>Changes to enrollment, quoting or other downstream products.<br>Future scope (the design leaves room for it): base plans that span quarters (today each base plan belongs to one quarter).<br>Bundles built on the fly, and bundles across all exchanges.<br>Retiring the SM quarter once no existing clients remain. |

| Success measure | Target |
|---|---|
| Engineer actions per standard setup | None |
| Manual SQL during setup or validation | None |
| Setups with a recorded approval and full audit trail | 100% |
| Setups reconciled against the prior year after activation | 100% |
| Time from request to activated setup (business effort) | Baseline in the first cycle; target to be agreed [OI-9] |

# 4. Users and permissions

Admin: setup administrators. CDM: client data management users. Business: Insurance Services / benefits users. Viewer: anyone else with access.

| Action | Admin | CDM | Business | Viewer |
|---|---|---|---|---|
| Open or change a renewal window | Yes |  |  |  |
| Create a setup request | Yes | Yes |  |  |
| Work in Phases 02–04 and mark a phase complete | Yes | Yes | Yes |  |
| Approve or return a setup (not one they created) |  | Yes | Yes |  |
| Retry, cancel, or re-pull from BPL | Yes |  |  |  |
| View setups, previews, reports and history | Yes | Yes | Yes | Yes |

# 5. Process overview

One setup covers one exchange, one OE quarter and one plan year. Each phase has an exit condition that must be met before the next phase starts. The Benefit Plan Lifecycle below shows every step of the six phases and the exception paths E1 to E4.

# 6. Business rules

Functional requirements and acceptance criteria refer to these rules. The plan-year start date is the first day of the new plan year (the effective date entered on the setup). The day before it is the last day of the current plan year: records that stop end on that day.

| ID | Rule |
|---|---|
| BR-01 | One setup per exchange, OE quarter and plan year. A new one can be created only after the previous one is cancelled. |
| BR-02 | New plans, names and configuration start on the plan-year start date. Anything that stops ends on the last day of the current plan year. Open-ended records end on 9999-12-31. |
| BR-03 | Prior-year configuration that has not ended continues automatically; nothing is copied. A change to a record that is already in effect ends it on the last day of the current plan year and adds the changed version from the plan-year start date. |
| BR-04 | BPL plans are matched to BSS plans by the legacy plan ID that BPL sends, within the setup’s quarter. [BR-13] |
| BR-05 | Each plan is classified once when BPL data is loaded: New (not in BSS), Continuing (same name), Continuing – renamed (same ID, new name: the new name applies from the plan-year start date and the plan is not ended), Going away (in BSS but no longer in BPL). |
| BR-06 | Plans created by a setup are not offered to anyone until the setup is activated; then all of them become active together. |
| BR-07 | Going-away plans are proposed automatically. A user confirms each one or keeps it (with a reason) and can also end any other plan manually (with a reason). Confirmed plans end on the last day of the current plan year at activation. |
| BR-08 | New BPL benefit types are added to BSS as they are. If BSS should use a different benefit type, a user maps it, and the setup’s plans use the mapped type. |
| BR-09 | A BPL carrier (company level, e.g. Kaiser Permanente) maps to one or more BSS offering carriers (region level, e.g. Kaiser California). Each new plan gets a suggested offering carrier; users resolve the rest. The suggestion is taken first from the same plan in another quarter of the exchange. [BR-14] |
| BR-10 | The approver must not be the person who created the setup. |
| BR-11 | BSS never changes BPL. |
| BR-12 | Every change, decision, upload and status change is recorded with who, when, and the old and new values. |
| BR-13 | Each quarter has its own plan codes. A plan code is never shared between quarters, and it carries over from year to year within its quarter. Two quarters of the same exchange may have plans with the same benefit type and plan name but different plan codes; this is expected, not an error. |
| BR-14 | The same plan in another quarter of the same exchange is found by benefit type and plan name, not by plan code. |
| BR-15 | A plan’s benefit type never changes. A change of a plan’s carrier ends the plan’s current row on the last day of the current plan year and adds a new row from that date. A name change does not end the plan; the new name goes to the name history. [BR-05] Until carrier changes are built, the load reports a continuing plan whose BPL carrier changed as a warning, shown again in Phase 03, and the plan keeps its offering carrier. [OI-19, BPL-05] |

# 7. Functional requirements

Requirements, rules and acceptance criteria marked planned are agreed but not in the first release; the TDD lists each one with what happens until it is built (TDD 19.4).

## 7.1 Renewal window and setup request

| ID | Requirement |
|---|---|
| FR-01 | An Admin explicitly opens each renewal window (open and close dates) for an exchange, OE quarter and plan year, and can change it later; no window exists until an Admin creates it. A window is at most three months long: the close date is no later than three months after the open date. Changes do not affect setups already created. |
| FR-02 | An Admin or CDM user creates a setup by choosing exchange, OE quarter and plan year and entering the plan-year start date. Create is possible only while the window is open; otherwise the screen says why. |
| FR-03 | The setup list shows each setup’s scope, status, current phase and key dates, with filters. The setup page shows the six phases, who completed each and when, and the open issues of the current phase. |

## 7.2 Phase 01 – Pull and load

| ID | Requirement |
|---|---|
| FR-04 | The system picks up new setups automatically, oldest first, reads plans, carriers, benefit types, regions and base plans from BPL, and checks the whole response before using it. If the data cannot be read or is invalid, nothing is loaded and the setup shows the reason. [E1] |
| FR-05 | The system loads the data, adds new benefit types, classifies every plan, suggests a carrier for each new plan, proposes going-away plans, and shows a load summary. [BR-08, BR-05, BR-09, BR-07] |
| FR-06 | A plan that comes back after having gone away under the same plan ID is flagged for an Admin to resolve with BPL. [OI-25] |

## 7.3 Phase 02 – Benefit types and carriers

| ID | Requirement |
|---|---|
| FR-07 | Benefit types: users see each BPL benefit type marked “in BSS” or “new”, and can map a new one to an existing BSS type, or create a BSS benefit type (code, name and optional display order) and map the new one to it. Creating a benefit type is recorded. [BR-12] |
| FR-08 | Carriers: users see each BPL carrier with its offering carriers, create offering carriers (unique names) for new or unmapped BPL carriers, rename carriers (history kept), remove an offering carrier that no plan, base plan mapping, availability row, carrier rule or bundle plan uses (recorded, BR-12), and manage optional ZIP availability one row at a time or by CSV upload. |
| FR-09 | Exit “Benefit types and carriers ready”: the blocking benefit type and carrier rules (FND) pass. |

## 7.4 Phase 03 – Plan mapping

| ID | Requirement |
|---|---|
| FR-10 | Users see the setup’s plans by classification, filter to unresolved ones, and assign offering carriers one at a time or in bulk (only carriers mapped to the plan’s BPL carrier). |
| FR-11 | Users can correct a new plan’s name, category, flags, associated plan and regions; plan ID, quarter and dates cannot be changed. |
| FR-12 | Users decide each going-away proposal (confirm or keep with reason), one plan at a time or many at once with one reason for all kept plans, add manual going-away plans (with reason, one or many at once), and review or correct renamed plans’ new names. Confirmed plans show their end date, the last day of the current plan year. |
| FR-13 | Users review and correct each new plan’s base plan code and base and regional descriptions: one plan at a time, for many selected plans at once (one base plan code and description for all), or by CSV upload (plan code, base plan code, base plan description) with a result per row: accepted, skipped (no change) or rejected with the reason. |
| FR-14 | Exit “All plans mapped”: the blocking benefit type and carrier, BPL, plan, name, region and base-plan rules (FND, BPL, PLN, NAM, REG, BAS) pass. |

## 7.5 Phase 04 – Plan-year setup

| ID | Requirement |
|---|---|
| FR-15 | The plan-year configuration has six screens: Cohorts, Rule sets, Carrier rules, Bundles, Disability options and Supplements. Each screen lists its records with their parts (for example a rule set with its flags and configs, a bundle with its plans) on every date, each with its status (Active, Future, Expired); nothing is split into the current and the new plan year. Every change follows BR-03. |
| FR-16 | Step 5: the cohort for the quarter is reused and its new plan year (from the plan-year start date to the end of the plan year) is added. |
| FR-17 | Step 6: users manage rule sets, rule flags and configs, carrier rules (restriction up to 16 characters) and primary carrier links (within one rule set). |
| FR-18 | Step 7: users manage bundles (unique names), cohort bundles, bundle plans (search, filters, CSV upload) and NAICS default bundles. New plans are offered only through bundle plans. |
| FR-19 | Step 8 and 9: users manage disability options and option plans, bundle disability options, life and disability default plans, excess options and voluntary plan types. |
| FR-20 | Exit “Setup complete”: the blocking cohort, rule, bundle, NAICS, disability and date rules (COH, RUL, BUN, NAI, DIS, SUP, DAT) pass; full validation then runs automatically. |

## 7.6 Phase control

| ID | Requirement |
|---|---|
| FR-21 | A user completes a phase with “Mark phase complete”. The phase screen shows the phase’s checks before that, and “Mark phase complete” stays unavailable, with the reason, while a blocking check fails. If a blocking check still fails when the user completes the phase, the phase stays open and each failure links to the record to fix. [E2] |
| FR-22 | Phases are completed in order. Earlier phases stay editable until review; completing Phase 03 re-checks Phase 02, and completing Phase 04 re-checks Phases 02 and 03. |
| FR-23 | While a setup is awaiting approval or being activated, its plans, going-away decisions and configuration cannot be changed. |

## 7.7 Phase 05 – Review and approve

| ID | Requirement |
|---|---|
| FR-24 | Full validation runs all checks in section 8. With no blocking failure, the setup becomes Awaiting approval. |
| FR-25 | The preview shows counts and lists of New, Continuing, Renamed and Going-away plans (with source and decision), all configuration changes from the plan-year start date, comparisons with the prior year and the most recent quarter, and all warnings (the going-away share warning is prominent). It does not expire. |
| FR-26 | A CDM or Business user who did not create the setup approves it. Approval is blocked if BPL has changed since the pull; the user is told to run a re-pull. |
| FR-27 | A reviewer can return the setup to Phase 02, 03 or 04 with a reason; completed work is kept. [E3] |

## 7.8 Phase 06 – Activate and reconcile

| ID | Requirement |
|---|---|
| FR-28 | After approval the system activates the setup in one step: all its new plans become active together, confirmed going-away plans end on the last day of the current plan year, and renamed plans take their new names. If anything fails, nothing changes and an Admin can retry the activation. [E4] |
| FR-29 | The system refuses to activate if the setup changed after approval. |
| FR-30 | Downstream products (the BSS transactional service, plan mapping, bundles) see only active plans, and a setup's plans become visible to them the moment it is activated; they are not sent a notification in this release. The transactional service is the main consumer: through the setup’s existing plan API it reads the active plans for an employee’s state or region, and a bundle’s base plans with their regional plans. Planned, not in the first release: reading by state, region and bundle; until then the service reads all active plans of a quarter on a date. |
| FR-31 | Reconciliation runs automatically, the report is stored with the setup, and the setup becomes Completed. |

## 7.9 Exceptions, cancel and re-pull

| ID | Requirement |
|---|---|
| FR-32 | After E1 an Admin retries; the system reads BPL again without creating duplicate plans. |
| FR-33 | Before activation an Admin can cancel a setup: its plans and their names, regions and base plans are removed (they were never active), the setup is Cancelled, and a report lists configuration changed during the setup for manual review. |
| FR-34 | When BPL changes after the pull, an Admin runs a re-pull: new plans are added, dropped new plans are removed, dropped continuing plans become going-away proposals, renames are applied; work on unchanged plans is kept and the setup returns to Phase 03. |

## 7.10 Uploads and history

| ID | Requirement |
|---|---|
| FR-35 | CSV uploads (carrier ZIPs, bundle plans) reject wrong file types and missing columns before processing, give every row a result (accepted, skipped, rejected with reason), offer the results as a file, and are blocked during review and while the system is loading or activating. |
| FR-36 | Users can search the history of any setup or record and see old and new values side by side. [BR-12] |
| FR-39 | Planned, not in the first release. Notifications: when a setup becomes Awaiting approval, every eligible reviewer and the creator are notified; when it is Returned, Failed or Completed, the creator and everyone who completed a phase are notified. Notifications are in-app; email is optional per user. Each notification links to the setup. |

## 7.11 Automated validation and comparison

| ID | Requirement |
|---|---|
| FR-40 | Validation runs automatically after every BPL load and re-pull, when a phase is completed, before approval (full validation), after activation, and every night across all quarters and plan years. Every run is kept with the setup: what triggered it, when, the rule versions used and each result. It replaces the manual validation queries of the current process. |
| FR-41 | A user can run validation for a setup at any time, for all rules or one area (plans, regions, rules, bundles…), without changing data. Each failure lists the records that break the rule, with a link to the screen that fixes them; results can be downloaded as CSV (planned, not in the first release). |
| FR-42 | Rules are kept in a rule library: ID, area, description, how to fix, severity (blocking, warning, information), the phases it runs in, owner and version. An Admin adds, changes, enables or retires a rule; a second Admin approves it before it is used; a rule can be test-run against a setup first. Rules only read data. |
| FR-43 | Year-over-year comparison: for the setup’s quarter, everything in effect on the last day of the current plan year is compared with what will be in effect on the plan-year start date (before activation, the setup’s pending plans and decisions are included) for plans, names, regions, base plans, bundles, cohort bundles, bundle plans, NAICS defaults, rule flags and configs, carrier rules, and disability and life options. Quarter comparison: the most recent quarter of the same exchange (Appendix A), for example Q2 is compared with Q1, and Q1 with Q4 of the previous plan year; plans are matched across quarters by benefit type and plan name. [BR-14] Each difference shows added, removed or changed, with old and new values. Planned, not in the first release: the comparison of bundles, cohort bundles, bundle plans and NAICS defaults. |
| FR-44 | Planned, not in the first release. Every year-over-year difference is marked explained (made by the BPL load or by a recorded change in this setup) or unexplained. An unexplained difference blocks approval. |
| FR-45 | Planned, not in the first release. The comparison the reviewer approved is stored with the approval. After activation the comparison runs again and must be identical; any difference fails reconciliation and is shown to the Admin. |
| FR-46 | Live offering (home page): for a chosen plan year (default: the plan year in effect today), one tile per exchange and OE quarter shows what is live: the plan-year dates, the number of active plans, carriers, bundles and rules, and the setup that activated it, with who approved it and when. A quarter whose plan year is still being set up shows “setup in progress” and nothing of that setup. [BR-06] Opening a tile shows the quarter’s live plans (carrier, benefit type, name, regions, base plan) and its configuration (rules, bundles, disability and life, supplemental), read-only, for every role. |

## 7.12 Platform migration

| ID | Requirement |
|---|---|
| FR-37 | All legacy Setup APIs move to DCP with standard contracts; the legacy APIs are retired only after side-by-side comparison shows no unexplained differences. No Setup function reads PeopleSoft tables directly. |
| FR-38 | Before go-live, historical setups, bundles, carrier ZIPs, base mappings and realm configuration are migrated and reconciled (counts, keys, relationships, sampled values), and the business signs off the migration report. |

# 8. Validation and comparison

Validation is automatic and runs from one rule library. [FR-40 to FR-42] The same rules run for every exchange, quarter and plan year; only the setup’s parameters change. Blocking rules stop a phase or the approval; warnings are shown to the reviewer; information rows are listed only. The full rule list is in Appendix B.

| When | Trigger | What runs |
|---|---|---|
| After the BPL load or re-pull | Automatic | BPL rules and a first year-over-year comparison of plans |
| Phase 02, 03, 04 complete | Automatic | The blocking rules of that phase (for Phase 04, also those of Phases 02 and 03) |
| Any time | “Run validation” button | All rules or one area; data is not changed |
| Before approval | Automatic (full validation) | Every rule and both comparisons, kept as the approval evidence; the unexplained-change check is planned |
| After activation | Automatic (reconciliation) | Reconciliation rules; the comparison again, which must equal the approved one, is planned |
| Nightly | Scheduler | Rules across all quarters and plan years, to catch changes made outside the tool |
| Area | Rule IDs | What the rules protect |
| BPL intake | BPL-01 – 08 | The response is complete and valid, every plan landed, continuing plans still match BPL |
| Benefit types and carriers | FND-01 – 07 | Benefit types resolve, carriers are mapped and unique, availability is valid |
| Plans, names, regions, base plans | PLN-01 – 07, NAM-01, REG-01, BAS-01 – 03 | Every new plan is complete and correctly linked; going-away plans are decided |
| Cohort and rules | COH-01 – 02, RUL-01 – 06 | One cohort plan year from the plan-year start date, one rule set, required keys present, primary links valid |
| Bundles and NAICS | BUN-01 – 08, NAI-01 – 02 | Bundle plans point to real plans that stay; every bundle is usable; NAICS defaults resolve |
| Disability, life, supplemental | DIS-01 – 04, SUP-01 – 02 | Defaults and options point to plans that stay |
| Dates | DAT-01 – 04 | No overlapping versions; changes end on the last day of the current plan year and start on the plan-year start date |
| Comparisons | CMP-01 – 08 | Year-over-year and quarter differences; unexplained changes will block approval (planned) |
| Reconciliation | REC-01 – 06 | After activation: plans active, going-away ended, names applied, counts match, no orphans, comparison equals the approved one (planned) |

## 8.1 How data is compared

Nothing is copied between years, so a comparison is two “as of” views of the same tables: the quarter as of the last day of the current plan year against the quarter as of the plan-year start date. Records are matched on business keys, not database IDs (for example plan ID within a quarter, and benefit type + plan name across quarters; bundle name + carrier + base plan + benefit type for bundle plans; cohort + key for rule values).

| Example difference | Shown as | Explained by |
|---|---|---|
| KP-1001 “Kaiser HMO Gold” → “Kaiser Gold HMO 2027” | Changed (name) | BPL load (rename) |
| AE-3999 ends 31 Dec 2026 | Removed | Going-away decision by the user |
| Rule config MAX_EMPLOYEES 100 → 150 | Changed (value) | Change recorded in this setup |
| Bundle plan added with no record in the setup | Added | Unexplained — blocks approval |

# 9. Acceptance criteria

Each criterion is a business-level test. “Covers” lists the requirements and rules it proves; together they cover every FR and BR.

| ID | Scenario (Given / When / Then) | Covers |
|---|---|---|
| AC-01 | Given an Admin and a scope with no window. When the Admin saves open and close dates, then a second window for the same scope. Then the first is saved; the second is refused; a CDM user cannot open or change windows. A window whose close date is more than three months after its open date is refused. | FR-01 |
| AC-02 | Given a window with a setup already created. When the Admin changes its dates. Then the change is recorded with old and new values and the setup is unaffected. | FR-01, BR-12 |
| AC-03 | Given an open window and a CDM user. When the user creates a setup with a plan-year start date of 1 Jan 2027. Then one setup is created in Phase 01 with plan year 1 Jan 2027 to 31 Dec 2027. | FR-02 |
| AC-04 | Given a closed or missing window, or a Business user. When they try to create a setup. Then Create is unavailable and the reason is shown. | FR-02, §4 |
| AC-05 | Given an open setup for a scope, and two users creating the same scope at the same moment. When the setups are submitted. Then only one exists; after it is cancelled a new one can be created. | BR-01, FR-33 |
| AC-06 | Given setups in several states. When a user opens the list and one setup. Then the list and filters show scope, status, phase and dates; the setup shows who completed each phase and when. | FR-03 |
| AC-07 | Given BPL returns duplicate plan IDs, a missing required value, or is unavailable. When the system picks up the setup. Then nothing is loaded and the setup shows Failed with the reason. [E1] | FR-04 |
| AC-08 | Given BPL sends benefit type VIS2 (new), plan P1 (not in BSS), P2 (same name), KP-1001 renamed “Kaiser Gold HMO 2027”, and omits active plan P3. When the load finishes. Then VIS2 is added; P1 is New and not offered; P2 is Continuing and untouched; KP-1001 is Renamed with the new name from the plan-year start date and not ended; P3 is a pending going-away proposal and still active. | FR-05, BR-04, BR-05, BR-06, BR-08 |
| AC-09 | Given new plans whose BPL carrier maps to one offering carrier, to several, or to none. When the load finishes. Then the first gets that carrier, the others get a suggestion where one carrier is clearly right, otherwise “unresolved”, with the reason shown. | FR-05, BR-09 |
| AC-10 | Given BPL sends a plan ID that already went away in this quarter. When the load finishes. Then the plan is flagged for Admin resolution and Phase 03 cannot complete until it is resolved. | FR-06, BPL-06 |
| AC-11 | Given new benefit type VIS2 used by new plans. When a user maps VIS2 to VIS. Then the setup’s VIS2 plans use VIS. | FR-07, BR-08 |
| AC-12 | Given BPL carrier “HighMark” with no offering carrier. When a user creates “HighMark PA” for it, and later renames it. Then HighMark is no longer unmapped, its unresolved plans get a suggestion, the rename starts on the plan-year start date and the old name is kept in history; a duplicate name is refused. | FR-08, BR-03 |
| AC-13 | Given an offering carrier. When a user adds and removes ZIP rows, and uploads a ZIP CSV with a valid, a duplicate, an unknown-carrier and a bad-ZIP row. Then rows are added from the plan-year start date; CSV rows are accepted, skipped, rejected and rejected, each with a reason. | FR-08, FR-35 |
| AC-14 | Given a BPL carrier used by a new plan without an offering carrier. When a user marks Phase 02 complete. Then the phase stays open and FND-02 is listed; once mapped, Phase 03 starts. | FR-09, FR-21 |
| AC-15 | Given twenty unresolved new plans of one BPL carrier. When a user bulk-assigns an offering carrier. Then all twenty and their base plan mappings get it; carriers of other BPL carriers are not offered. | FR-10 |
| AC-16 | Given a new plan. When a user edits its name and regions, then tries to change its plan ID. Then the edits are saved and recorded; the plan ID cannot be changed. | FR-11, BR-12 |
| AC-17 | Given a going-away proposal and an active plan still in BPL. When a user keeps the proposal without a reason, then with one, and ends the other plan manually with a reason. Then keeping without a reason is refused; the decisions are saved; neither plan ends before activation. | FR-12, BR-07 |
| AC-18 | Given a new plan’s base plan mapping. When a user corrects the base code and descriptions. Then the corrections are saved and recorded. | FR-13 |
| AC-19 | Given a new plan without a carrier, or an undecided going-away proposal. When a user marks Phase 03 complete. Then the phase stays open with the failing checks; once fixed, Phase 04 starts. | FR-14, FR-21 |
| AC-20 | Given a bundle active since 2025 with no end date, and a plan-year start date of 1 Jan 2027. When a user opens the bundles screen. Then it shows for 2027 as “continues”; nothing was copied. | FR-15, BR-03 |
| AC-21 | Given a rule flag in effect, a rule flag added in this setup, and a bundle that should stop. When a user changes the first, deletes the second and ends the bundle. Then the first ends on the last day of the current plan year with a new version from the plan-year start date; the second is removed; the bundle ends on the last day of the current plan year. | FR-15, BR-02, BR-03 |
| AC-22 | Given no plan year on the cohort for the plan-year start date. When a user marks Phase 04 complete, adds the plan year, and tries again. Then the first attempt fails COH-02; the second passes. | FR-16, FR-20 |
| AC-23 | Given a 17-character restriction, a primary link across rule sets, a duplicate bundle name, a bundle plan for an unknown base plan, a disability plan outside the quarter. When each is saved. Then each is refused with a clear message. | FR-17, FR-18, FR-19 |
| AC-24 | Given excess options and voluntary plan types. When a user adds, ends and reorders them. Then the changes follow BR-03 and the order is kept. | FR-19 |
| AC-25 | Given a setup in Phase 01 or 02. When a user tries to complete Phase 04. Then it is refused; phases complete in order. | FR-22 |
| AC-26 | Given a setup in Phase 04. When a user fixes a Phase 03 mapping and completes Phase 04. Then the fix is kept and Phases 02 and 03 are re-checked. | FR-22 |
| AC-27 | Given a setup awaiting approval. When anyone edits its plans, decisions or configuration. Then the change is refused until the setup is returned or completed. | FR-23 |
| AC-28 | Given Phase 04 complete with one blocking failure. When full validation runs. Then the setup stays in Phase 04 with the failure listed. | FR-24, FR-21 |
| AC-29 | Given Phase 04 complete, no blocking failure, going-away plans at 15% of active plans. When full validation runs. Then the setup is Awaiting approval; the preview shows every item in FR-25 with a prominent going-away warning, and is still available 60 days later. | FR-24, FR-25 |
| AC-30 | Given a setup created by user U. When U tries to approve it, then another CDM user approves it. Then U cannot approve; the other user’s approval is recorded with time. | FR-26, BR-10 |
| AC-31 | Given BPL changed since the pull. When a reviewer approves. Then approval is refused with the instruction to run a re-pull. | FR-26 |
| AC-32 | Given a setup awaiting approval. When a reviewer returns it to Phase 03 without a reason, then with one. Then the first is refused; the second returns it to Phase 03 with Phase 02 work kept. | FR-27 |
| AC-33 | Given an approved setup with 40 new, 3 renamed and 5 confirmed going-away plans. When activation runs. Then at one moment all 40 become active, the 5 end on the last day of the current plan year and the 3 take their new names; downstream products see the new plans at once. | FR-28, FR-30, BR-06, BR-07 |
| AC-34 | Given an activation that fails part-way, or a setup changed after approval. When activation runs. Then nothing changes and the setup shows Failed with the reason; an Admin retries the activation only. | FR-28, FR-29 |
| AC-35 | Given a downstream product. When it reads plans for the quarter before and after activation. Then before, it sees none of the setup’s new plans; after, it sees all of them. | FR-30, BR-06 |
| AC-36 | Given an activated setup. When reconciliation finishes. Then the report is stored and the setup is Completed. [REC-01 to REC-06, CMP-01 to CMP-08] | FR-31 |
| AC-37 | Given a setup that failed with E1. When an Admin retries. Then BPL is read again and no plan is duplicated; non-admins cannot retry. | FR-32 |
| AC-38 | Given a setup in Phase 04 with 40 new plans and changed configuration. When an Admin cancels it. Then the 40 plans and their details are removed, the setup is Cancelled, and a report lists the configuration changes; an activated setup cannot be cancelled. | FR-33 |
| AC-39 | Given BPL adds a plan, drops a new plan, drops a continuing plan and renames one after the pull. When an Admin runs a re-pull. Then the four changes are applied as in FR-34, other work is kept, and the setup is back in Phase 03. | FR-34 |
| AC-40 | Given an .xlsx file, a CSV missing a column, or an upload during review. When it is uploaded. Then it is refused before any row is processed. | FR-35 |
| AC-41 | Given a bundle plan CSV with one row for an unknown bundle. When it is uploaded in Phase 04. Then valid rows are added from the plan-year start date and the bad row is rejected with its reason. | FR-35, FR-18 |
| AC-42 | Given changes made in a setup. When a user searches the history by setup and record. Then every change shows who, when, and old and new values. | FR-36, BR-12 |
| AC-43 | Given any setup. When the BPL data is read and loaded. Then nothing is written back to BPL. | BR-11 |
| AC-44 | Given each role. When they try every action in section 4. Then allowed actions work; others are unavailable and refused. | §4 |
| AC-45 | Given a legacy Setup API and its DCP replacement. When both answer the same requests during dual running. Then responses match apart from agreed changes; the legacy API is retired only after callers move; no PeopleSoft table is read directly. | FR-37 |
| AC-46 | Given the historical migration. When it completes. Then all required records are present, counts, keys, relationships and sampled values reconcile, and the business signs off the report. | FR-38 |
| AC-47 (planned) | Given a setup completed by CDM user A, with B and C eligible reviewers. When it becomes Awaiting approval, then is returned, then completed. Then B and C are notified of the approval request; A is notified of the return and of the completion; each notification opens the setup. | FR-39 |
| AC-48 | Given a setup whose BPL load has just finished. When the user opens the setup. Then a validation run started by the load is listed with its BPL rule results; no one had to start it. | FR-40 |
| AC-49 | Given a setup in Phase 04 with a bundle plan for an unknown base plan. When a user runs validation for the Bundles area. Then BUN-03 fails and lists that bundle plan with a link to fix it; no data changed; the CSV download (planned) has the same rows. | FR-41 |
| AC-50 | Given an Admin who adds a new rule. When they test-run it on a setup and save it, and a second Admin approves it. Then the test run shows results without affecting the setup; the rule is used only after approval; the previous version stays in history. | FR-42 |
| AC-51 | Given Q1 2026 with plans A, B and C and bundle plan X; the 2027 setup adds D, ends C, renames B and adds bundle plan Y. When the user opens the comparison. Then D and Y show as added, C as removed, B as changed with old and new names, A and X as unchanged; all differences are explained (bundle plans in the comparison and the explained marking are planned). | FR-43 |
| AC-52 | Given a TN-III Q2 setup and the TN-III Q1 plans, which have different plan codes. When the user opens the quarter comparison of Q2. Then plans are matched by benefit type and plan name, and the comparison lists plans only in Q1, plans only in Q2, and matched plans whose carrier differs. | FR-43, BR-14 |
| AC-53 (planned) | Given a rule config value changed directly in the database during the setup, not through the setup screens. When full validation runs before approval. Then the difference is marked unexplained and approval is blocked until it is corrected or recorded. | FR-44 |
| AC-54 (planned) | Given an approved setup. When it is activated. Then the comparison after activation equals the approved one and reconciliation passes; if any record differs, reconciliation fails and lists it. | FR-45 |
| AC-55 | Given a completed quarter where a plan’s end date is changed outside the tool. When the nightly run finishes. Then the broken rule is reported and an alert is raised. | FR-40 |
| AC-56 | Given TN-III Q1 2027 activated with 40 plans and TN-III Q2 2027 still in setup. When a Viewer opens the home page for plan year 2027. Then the Q1 tile shows 40 plans and its activation; the Q2 tile shows “setup in progress” and none of its new plans; opening Q1 shows its plans and configuration with no edit actions; switching the year to 2026 shows the 2026 offering. | FR-46, BR-06 |
| AC-57 | Given new BPL type VIS2. When a user creates BSS type VISP and maps VIS2 to it. Then VISP exists, the setup’s VIS2 plans use VISP, and the creation is recorded. | FR-07 |
| AC-58 | Given offering carrier “aetna” with no plans and “Aetna Texas” with plans. When a user removes each. Then “aetna” is removed and recorded; removing “Aetna Texas” is refused with the reason. | FR-08 |
| AC-59 | Given 40 new plans. When a user sets one base plan for 12 selected plans, and uploads a base plan CSV with a changed, an unchanged, an unknown-plan and a continuing-plan row. Then the 12 mappings change together; the CSV rows are accepted, skipped, rejected and rejected, each with a reason. | FR-13 |
| AC-60 | Given a blocking Phase 03 check fails. When the user opens Plan mapping. Then the failing check is shown with a link to its plans, and “Mark phase complete” is unavailable with the reason. | FR-21 |

# 10. Non-functional requirements (business view)

| Area | Requirement |
|---|---|
| Timeliness | A BPL load of about 3,000 plans completes within 30 minutes; activation within 5 minutes. |
| Integrity | A load, activation or cancel either completes fully or changes nothing. |
| Availability | The setup UI is available during renewal windows with standard DCP availability. |
| Usability | Screens meet WCAG 2.1 AA; every blocking issue links to the record to fix. |
| Audit and retention | History, previews, uploads and reports are kept for the agreed period. [OI-7] |
| Security | Access follows section 4 through DCP sign-on; no data other than benefit plan setup data is stored. |

# 11. Assumptions and dependencies

- A1 — Nothing downstream reads next-plan-year configuration before the setup is activated. The transactional service reads bundle plans; whether bundle data must also wait for activation is still to be decided.

- A2 — Confirmed; now business rule BR-13.

- A3 — Historical data is migrated before the first yearly setup; migrated plans are active.

- D1 — BPL provides plans, carriers, benefit types, regions and base plans for an exchange and quarter. [OI-26]

- D2 — Downstream products read active plans only (the BSS transactional service, plan mapping, bundles). The transactional service is built in the next phase, in parallel by another team, and reads through the setup’s existing APIs; how it supplies the employee’s state or region and the client’s bundle is decided when the api-bss APIs are migrated.

- D3 — A PeopleSoft read service is available for the plan-to-employee comparison. [CMP-07]

- D4 — BPL holds the plan attributes; BSS stores only what the setup needs.

- D5 — The plan mapping service identifies plan replacements and mappings, and the bundle service identifies bundles. BSS uses them and does not duplicate them (service contracts to be confirmed).

# 12. Open business decisions

Technical open items and build defaults are tracked in the TDD.

| ID | Decision needed | Proposed answer |
|---|---|---|
| OI-5 | Rules for default and bundle-exclusive plans. | Flags editable, no extra rules. |
| OI-6 | ZIP CSV format, duplicates, add or replace. | Carrier, ZIP, county, state; add only; skip duplicates. |
| OI-7 | Retention of setups, previews, uploads and history. | Keep until a policy is set. |
| OI-9 | Target time per setup; do reconciliation failures block Completed? | Baseline first cycle; reconciliation reports only. |
| OI-10 | Source and format of the DRT workbook. | Comparison CMP-08 not run until defined. |
| OI-11 | Which prior-year and previous-quarter setups to compare with. | Decided: the same exchange and quarter last year, and the most recent quarter of the exchange (Appendix A). |
| OI-13 | How many past plan years to migrate. | Current and prior plan year. |
| OI-16 | Who signs off the migration. | Business owner plus engineering lead. |
| OI-19 | Apply other BPL attribute changes of continuing plans? | No; warn only, including a changed BPL carrier. [BPL-05] Handling a carrier change as BR-15 says (end the row, add a new one) follows a data-model review. |
| OI-22 | BPL removes or renames a mapped benefit type. | Keep the BSS type; warn in Phase 02. |
| OI-25 | A plan returns after going away under the same ID. | Admin resolves with BPL (new plan ID). |
| OI-27 | Business timezone for renewal windows. | To confirm (system default UTC). |
| OI-30 | Which rule flag and config keys are mandatory per exchange. [RUL-03] | Business to provide the list; rule off until then. |
| OI-31 | Which benefit types every bundle must contain. [BUN-07] | MED required; others to confirm. |
| OI-32 | Is there a reference list of valid region codes, or is BPL the source? [REG-01] | BPL is the source; format check only. |
| OI-33 | Thresholds for plan-count change and going-away share. [BPL-08, PLN-06] | 10% each. |

# Appendix A. Exchanges and OE quarters

| Exchange | OE quarters, in order, with the plan-year start date |
|---|---|
| TN-I | AC (1 Jan) |
| TN-II | SM (1 Apr), SY (1 Apr) |
| TN-III | Q1 (1 Jan), Q2 (1 Apr), Q3 (1 Jul), Q4 (1 Oct) |
| TN-IV | 8Y (1 Oct) |
| TN-XI | AL (1 Jan) |

Every plan year is 12 months. TN-III has one setup every three months, one per quarter.

Most recent quarter (used by the quarter comparison, FR-43): TN-III Q2 is compared with Q1, Q3 with Q2, Q4 with Q3, and Q1 with Q4 of the previous plan year. TN-II SY is compared with SM. SM and the exchanges with one quarter (TN-I, TN-IV, TN-XI) have no quarter comparison.

SM has different plans from SY, is closed to new clients (prospects), and will be retired once no existing clients remain.

Bundles at low, medium and high levels are already in use.

# Appendix B. Validation rule catalogue

Initial rules of the rule library. “When” is the phase (01–06), the load, or the nightly run. Rules that depend on an open item use its proposed answer until it is confirmed.

| ID | Rule | Severity | When |
|---|---|---|---|
| BPL-01 | Response is for the requested exchange and quarter and has plans | Blocking | Load |
| BPL-02 | Plan IDs are unique and at most 24 characters | Blocking | Load |
| BPL-03 | Every plan has name, base plan code, 2-letter situs, and a benefit type and carrier in the response | Blocking | Load |
| BPL-04 | Every BPL plan landed in BSS (new or continuing) | Blocking | Load |
| BPL-05 | Continuing plans: BPL benefit type, situs, category and carrier equal BSS | Warning | Load, 03, 05 |
| BPL-06 | No plan returns after going away under the same ID | Blocking | Load, 03 |
| BPL-07 | Associated (dependent / HSA) plan exists in BPL or BSS | Blocking | Load, 03 |
| BPL-08 | Plan count changed more than the threshold vs the prior year [OI-33] | Warning | Load |
| FND-01 | A new plan’s benefit type exists; the mapped type is used when set | Blocking | 02 |
| FND-02 | Every BPL carrier used by a new plan has an offering carrier | Blocking | 02 |
| FND-03 | A benefit-type mapping points to a type that is not itself mapped | Blocking | 02 |
| FND-04 | Offering carrier names are unique (ignoring case) | Blocking | 02 |
| FND-05 | Each carrier has exactly one name in effect on the plan-year start date | Blocking | 02 |
| FND-06 | Availability: valid state and ZIP, no duplicate rows in effect | Blocking | 02 |
| FND-07 | A carrier with plans in a state has availability there (when used) | Warning | 02, 03 |
| PLN-01 | Every new plan has an offering carrier | Blocking | 03 |
| PLN-02 | A new plan’s carrier is mapped to its BPL carrier | Blocking | 03 |
| PLN-03 | The same plan in other quarters of the exchange has the same carrier and situs [BR-14] | Warning | 03 |
| PLN-04 | The associated plan is active in the quarter and not going away | Blocking | 03 |
| PLN-05 | Every going-away proposal is decided; kept plans have a reason | Blocking | 03 |
| PLN-06 | Going-away plans above the threshold share of active plans [OI-33] | Warning | 05 |
| PLN-07 | No plan of a completed or cancelled setup is left inactive | Blocking | Nightly |
| NAM-01 | Every plan active on the plan-year start date has a name on the plan-year start date; renamed plans have their name from the plan-year start date | Blocking | 03 |
| REG-01 | Every new plan has at least one region; no duplicate region or sub-region | Blocking | 03 |
| BAS-01 | Every new plan has a base plan mapping from the plan-year start date with a carrier | Blocking | 03 |
| BAS-02 | The base-mapping carrier equals the plan’s carrier | Blocking | 03 |
| BAS-03 | Every active plan has exactly one base mapping in effect | Blocking | 03, Nightly |
| COH-01 | Exactly one cohort per quarter | Blocking | 04 |
| COH-02 | The cohort has the new plan year, from the plan-year start date to its end; the prior plan year ends the day before | Blocking | 04 |
| RUL-01 | Exactly one rule set in effect on the plan-year start date per cohort | Blocking | 04 |
| RUL-02 | No duplicate rule flag or config key in a rule set on the plan-year start date | Blocking | 04 |
| RUL-03 | Mandatory rule flag and config keys are present [OI-30] | Blocking | 04 |
| RUL-04 | No duplicate carrier rule (rule set, carrier, benefit type) on the plan-year start date | Blocking | 04 |
| RUL-05 | A carrier rule’s carrier has active plans of that benefit type | Warning | 04 |
| RUL-06 | Primary carrier links stay within one rule set and point to a primary rule | Blocking | 04 |
| BUN-01 | Bundle names are unique among bundles in effect | Blocking | 04 |
| BUN-02 | Each cohort bundle points to a bundle in effect and to its cohort’s rule set | Blocking | 04 |
| BUN-03 | Each bundle plan’s base plan, carrier and benefit type exist | Blocking | 04 |
| BUN-04 | The bundle-plan carrier equals the base-mapping carrier | Blocking | 04 |
| BUN-05 | No duplicate bundle plans in effect | Blocking | 04 |
| BUN-06 | No bundle plan points only to going-away plans | Blocking | 04 |
| BUN-07 | Every cohort bundle has bundle plans of the required benefit types [OI-31] | Blocking | 04 |
| BUN-08 | Every new plan is in at least one bundle | Warning | 05 |
| NAI-01 | Each NAICS default points to a cohort bundle in effect on the plan-year start date | Blocking | 04 |
| NAI-02 | One default per NAICS code per cohort; code is 2–6 digits | Blocking | 04 |
| DIS-01 | Life and disability defaults and option plans point to plans that stay | Blocking | 04 |
| DIS-02 | An option plan’s benefit type equals its plan’s benefit type | Blocking | 04 |
| DIS-03 | Each bundle disability option points to an option in effect on the plan-year start date | Blocking | 04 |
| DIS-04 | One default per bundle and benefit type; one primary plan per option | Warning | 04 |
| SUP-01 | Voluntary plan types: benefit type exists, display order unique | Blocking | 04 |
| SUP-02 | Excess option codes unique per rule set | Blocking | 04 |
| DAT-01 | Effective date is on or before end date | Blocking | All, Nightly |
| DAT-02 | No overlapping versions per business key | Blocking | All, Nightly |
| DAT-03 | Records changed by the setup end on the last day of the current plan year or start on the plan-year start date | Blocking | 05 |
| DAT-04 | Open end dates are exactly 31 Dec 9999 | Blocking | Nightly |
| CMP-01 | Plans: quarter as of the last day of the current plan year vs as of the plan-year start date | Info | Load, 05, 06 |
| CMP-02 | Plans: the most recent quarter of the exchange vs this quarter, matched by benefit type and plan name [BR-14] | Info | 05, 06 |
| CMP-03 | Bundles, cohort bundles, bundle plans and NAICS defaults, year over year (planned) | Info | 05, 06 |
| CMP-04 | Rule flags, configs and carrier rules, year over year (ACA FPL amount excluded) | Info | 05, 06 |
| CMP-05 | Any year-over-year difference without a BPL load or recorded change (planned) | Blocking | 05, 06 |
| CMP-06 | Vendor plan mapping rows added, removed or changed (planned) | Info | 05, 06 |
| CMP-07 | Plan-to-employee mapping changes (PeopleSoft read service) (planned) | Info | 06 |
| CMP-08 | Differences from the DRT workbook (not run until OI-10) | Info | 06 |
| REC-01 | Every new plan of the setup is active | Blocking | 06 |
| REC-02 | Every confirmed going-away plan ends on the last day of the current plan year | Blocking | 06 |
| REC-03 | Every renamed plan shows its new name from the plan-year start date | Blocking | 06 |
| REC-04 | Counts per class equal the approved preview | Blocking | 06 |
| REC-05 | No name, region or base-mapping record without its plan | Blocking | 06 |
| REC-06 | The comparison after activation equals the approved comparison (planned) | Blocking | 06 |

# Appendix C. Glossary

| Term | Meaning |
|---|---|
| BPL | Benefit Plan Library: the source of plans, carriers and benefit types. |
| BPL carrier / offering carrier | Company-level carrier in BPL / region-level carrier in BSS. |
| Plan-year start date | First day of the new plan year of a setup. The day before it is the last day of the current plan year. |
| Most recent quarter | The quarter of the same exchange that started most recently before the setup’s quarter (Appendix A). |
| Activation | The single step that makes all plans of an approved setup active. |
| Cohort / cohort plan year | Clients grouped by OE quarter / one plan year of that cohort. |
| CDM | Client data management users. |
| Rule library | The approved, versioned list of validation rules the system runs automatically. |
| Unexplained difference | A year-over-year difference not made by the BPL load or by a recorded change in the setup. |

# Appendix D. Change history

| Version | Changes |
|---|---|
| 1.8 · 6 Dec 2026 | Requirements that are not in the first release are marked planned (FR-30 filters, FR-39, the FR-41 CSV download, part of FR-43, FR-44, FR-45, CMP-03, CMP-05 to CMP-07, REC-06 and their acceptance criteria). The same plan in another quarter is matched by benefit type and plan name. IDs are tags at the end of each sentence [D-35]. The API Specification is listed under related documents. |
| 1.7 · 5 Dec 2026 | FR-30 and AC-33: downstream products read the active plans and are not sent a notification in this release [D-38]. |
| 1.6 · 30 Nov 2026 | FR-15: six configuration screens, every record with its status [D-31]. Lifecycle diagram in the E2E and TDD house style. The BSS transactional service is the main consumer (FR-30, A1, D2). Phase 02 renamed “Benefit types and carriers” (was “Foundation”). Benefit Plan Lifecycle diagram in section 5. Phase 02 and 03 redesign: FR-07, FR-08, FR-12 to FR-14, FR-21, FR-22, BR-15, Appendix B. |
