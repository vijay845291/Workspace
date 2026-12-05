<!-- Generated from ABIS-BSS NexGen Data Setup – PRD V3.docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS NexGen Data Setup – PRD V3

| Document | Version | Date | Status |
|---|---|---|---|
| BSS NexGen Setup PRD | V3 | 26 Nov 2026 | Draft for review |

How to use this document. Sections 6–13 are the build specification. Every functional requirement (FR) has an ID, and every acceptance criterion (AC) lists the FRs it proves. A team or a code-generation agent should be able to build the data model changes, scheduler, APIs, UI and validation from these sections alone. Where a decision is still open, section 15 gives the default to build so that work is not blocked.

# 1. Executive summary

| The yearly BSS setup (plans, mappings, carriers and bundles for five exchanges and every OE quarter) is manual and engineer-driven today (section 2).<br>It becomes a six-phase workflow in the Business UI. A scheduler loads BPL data (read-only) directly into the BSS tables; business users map carriers and plans and change only what differs from the prior year; a reviewer approves; the scheduler activates all plans of the setup in one step and reconciles the result. Setup data and APIs move to MySQL and DCP, with no direct PeopleSoft reads and no manual SQL. |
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

## 3.1 Goals

- G1 — Run the yearly setup for any exchange and OE quarter from the Business UI, without engineers, files or manual SQL.

- G2 — Use BPL as the single source of plan, carrier and benefit-type data; BSS only maps and configures it.

- G3 — Change only what differs from the prior year; everything else continues automatically.

- G4 — Make every setup reviewable and approvable by the business before any plan becomes active.

- G5 — Validate and reconcile automatically, with a stored report per setup.

- G6 — Record who did what and when for every setup, change, approval and failure.

- G7 — Move Setup data and APIs to DCP and MySQL, with no direct PeopleSoft reads.

## 3.2 Non-goals (this release)

- Writing to BPL in any form.

- Mapping one base plan to the plans of every OE quarter (the data model already allows it).

- Carrier ZIP availability sourced from BPL (CSV upload until BPL provides it).

- Changing PeopleSoft writes owned by Admin or Transactional flows.

- Enrollment, quoting or any downstream consumer changes beyond reading active plans through the view in FR-ACT-05.

# 4. Scope, assumptions and dependencies

## 4.1 In scope

Everything specified in sections 6–13: renewal windows and setup requests, the scheduler (load, activation, reconciliation), Business UI screens for every phase, validation, approval, exceptions, uploads, audit, DCP APIs and the historical data migration.

## 4.2 Assumptions

- A1 — Nothing downstream reads next-plan-year configuration (rules, bundles, defaults) before the setup is activated. Plans are additionally protected by the activation gate.

- A2 — The legacy plan ID sent by BPL equals offering_benefit_plan.offering_benefit_plan_code and is unique within an OE quarter.

- A3 — OE quarter codes are unique across exchanges (Appendix A), so the quarter identifies the exchange.

- A4 — The historical migration (FR-MIG) has loaded all existing plans, carriers, mappings and configuration before the first yearly setup runs. Migrated plans have no setup request ID and are active.

- A5 — One setup request covers exactly one exchange, OE quarter and plan year.

## 4.3 Dependencies

| Dependency | Used for |
|---|---|
| BPL service (read-only) | Benefit types, carriers, plans, regions, base-to-regional mapping (section 7.4). |
| DCP platform: authentication, RBAC, scheduler lock, event bus | Roles (section 5), run lock, setup events (section 12). |
| Plan mapping service on DCP | Consumer of the setup-activated event. |
| Admin and Transactional services | Existing PeopleSoft writes stay with them. |
| PeopleSoft HR database (read-only) | Plan-to-employee mapping comparison during reconciliation. |
| Object storage | BPL payloads and uploaded CSV files. |
| Prior-year and previous-quarter Setup data | Classification, carrier suggestions and comparisons. |
| Legacy validation SQL scripts | Reference for the check catalogue (section 10). |

# 5. Users, roles and permissions

Admin: setup administrators. CDM: client data management users. Business: Insurance Services / benefits users. Viewer: any other permitted user. The scheduler acts as SYSTEM.

| Action | Admin | CDM | Business | Viewer |
|---|---|---|---|---|
| Create or edit a renewal window | Yes |  |  |  |
| Create a setup request | Yes | Yes |  |  |
| Edit Phase 02–04 data; mark a phase complete | Yes | Yes | Yes |  |
| Approve or return (not the request creator) |  | Yes | Yes |  |
| Retry, cancel, delta re-pull | Yes |  |  |  |
| Upload CSV (ZIPs, bundle plans) | Yes | Yes | Yes |  |
| View requests, previews, reports, audit | Yes | Yes | Yes | Yes |

Every API enforces this matrix server-side; the UI hides actions a user cannot perform. A denied action returns HTTP 403 and is audited.

# 6. Solution overview

## 6.1 Design principles

- Direct writes, no staging. BPL data and configuration changes are written straight to the BSS tables. There are no staging or copy tables.

- Effective dating. New rows start on the new plan-year start date (plan_year_start_date). Rows that stop end on the day before it. The open end date is always 9999-12-31.

- Prior year continues. Configuration rows with end date 9999-12-31 carry into the new plan year without copying. A setup only adds rows or ends rows.

- No in-place edits of effective rows. Changing a row that is already effective ends it on the day before the new plan-year start and inserts a new row from that date. A row created in the current setup (not yet effective) can be edited or deleted in place.

- Activation gate. Plans created by a setup carry its setup_request_id and stay inactive until the setup is activated. A plan is active when setup_request_id is empty or its setup request has activated_at set. Child rows follow their plan.

- One scheduler run at a time. The run lock is held only while the scheduler loads (Phase 01) and activates (Phase 06).

- Everything audited. Every create, update, delete, status change and upload is written to audit_log with old and new values.

## 6.2 Process flow: Benefit Plan Lifecycle

# 7. Data model

## 7.1 Existing tables used by the setup

Defined in “BSS Master Setup Final.sql” (columns are not repeated here). All are effective-dated unless noted; each has a screen in Phase 02, 03 or 04.

| Phase / step | Tables |
|---|---|
| 02 · 1 Benefit types | benefit_type (not dated) |
| 02 · 2 Carriers | offering_carrier (not dated; bpl_carrier links to the BPL carrier), offering_carrier_name, offering_carrier_availability |
| 01 / 03 · Plans | offering_benefit_plan (key: plan code + OE quarter), offering_benefit_plan_name, offering_benefit_plan_regions |
| 03 · 4 Regional mapping | offering_base_benefit_plan_mapping |
| 04 · 5 Cohorts | cohort (not dated), cohort_plan_year |
| 04 · 6 Offering rules | offering_rule_set, offering_rule_flag, offering_rule_config, carrier_rule, carrier_rule_primary |
| 04 · 7 Bundles | bundle, cohort_bundle, bundle_plan, naics_default_bundle |
| 04 · 8 Life and disability | disability_option, disability_option_plan (not dated), bundle_disability_option, bundle_life_disability_default_plan |
| 04 · 9 Excess and voluntary | benefit_supplement_excess_option, benefit_supplement_voluntary_plan_type |

## 7.2 Additions (“BSS Setup Workflow Additions V3.sql”)

| Object | Definition |
|---|---|
| renewal_window (table) | id, exchange_code, open_enrollment_quarter, plan_year, open_date, close_date, audit columns. Unique (exchange_code, open_enrollment_quarter, plan_year). close_date ≥ open_date. |
| setup_request (table) | id, renewal_window_id, exchange_code, open_enrollment_quarter, plan_year, plan_year_start_date, plan_year_end_date, status, current_phase, returned_to_phase, return_reason, failure_cause, attempt_no, bpl_pulled_at, bpl_payload_sha256, bpl_payload_location, going_away_plans (JSON), approved_by, approved_at, approved_fingerprint, activated_at, completed_at, validation_report (JSON), reconciliation_report (JSON), audit columns. Generated open_key enforces one non-cancelled request per exchange, quarter and plan year. |
| audit_log (table) | id, setup_request_id, entity_table, entity_key, action (CREATE, UPDATE, DELETE, STATUS, PHASE, UPLOAD), old_value (JSON), new_value (JSON), actor, actor_role, acted_at. Insert-only. |
| offering_benefit_plan.setup_request_id (column) | Set on plans created by a setup. Activation key. Never overwritten. |
| benefit_type.mapped_benefit_type_code (column) | Self-reference. When set, plans loaded from BPL with this benefit type use the mapped code. |
| v_offering_benefit_plan_active (view) | Plans where setup_request_id IS NULL or the setup request’s activated_at IS NOT NULL. The only plan source for downstream services. |

## 7.3 Enumerations

| Enumeration | Values |
|---|---|
| Request status | PENDING, IN_PROGRESS, MAPPING, CONFIGURING, AWAITING_APPROVAL, ACTIVATING, COMPLETED, RETURNED, FAILED, CANCELLED |
| Phase | P01 Pull & load, P02 Foundation setup, P03 Plan mapping, P04 Plan-year setup, P05 Review & approve, P06 Activate & reconcile |
| Plan classification | NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY |
| Going-away source / decision | Source: MISSING_FROM_BPL, MANUAL. Decision: PENDING, CONFIRMED, KEPT |
| Carrier suggestion source | OTHER_QUARTER, SINGLE_MAPPING, AVAILABILITY_STATE, UNRESOLVED |
| Check severity / result | Severity: BLOCKING, WARNING. Result: PASS, FAIL, WARN, NOT_RUN |

## 7.4 BPL data contract (to confirm with the BPL team, OI-26)

| BPL field | Required | BSS target |
|---|---|---|
| plan_id (legacy plan ID) | Yes | offering_benefit_plan.offering_benefit_plan_code |
| plan_name | Yes | offering_benefit_plan.name and offering_benefit_plan_name.name |
| benefit_type_code, benefit_type_name | Yes | benefit_type (copied if new); plan benefit_type_code (after mapping) |
| carrier_name (company level) | Yes | offering_carrier.bpl_carrier match; drives the carrier suggestion |
| situs / state | Yes | offering_benefit_plan.situs; AVAILABILITY_STATE suggestion |
| plan_category_code, is_widely_available, is_bundle_exclusive | No | Same-named plan columns |
| associated_plan_id (dependent / HSA) | No | associated_offering_benefit_plan_code |
| regions [region, sub_region, is_mandatory] | No | offering_benefit_plan_regions |
| base_plan_code, base_plan_description | Yes | offering_base_benefit_plan_mapping |

# 8. Setup request lifecycle

Only the transitions below are allowed. Any other transition is rejected with HTTP 409 and the current status.

| From | Event | To | Actor | Guard / effect |
|---|---|---|---|---|
| — | Create request | PENDING | Admin, CDM | Window open; no non-cancelled request for the scope. current_phase = P01. |
| PENDING | Scheduler pick-up | IN_PROGRESS | Scheduler | Run lock acquired. Oldest PENDING first. |
| IN_PROGRESS | Load succeeded | MAPPING | Scheduler | Lock released. current_phase = P02. |
| IN_PROGRESS | BPL call, validation or load failed (E1) | FAILED | Scheduler | Load rolled back. failure_cause set. Lock released. |
| MAPPING | Complete P02 | MAPPING | CDM, Business | Exit checks P02 pass. current_phase = P03. |
| MAPPING | Complete P03 | CONFIGURING | CDM, Business | Exit checks P03 pass. current_phase = P04. |
| CONFIGURING | Complete P04 | AWAITING_APPROVAL | CDM, Business | Exit checks P04 and full validation pass (no BLOCKING failure). Preview and fingerprint stored. current_phase = P05. |
| AWAITING_APPROVAL | Approve | ACTIVATING | CDM, Business ≠ creator | BPL unchanged since snapshot. approved_by/at/fingerprint set. |
| AWAITING_APPROVAL | Return (E3) | RETURNED | CDM, Business | Reason and target phase (P02, P03, P04) required. |
| RETURNED | Complete target phase | MAPPING or CONFIGURING | CDM, Business | Continues from the target phase; later phases must be completed again. |
| ACTIVATING | Activation committed | ACTIVATING | Scheduler | activated_at set; event published; reconciliation starts. |
| ACTIVATING | Reconciliation stored | COMPLETED | Scheduler | completed_at set. |
| ACTIVATING | Activation failed (E4) | FAILED | Scheduler | Transaction rolled back; activated_at stays empty. |
| FAILED | Retry | PENDING or ACTIVATING | Admin | After E1 → PENDING (attempt_no + 1). After E4 → ACTIVATING. |
| Any except ACTIVATING, COMPLETED | Cancel | CANCELLED | Admin | Removes the setup’s plans (FR-EXC-04). Scope freed. |
| MAPPING, CONFIGURING, RETURNED, AWAITING_APPROVAL | Delta re-pull | MAPPING | Admin | FR-EXC-05. current_phase = P03. |

# 9. Functional requirements

“Next plan-year start” is setup_request.plan_year_start_date (S). “Day before” is S − 1 day. “Quarter” is the request’s OE quarter (Q).

## 9.1 Renewal windows (FR-RW)

| ID | Requirement |
|---|---|
| FR-RW-01 | An Admin can create a renewal window with exchange, OE quarter, plan year, open date and close date. Dates are inclusive and evaluated in the business timezone (configurable; OI-27). |
| FR-RW-02 | Validation (UI and API): open date required (“Open date is required”), close date required (“Close date is required”), valid dates (“Enter a valid date”), close ≥ open (“Close date must be on or after the open date”), OE quarter valid for the exchange (Appendix A). API errors return HTTP 400 with field-level RFC 7807 details; nothing is stored. |
| FR-RW-03 | One window per exchange, OE quarter and plan year; a duplicate returns HTTP 409. |
| FR-RW-04 | An Admin can edit the dates. The change is audited with old and new values and does not affect requests already created. |
| FR-RW-05 | Window state is derived: Opens later (today < open), Open (open ≤ today ≤ close), Closed (today > close). |
| FR-RW-06 | Non-admin users cannot see the window screen or call its write APIs (HTTP 403). |

## 9.2 Setup requests (FR-SR)

| ID | Requirement |
|---|---|
| FR-SR-01 | Admin or CDM users create a request by choosing exchange, OE quarter and plan year and entering the effective date (= new plan-year start S). The system sets plan_year_end_date = S + 1 year − 1 day unless a cohort plan year for the quarter already defines it. |
| FR-SR-02 | Submit is enabled only while the window is Open; the screen explains why it is disabled (no window, opens later, closed). The server re-checks the window on submit. |
| FR-SR-03 | Only one non-cancelled request per exchange, OE quarter and plan year (database open_key). Double clicks and concurrent submits create exactly one PENDING request; the others get HTTP 409. |
| FR-SR-04 | The request list shows exchange, quarter, plan year, status, current phase, created by/at, approved by/at, activated at, completed at, attempt number. Filters: exchange, quarter, plan year, status. |
| FR-SR-05 | The request detail shows a phase stepper (P01–P06) with the state, completed by and completed at of each phase, the open issues of the current phase, and links to each phase screen. |

## 9.3 Scheduler and BPL intake (FR-SCH)

| ID | Requirement |
|---|---|
| FR-SCH-01 | The scheduler polls for PENDING requests (default every 5 minutes, OI-8), takes the DCP run lock, and processes the oldest one. It sets IN_PROGRESS before calling BPL. |
| FR-SCH-02 | BPL is called in read-only mode for the request’s exchange and quarter. Setup never writes to BPL. |
| FR-SCH-03 | The whole response is validated before anything is written: HTTP status, structure, required fields (section 7.4), value types, allowed values, duplicate plan IDs. Any failure, timeout, connection error or BPL error is E1. |
| FR-SCH-04 | The raw payload is stored in object storage; its SHA-256, location and pull time are stored on the request. |
| FR-SCH-05 | If a request stays IN_PROGRESS or ACTIVATING longer than the stale threshold (default 24 hours), it is set to FAILED with cause “Timed out”; retry becomes available only after the threshold. |
| FR-SCH-06 | The lock is released when the load or activation finishes or fails. While a request is in MAPPING, CONFIGURING, RETURNED or AWAITING_APPROVAL the lock is free. |

## 9.4 Load and categorise (FR-LOAD)

The load runs in one database transaction. If any step fails, everything rolls back and the request becomes FAILED (E1).

| ID | Requirement |
|---|---|
| FR-LOAD-01 | Benefit types. For each BPL benefit type code not in benefit_type, insert it with the BPL name. Plans use COALESCE(mapped_benefit_type_code, code). |
| FR-LOAD-02 | Classification. Let A = plans in Q with end_date 9999-12-31 (active per the view). For each BPL plan b: if (b.plan_id, Q) does not exist → NEW; if it exists in A with the same name → CONTINUING; if it exists in A with a different name → CONTINUING_RENAMED; if it exists but is already end-dated → blocking issue “Plan returns after going away” (OI-25). Each plan in A that is not in BPL → GOING_AWAY with source MISSING_FROM_BPL and decision PENDING. |
| FR-LOAD-03 | NEW plans are inserted into offering_benefit_plan with effective_date S, end_date 9999-12-31, setup_request_id = request, name and attributes from BPL, offering_carrier_id from FR-LOAD-06. Child rows are inserted effective S: one offering_benefit_plan_name row, offering_benefit_plan_regions rows, and one offering_base_benefit_plan_mapping row (base code and descriptions from BPL). |
| FR-LOAD-04 | CONTINUING_RENAMED plans get one offering_benefit_plan_name row effective S with the BPL name. The plan row is not changed until activation (FR-ACT-03). |
| FR-LOAD-05 | CONTINUING plans get no writes. GOING_AWAY proposals are written to setup_request.going_away_plans; no plan row changes. |
| FR-LOAD-06 | Carrier suggestion for each NEW plan, in order: OTHER_QUARTER (same plan code exists in another quarter → its carrier); SINGLE_MAPPING (exactly one offering carrier has bpl_carrier = BPL carrier); AVAILABILITY_STATE (exactly one of those carriers has availability in the plan’s situs state); otherwise UNRESOLVED (carrier empty). The source is written to the audit entry of the plan. |
| FR-LOAD-07 | A plan whose dependent/HSA associated plan is not in BPL or BSS for Q is loaded with the association empty and raised as a blocking issue in Phase 03. |
| FR-LOAD-08 | On success the request becomes MAPPING with current_phase P02, and the load summary (counts per class, new benefit types, unmapped BPL carriers, unresolved plans) is shown on the request. |

## 9.5 Phase 02 — Foundation setup (FR-FND)

| ID | Requirement |
|---|---|
| FR-FND-01 | Benefit types screen lists every benefit type in the BPL snapshot, marked “In BSS” or “New from BPL”. Users can set or clear mapped_benefit_type_code (must exist and must not itself be mapped). When changed, the benefit_type_code of this setup’s NEW plans is updated in the same transaction. |
| FR-FND-02 | Carrier mapping screen lists each BPL carrier in the snapshot with its offering carriers (offering_carrier.bpl_carrier). A BPL carrier with no offering carrier is flagged “Unmapped”. |
| FR-FND-03 | Users can create an offering carrier (name unique, BPL carrier chosen from the snapshot list, optional excl_med_plan). An offering_carrier_name row is created effective S. Renaming a carrier ends the current name row on S − 1 and inserts a new one effective S. |
| FR-FND-04 | ZIP availability is optional on the carrier screen: add or delete one row (postal code, county, state, effective S), or upload a CSV (FR-UPL-01). |
| FR-FND-05 | After a carrier mapping changes, FR-LOAD-06 is re-run for this setup’s NEW plans that are still UNRESOLVED. |
| FR-FND-06 | Exit “Foundation ready”: checks V-01 and V-02 pass. |

## 9.6 Phase 03 — Plan mapping (FR-MAP)

| ID | Requirement |
|---|---|
| FR-MAP-01 | Plans screen lists this setup’s plans by classification with plan code, name, benefit type, BPL carrier, offering carrier, suggestion source, situs and regions. Filters: classification, unresolved only, BPL carrier, benefit type. Paged. |
| FR-MAP-02 | Users can set or change the offering carrier of a NEW plan (only offering carriers mapped to the plan’s BPL carrier). The base-mapping row’s carrier is updated with it. Bulk assign is allowed for a filtered selection. |
| FR-MAP-03 | Users can edit a NEW plan’s non-key attributes (name, plan category, widely available, bundle exclusive, associated plan, regions). Plan code, quarter and dates are read-only. |
| FR-MAP-04 | Going-away list shows MISSING_FROM_BPL proposals. For each, a user chooses CONFIRMED or KEPT (KEPT needs a reason). Users can add a MANUAL entry for any active plan in Q (reason required); it is CONFIRMED. |
| FR-MAP-05 | Renamed list shows old and new names. Users can override the new name; the name row effective S is updated. |
| FR-MAP-06 | Regional mapping screen lists each NEW plan’s base plan code, base description and regional description; all editable. |
| FR-MAP-07 | Exit “All plans mapped”: checks V-03 to V-07 pass. |

## 9.7 Phase 04 — Plan-year setup (FR-PY)

| ID | Requirement |
|---|---|
| FR-PY-01 | Every configuration screen shows rows effective on S by default (the new plan year), with a toggle for the current plan year. Rows that continue from the prior year are marked “Continues”. |
| FR-PY-02 | Change rule (all effective-dated configuration tables): add → insert effective S, end 9999-12-31; end → set end_date S − 1; change a row already effective before S → end it on S − 1 and insert the changed row effective S; change or delete a row effective S → in place. Rows effective before S are never deleted. |
| FR-PY-03 | 5 Cohort plan year: the cohort for Q is reused (created if missing). A cohort_plan_year row (S to plan_year_end_date) is required; it can be created from this screen. |
| FR-PY-04 | 6 Offering rules: screens for rule sets (per cohort), rule flags and configs (per rule set), carrier rules and primary carrier links. A restriction is at most 16 characters; a primary link joins two carrier rules of the same rule set. |
| FR-PY-05 | 7 Bundles: screens for bundles (name unique per exchange, quarter and plan year), cohort bundles (rule set must belong to the cohort), bundle plans (base plan code must exist in the base mapping; search, filters, paging, CSV per FR-UPL-02) and NAICS default bundles. |
| FR-PY-06 | 8 Life and disability: screens for disability options, option plans, bundle disability options and default plans per bundle and benefit type. Referenced plans must exist in Q. |
| FR-PY-07 | 9 Excess and voluntary: screens for excess options and voluntary plan types (with display order) per rule set. |
| FR-PY-08 | Every save validates foreign keys and the rules above and returns field-level errors; concurrent edits use optimistic locking on updated_at (HTTP 409 on conflict). |
| FR-PY-09 | Exit “Setup complete”: checks V-08 to V-13 pass; completing P04 then runs full validation (FR-REV-01). |

## 9.8 Phase control (FR-PH)

| ID | Requirement |
|---|---|
| FR-PH-01 | A user completes a phase with “Mark phase complete”. The system runs that phase’s exit checks; if any BLOCKING check fails, the phase stays open and the failures are listed with links to the rows (E2). |
| FR-PH-02 | Phases are completed in order. Data of earlier phases stays editable until the request is AWAITING_APPROVAL; completing P04 re-runs the exit checks of P02 and P03. |
| FR-PH-03 | While a request is AWAITING_APPROVAL or ACTIVATING, all writes to its plans, its going-away list and the configuration of its cohort are rejected (HTTP 423) until it is returned or completed. |

## 9.9 Phase 05 — Review and approve (FR-REV)

| ID | Requirement |
|---|---|
| FR-REV-01 | Full validation runs every check in section 10 with phase P04 or P05, stores the result in validation_report, and moves the request to AWAITING_APPROVAL only if no BLOCKING check fails. |
| FR-REV-02 | Preview shows: counts per class (NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY by source and decision); line items with plan code, name, benefit type, offering carrier, effective and end dates, classification, base mapping; configuration changes effective S (added, ended, changed rows per table); comparison results (checks C-*); warnings, with the going-away threshold warning shown prominently. |
| FR-REV-03 | The system computes approved_fingerprint candidates as SHA-256 over the sorted preview line items, going-away list and configuration changes. |
| FR-REV-04 | Approve is available to CDM and Business users who did not create the request. Before approving, the system re-reads the BPL fingerprint; if it differs from the snapshot, approval is blocked with “BPL data changed since the pull. Run a delta re-pull.” On approval it stores approved_by, approved_at and approved_fingerprint and moves to ACTIVATING. |
| FR-REV-05 | Return requires a reason (1–1000 characters) and a target phase (P02, P03, P04). The request becomes RETURNED with current_phase = target; data and completed phases before the target are kept. |
| FR-REV-06 | A preview does not expire. |

## 9.10 Phase 06 — Activate and reconcile (FR-ACT)

| ID | Requirement |
|---|---|
| FR-ACT-01 | After approval, the scheduler takes the run lock and recomputes the fingerprint; if it differs from approved_fingerprint, activation stops (E4, cause “Setup changed after approval”). |
| FR-ACT-02 | In one transaction: end-date every CONFIRMED going-away plan to S − 1; for every CONTINUING_RENAMED plan set offering_benefit_plan.name to its name effective S; set activated_at = now. From that moment every plan of the setup is active through the view. |
| FR-ACT-03 | If the transaction fails, it rolls back completely, activated_at stays empty, and the request becomes FAILED (E4). |
| FR-ACT-04 | After commit, the event bss.setup.activated is published (section 12) with retry until acknowledged; failures to publish are logged and retried, never roll back activation. |
| FR-ACT-05 | Downstream services read plans only through v_offering_benefit_plan_active; child rows are joined through the plan. |
| FR-ACT-06 | Reconciliation runs the checks with phase P06 in section 10, stores reconciliation_report, sets completed_at and moves the request to COMPLETED. Failed reconciliation checks are reported; they do not undo the activation (OI-9). |

## 9.11 Exceptions, retry, cancel and delta re-pull (FR-EXC)

| ID | Requirement |
|---|---|
| FR-EXC-01 | E1 Intake failure: request FAILED with cause; no plan data remains. Admin retry removes any plans tagged with the request, increments attempt_no and sets PENDING. |
| FR-EXC-02 | E2 Validation failure: status unchanged; failures listed with the row and the fix needed; checks re-run on demand or on “Mark phase complete”. |
| FR-EXC-03 | E3 Approval returned: see FR-REV-05. E4 Activation failure: see FR-ACT-03; Admin retry re-runs activation only. |
| FR-EXC-04 | Cancel (Admin, any status before ACTIVATING): delete this setup’s plans and their name, region and base-mapping rows effective S; delete name rows effective S added for renamed plans; set CANCELLED. Configuration rows changed during the setup are not reverted automatically; they are listed in a cancel report from the audit log for manual review. |
| FR-EXC-05 | Delta re-pull (Admin, in MAPPING, CONFIGURING, RETURNED or AWAITING_APPROVAL): read BPL again and compare with the stored snapshot. New BPL plans → loaded as NEW; NEW plans no longer in BPL → deleted; CONTINUING plans no longer in BPL → MISSING_FROM_BPL proposals; name changes → renamed handling; other attribute changes → warnings. Mappings and configuration of unchanged plans are kept. The snapshot is replaced; status MAPPING, current_phase P03. |

## 9.12 Uploads (FR-UPL)

| ID | Requirement |
|---|---|
| FR-UPL-01 | Carrier ZIP CSV: columns offering_carrier_name, postal_code, county, state_code. Add-only; existing rows skipped (OI-6 defaults). ZIP format 5 digits or ZIP+4. Unknown carrier or bad ZIP → row rejected. |
| FR-UPL-02 | Bundle plan CSV: columns bundle_name, offering_carrier_name, base_benefit_plan_code, benefit_type_code. Rows are added effective S. Rejected if the bundle, carrier, base plan or benefit type does not exist. |
| FR-UPL-03 | Both uploads: non-CSV files and files missing required columns are rejected before row processing; max 10 MB; every row gets a result (accepted, skipped, rejected with reason); the result file can be downloaded; the upload is audited. Uploads are blocked while the run lock is held or the request is AWAITING_APPROVAL. |

## 9.13 Audit (FR-AUD)

| ID | Requirement |
|---|---|
| FR-AUD-01 | Every create, update and delete on the tables in section 7, every status change, phase completion, approval, return, retry, cancel, upload and activation writes one audit_log row with actor, role, time, setup_request_id (when inside a setup) and old/new values. |
| FR-AUD-02 | audit_log is insert-only: the application has no UPDATE or DELETE permission on it. |
| FR-AUD-03 | The audit screen filters by setup request, table, actor and date range, and shows old and new values side by side. |

## 9.14 DCP APIs and PeopleSoft exit (FR-API)

| ID | Requirement |
|---|---|
| FR-API-01 | All operations in section 11 are DCP REST services with OpenAPI 3.0 specifications, standard HTTP status codes, consistent JSON, pagination (page, size) and filtering on list endpoints, RFC 7807 error payloads, and no state changes behind GET. |
| FR-API-02 | All legacy Setup APIs are migrated to DCP. Each has one accountable owner, unused repeated fields and placeholders are removed, and response size and time stay within agreed limits. |
| FR-API-03 | A migrated API runs side by side with the legacy one until a comparison of responses for the same inputs shows no unexplained differences; callers then move, and the legacy API is retired. Any legacy read that changed data becomes an explicit write or scheduled job. |
| FR-API-04 | No Setup code reads PeopleSoft tables directly. Remaining reads use the owning platform API or a temporary read-only facade with named owner and retirement condition. PeopleSoft writes owned by Admin or Transactional flows are unchanged. |

## 9.15 Historical data migration (FR-MIG)

| ID | Requirement |
|---|---|
| FR-MIG-01 | Before go-live, historical plan-year setup records, bundle definitions, carrier ZIP availability, base-to-regional mappings and realm configuration are extracted from legacy sources, transformed to the target model and loaded into MySQL through Liquibase-managed jobs. |
| FR-MIG-02 | Migrated plans have setup_request_id empty (active). Open end dates are stored as 9999-12-31 (OI-21). |
| FR-MIG-03 | Reconciliation proves 100% of required records loaded: row counts, primary-key sets, referential integrity, sampled checksums on critical attributes; a migration report is stored and signed off (OI-16). |

# 10. Validation and reconciliation checks

Phase = where the check runs (P02, P03, P04 as exit checks; P05 full validation; P06 reconciliation). BLOCKING failures stop the phase or approval; WARNING results are shown in the preview.

| ID | Check | Phase | Severity |
|---|---|---|---|
| V-01 | Every BPL benefit type used by a NEW plan resolves to a BSS benefit type. | P02, P05 | BLOCKING |
| V-02 | Every BPL carrier used by a NEW plan has at least one offering carrier. | P02, P05 | BLOCKING |
| V-03 | Every NEW plan has an offering carrier. | P03, P05 | BLOCKING |
| V-04 | Every NEW plan has a base mapping effective S with a carrier. | P03, P05 | BLOCKING |
| V-05 | Every associated (dependent / HSA) plan exists in Q. | P03, P05 | BLOCKING |
| V-06 | No going-away entry is PENDING; KEPT entries have a reason. | P03, P05 | BLOCKING |
| V-07 | No “plan returns after going away” issue is open. | P03, P05 | BLOCKING |
| V-08 | A cohort plan year exists for the cohort of Q covering S to plan_year_end_date. | P04, P05 | BLOCKING |
| V-09 | Every bundle plan effective S references a base plan in the base mapping and a carrier and benefit type that exist. | P04, P05 | BLOCKING |
| V-10 | No bundle plan effective S points only to plans that are CONFIRMED going away. | P04, P05 | BLOCKING |
| V-11 | Every life and disability default plan and disability option plan exists in Q and is not going away. | P04, P05 | BLOCKING |
| V-12 | Every carrier rule primary link joins two carrier rules of the same rule set. | P04, P05 | BLOCKING |
| V-13 | Every NAICS default bundle references a cohort bundle effective S. | P04, P05 | BLOCKING |
| V-14 | Every NEW plan’s base plan is in at least one bundle effective S. | P05 | WARNING |
| V-15 | GOING_AWAY count ÷ active plans in Q above the threshold (default 10%). | P05 | WARNING (prominent) |
| V-16 | CONTINUING plans with BPL attribute changes other than the name (OI-19). | P05 | WARNING |
| C-01 | Plans added, removed, renamed vs the same quarter of the prior plan year. | P05, P06 | WARNING |
| C-02 | Plans added, removed, renamed vs the previous quarter of the same plan year (where the exchange has one). | P05, P06 | WARNING |
| C-03 | Rule flag and config value changes, excluding the ACA FPL amount. | P05, P06 | WARNING |
| C-04 | Vendor plan mapping rows added, removed or changed. | P05, P06 | WARNING |
| C-05 | Plan-to-employee mapping changes (PeopleSoft read API). | P06 | WARNING |
| C-06 | Differences from the DRT workbook (NOT_RUN until OI-10 is answered). | P06 | WARNING |
| R-01 | Every NEW plan of the setup is returned by the active-plan view. | P06 | BLOCKING (reported) |
| R-02 | Every CONFIRMED going-away plan has end_date S − 1. | P06 | BLOCKING (reported) |
| R-03 | Every renamed plan’s name equals its name row effective S. | P06 | BLOCKING (reported) |
| R-04 | Counts per class equal the approved preview. | P06 | BLOCKING (reported) |
| R-05 | No name, region or base-mapping row without its plan. | P06 | BLOCKING (reported) |

Each result is stored as {check_id, severity, result, expected, actual, rows (up to 500, with a count), run_at}. The same checks run for every exchange, quarter and plan year; only the request parameters change.

# 11. API catalogue

Base path /api/v1/bss-setup. All list endpoints support page, size, sort and the filters named. Configuration endpoints follow one pattern: GET list (filter asOf, defaults to S of the open request), POST add, PATCH /{id} change (applies FR-PY-02), POST /{id}/end end-date, DELETE /{id} only for rows effective S.

| Method and path | Purpose | Roles |
|---|---|---|
| GET, POST /renewal-windows; PATCH /renewal-windows/{id} | Windows (FR-RW) | GET all; write Admin |
| GET, POST /setup-requests; GET /setup-requests/{id} | Requests (FR-SR) | POST Admin, CDM |
| POST /setup-requests/{id}/phases/{phase}/complete | Mark phase complete (FR-PH-01) | Admin, CDM, Business |
| GET /setup-requests/{id}/checks?phase= | Run or read checks | All |
| GET /setup-requests/{id}/plans?classification=&unresolved= | Plans of the setup (FR-MAP-01) | All |
| PATCH /setup-requests/{id}/plans/{planCode} | Carrier and attributes of a NEW plan | Admin, CDM, Business |
| POST /setup-requests/{id}/plans/assign-carrier | Bulk carrier assignment | Admin, CDM, Business |
| GET, POST /setup-requests/{id}/going-away; PATCH …/{planCode} | Going-away list and decisions (FR-MAP-04) | Admin, CDM, Business |
| GET /setup-requests/{id}/preview | Preview (FR-REV-02) | All |
| POST /setup-requests/{id}/approve \| /return | Approve, return (FR-REV-04/05) | CDM, Business ≠ creator |
| POST /setup-requests/{id}/retry \| /cancel \| /re-pull | Exceptions (FR-EXC) | Admin |
| GET /setup-requests/{id}/validation-report \| /reconciliation-report | Reports | All |
| GET, POST, PATCH /benefit-types | Benefit types and mapping (FR-FND-01) | write Admin, CDM, Business |
| GET, POST, PATCH /offering-carriers; …/{id}/availability (GET, POST, DELETE, POST upload) | Carriers and ZIPs (FR-FND-02..04) | write Admin, CDM, Business |
| GET /bpl-carriers?setupRequestId= | BPL carriers in the snapshot with mappings | All |
| GET, PATCH /base-plan-mappings | Regional mapping (FR-MAP-06) | write Admin, CDM, Business |
| /cohorts, /cohort-plan-years, /rule-sets, /rule-flags, /rule-configs, /carrier-rules, /carrier-rule-primaries, /bundles, /cohort-bundles, /bundle-plans (+ POST /bundle-plans/upload), /naics-default-bundles, /disability-options, /disability-option-plans, /bundle-disability-options, /life-disability-default-plans, /excess-options, /voluntary-plan-types | Configuration (FR-PY), common pattern above | write Admin, CDM, Business |
| GET /audit-log | Audit (FR-AUD-03) | All |
| GET /active-plans?quarter=&asOf= | Active plans for downstream (FR-ACT-05) | Service accounts |

# 12. Events and notifications

| Event | When | Payload |
|---|---|---|
| bss.setup.activated | After activation commits (FR-ACT-04) | setupRequestId, exchange, quarter, planYear, planYearStart, activatedAt, counts {new, continuing, renamed, goingAway} |
| bss.setup.completed | After reconciliation is stored | setupRequestId, completedAt, reconciliation summary {pass, fail, warn} |
| bss.setup.failed | On E1 or E4 | setupRequestId, exception (E1/E4), cause, failedAt |

UI notifications: the request creator and users who completed a phase are notified on Awaiting approval, Returned, Failed and Completed (in-app; email optional).

# 13. Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-01 | Load of about 3,000 plans completes within 30 minutes; activation within 5 minutes (defaults, OI-8). |
| NFR-02 | List APIs respond within 500 ms at the 95th percentile for a page of 100 rows; the preview of 3,000 plans is paged. |
| NFR-03 | DCP authentication and RBAC on every API, scheduler job, migration tool and report. |
| NFR-04 | All schema changes are Liquibase changelogs; no manual production SQL except approved emergency change. |
| NFR-05 | Load and activation are single transactions; no partial state after any failure or restart. |
| NFR-06 | Concurrent edits use optimistic locking; conflicting saves return HTTP 409 with the current row. |
| NFR-07 | Logs, metrics and traces for scheduler runs (duration per phase, failures by cause), uploads, validation, activation and migration. |
| NFR-08 | Requests, previews, uploads, reports and audit are retained for the agreed period (OI-7; default: no purge). |
| NFR-09 | The UI meets WCAG 2.1 AA for keyboard use, labels and contrast. |

# 14. Acceptance criteria

Each criterion is testable on its own. “Covers” lists the requirements it proves. Together the criteria cover every FR in section 9.

## 14.1 Renewal windows

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-RW-01 | Given an Admin and an exchange, quarter and plan year with no window.<br>When the Admin saves open and close dates.<br>Then a window is created, earlier plan-year windows are unchanged, and a second window for the same scope is rejected with HTTP 409. | FR-RW-01, 03 |
| AC-RW-02 | Given a missing open date, missing close date, invalid date or close before open.<br>When the form is saved in the UI or the API is called directly.<br>Then the UI blocks the save with the field messages in FR-RW-02, the API returns HTTP 400 with field-level errors, and nothing is stored. | FR-RW-02 |
| AC-RW-03 | Given an existing window and a request already created in it.<br>When the Admin changes the dates.<br>Then the change is audited with old and new values and the request is unaffected. | FR-RW-04, FR-AUD-01 |
| AC-RW-04 | Given a window with open 1 Mar and close 31 Mar.<br>When today is 28 Feb, 1 Mar, 31 Mar and 1 Apr.<br>Then the state is Opens later, Open, Open and Closed. | FR-RW-05 |

## 14.2 Setup requests

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-SR-01 | Given an Open window and a CDM user.<br>When the user submits exchange, quarter, plan year and effective date.<br>Then one PENDING request is created with current_phase P01, plan_year_start_date = effective date and plan_year_end_date = effective date + 1 year − 1 day. | FR-SR-01 |
| AC-SR-02 | Given a window that is Closed, Opens later, or missing.<br>When the user opens Create Setup.<br>Then Submit is disabled with the reason shown, and a direct API call returns HTTP 409. | FR-SR-02 |
| AC-SR-03 | Given an Open window.<br>When two users submit the same scope at the same time, or one user double-clicks.<br>Then exactly one PENDING request exists and the other call returns HTTP 409. | FR-SR-03 |
| AC-SR-04 | Given a request in any status except CANCELLED for a scope.<br>When a new request for the same scope is submitted.<br>Then it is rejected; after the request is cancelled a new one can be created. | FR-SR-03, FR-EXC-04 |
| AC-SR-05 | Given requests in several statuses.<br>When a user opens the list and a request detail.<br>Then the list shows the columns and filters in FR-SR-04, and the detail shows the phase stepper with who completed each phase and when. | FR-SR-04, 05 |

## 14.3 Scheduler and BPL intake

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-SCH-01 | Given three PENDING requests.<br>When the scheduler runs.<br>Then it processes the oldest first, one at a time, and sets IN_PROGRESS before calling BPL. | FR-SCH-01 |
| AC-SCH-02 | Given a BPL response with a duplicate plan ID, a missing required field, a wrong type, or an HTTP 503 or timeout.<br>When the scheduler validates it.<br>Then the request is FAILED with the cause, no row is written to any BSS table, and the lock is released. | FR-SCH-03, FR-EXC-01 |
| AC-SCH-03 | Given a successful BPL call.<br>When the load finishes.<br>Then the payload is in object storage and its SHA-256, location and pull time are on the request; Setup made no write call to BPL. | FR-SCH-02, 04 |
| AC-SCH-04 | Given a request IN_PROGRESS for more than 24 hours.<br>When the stale check runs.<br>Then the request is FAILED with cause “Timed out” and retry is offered; retry is not offered before the threshold. | FR-SCH-05 |
| AC-SCH-05 | Given one request in MAPPING and another PENDING.<br>When the scheduler runs.<br>Then the PENDING request is processed because the lock is free. | FR-SCH-06 |

## 14.4 Load and categorise

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-LOAD-01 | Given BPL sends benefit type VIS2 that BSS does not have.<br>When the load runs.<br>Then VIS2 is inserted into benefit_type with the BPL name. | FR-LOAD-01 |
| AC-LOAD-02 | Given BPL plan P1 not in BSS for Q.<br>When the load runs.<br>Then P1 is inserted with effective S, end 9999-12-31, setup_request_id set, one name row, its regions and one base mapping, all effective S, and P1 is not returned by the active-plan view. | FR-LOAD-02, 03, FR-ACT-05 |
| AC-LOAD-03 | Given active plan P2 in Q with the same name in BPL.<br>When the load runs.<br>Then P2 is CONTINUING and no row is written for it. | FR-LOAD-02, 05 |
| AC-LOAD-04 | Given active plan KP-1001 “Kaiser HMO Gold”, and BPL sends “Kaiser Gold HMO 2027”.<br>When the load runs.<br>Then it is CONTINUING_RENAMED, one name row effective S is inserted, the plan’s end date and name are unchanged. | FR-LOAD-04 |
| AC-LOAD-05 | Given active plan P3 in Q not in BPL.<br>When the load runs.<br>Then P3 appears in going_away_plans as MISSING_FROM_BPL, PENDING, and its end date is unchanged. | FR-LOAD-02, 05 |
| AC-LOAD-06 | Given BPL plan P4 that exists in Q but is already end-dated.<br>When the load runs.<br>Then a blocking issue “Plan returns after going away” is raised for P4 and the load still completes. | FR-LOAD-02 |
| AC-LOAD-07 | Given NEW plans whose BPL carrier maps to one, two (one with availability in the plan’s state) and three (none matching) offering carriers, and one NEW plan whose code exists in another quarter.<br>When the load runs.<br>Then the suggestions are SINGLE_MAPPING, AVAILABILITY_STATE, UNRESOLVED (carrier empty) and OTHER_QUARTER, and each source is in the audit entry. | FR-LOAD-06 |
| AC-LOAD-08 | Given a failure while inserting plan rows.<br>When the load runs.<br>Then the whole load rolls back, no new benefit type or plan remains, and the request is FAILED (E1). | FR-LOAD (intro), NFR-05 |
| AC-LOAD-09 | Given a NEW dependent plan whose associated plan is neither in BPL nor in BSS for Q.<br>When the load runs.<br>Then the plan is loaded with the association empty and check V-05 is listed as a blocking issue in Phase 03. | FR-LOAD-07 |
| AC-LOAD-10 | Given a successful load.<br>When it finishes.<br>Then the request is MAPPING with current_phase P02 and the load summary shows counts per class, new benefit types, unmapped carriers and unresolved plans. | FR-LOAD-08 |

## 14.5 Foundation setup

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-FND-01 | Given new benefit type VIS2 used by NEW plans.<br>When a user maps VIS2 to VIS.<br>Then the mapping is saved and the benefit type of this setup’s NEW VIS2 plans becomes VIS in the same transaction; a target that is itself mapped or does not exist is rejected. | FR-FND-01 |
| AC-FND-02 | Given BPL carrier “HighMark” with no offering carrier.<br>When a user creates offering carrier “HighMark PA” linked to it.<br>Then the carrier and its name row effective S are created, “HighMark” is no longer Unmapped, and UNRESOLVED NEW plans of HighMark get a new suggestion; a duplicate carrier name is rejected. | FR-FND-02, 03, 05 |
| AC-FND-03 | Given an offering carrier.<br>When a user renames it.<br>Then the current name row ends on S − 1 and a new row starts on S. | FR-FND-03, FR-PY-02 |
| AC-FND-04 | Given an offering carrier.<br>When a user adds one ZIP row and deletes another on the carrier screen.<br>Then the added row is effective S, the deleted row is removed (or ended on S − 1 if already effective), and both changes are audited. | FR-FND-04, FR-PY-02 |
| AC-FND-05 | Given a BPL carrier used by a NEW plan without any offering carrier.<br>When the user marks Phase 02 complete.<br>Then the phase stays open and V-02 is listed; after mapping the carrier the phase completes and current_phase becomes P03. | FR-FND-06, FR-PH-01 |

## 14.6 Plan mapping

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-MAP-01 | Given a NEW plan with BPL carrier Kaiser Permanente.<br>When a user opens the carrier picker.<br>Then only offering carriers mapped to Kaiser Permanente are offered; after saving, the base mapping row has the same carrier; plan code, quarter and dates cannot be changed. | FR-MAP-01, 02, 03 |
| AC-MAP-02 | Given twenty UNRESOLVED NEW plans filtered by BPL carrier.<br>When a user bulk-assigns one offering carrier.<br>Then all twenty plans and their base mappings get that carrier, and twenty audit rows are written. | FR-MAP-02, FR-AUD-01 |
| AC-MAP-03 | Given a MISSING_FROM_BPL proposal and an active plan still in BPL.<br>When a user marks the proposal KEPT without and then with a reason, and adds the other plan as MANUAL going away with a reason.<br>Then KEPT without a reason is rejected; KEPT with a reason is stored; the manual entry is CONFIRMED with source MANUAL; no end date changes until activation. | FR-MAP-04 |
| AC-MAP-04 | Given a renamed plan.<br>When a user overrides the new name.<br>Then the name row effective S holds the overridden name. | FR-MAP-05 |
| AC-MAP-05 | Given a NEW plan’s base mapping.<br>When a user edits the base plan code, base description and regional description.<br>Then the values are saved on the row effective S and audited. | FR-MAP-06 |
| AC-MAP-06 | Given a NEW plan without a carrier, or a PENDING going-away entry, or an open returns-after-going-away issue.<br>When the user marks Phase 03 complete.<br>Then the phase stays open and the failing checks (V-03 to V-07) are listed; when all pass the request becomes CONFIGURING with current_phase P04. | FR-MAP-07, FR-PH-01 |

## 14.7 Plan-year setup

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-PY-01 | Given a bundle effective 1 Jan 2025 with end 9999-12-31 and a setup with S = 1 Jan 2027.<br>When a user opens the bundles screen.<br>Then the bundle is shown for the new plan year marked “Continues”, and no row was copied. | FR-PY-01 |
| AC-PY-02 | Given a rule flag effective before S, a rule flag added in this setup, and a bundle that should stop.<br>When a user changes the first, changes or deletes the second, and ends the bundle.<br>Then the first ends on S − 1 and a new row starts on S; the second is changed or deleted in place; the bundle ends on S − 1 and no longer shows for the new plan year. | FR-PY-02 |
| AC-PY-03 | Given no cohort plan year for the cohort of Q covering S.<br>When a user marks Phase 04 complete.<br>Then V-08 fails; after creating the cohort plan year (S to plan_year_end_date) it passes. | FR-PY-03, FR-PY-09 |
| AC-PY-04 | Given a carrier rule restriction of 17 characters, a primary link between rule sets, a bundle plan whose base plan is not in the base mapping, or a disability plan not in Q.<br>When the user saves.<br>Then each save is rejected with a field error. | FR-PY-04, 05, 06, 08 |
| AC-PY-05 | Given a duplicate bundle name in the same exchange, quarter and plan year.<br>When the user saves.<br>Then the save is rejected; a unique name is created with zero plans. | FR-PY-05 |
| AC-PY-06 | Given two users editing the same row.<br>When both save.<br>Then the second save returns HTTP 409 with the current row. | FR-PY-08, NFR-06 |
| AC-PY-07 | Given excess options and voluntary plan types for a rule set.<br>When a user adds, ends and reorders them.<br>Then the changes follow FR-PY-02 and display order is saved. | FR-PY-07 |

## 14.8 Phase control

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-PH-01 | Given a request in CONFIGURING.<br>When a user edits a Phase 03 plan mapping and marks Phase 04 complete.<br>Then the edit is accepted, and P02 and P03 exit checks run again with P04. | FR-PH-02 |
| AC-PH-02 | Given a request AWAITING_APPROVAL.<br>When anyone edits its plans, going-away list or its cohort’s configuration.<br>Then the write is rejected with HTTP 423. | FR-PH-03 |
| AC-PH-03 | Given a request in MAPPING with current_phase P02.<br>When a user tries to complete Phase 04.<br>Then the call is rejected because phases are completed in order. | FR-PH-02 |

## 14.9 Review and approve

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-REV-01 | Given Phase 04 is complete and one BLOCKING check fails.<br>When full validation runs.<br>Then the request stays CONFIGURING, the failure is listed with its rows, and validation_report is stored. | FR-REV-01, FR-EXC-02 |
| AC-REV-02 | Given Phase 04 is complete and no BLOCKING check fails.<br>When full validation runs.<br>Then the request becomes AWAITING_APPROVAL and the preview shows all content in FR-REV-02, including warnings; it stays available until approved or returned (no expiry). | FR-REV-01, 02, 06 |
| AC-REV-03 | Given GOING_AWAY plans are 15% of active plans in Q (threshold 10%).<br>When the preview opens.<br>Then a prominent data-integrity warning is shown. | FR-REV-02, V-15 |
| AC-REV-04 | Given a request created by user U.<br>When U tries to approve it.<br>Then the action is not available and the API returns HTTP 403; another CDM or Business user can approve. | FR-REV-04 |
| AC-REV-05 | Given BPL data changed since the pull.<br>When a reviewer approves.<br>Then approval is blocked with “BPL data changed since the pull. Run a delta re-pull.” | FR-REV-04 |
| AC-REV-06 | Given BPL unchanged.<br>When a reviewer approves.<br>Then approved_by, approved_at and approved_fingerprint are stored and the request becomes ACTIVATING. | FR-REV-03, 04 |
| AC-REV-07 | Given a preview.<br>When a reviewer returns it without a reason, then with a reason and target P03.<br>Then the first call is rejected; the second sets RETURNED with current_phase P03, and Phase 02 data and completion are kept. | FR-REV-05 |

## 14.10 Activate and reconcile

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-ACT-01 | Given an approved setup with 40 NEW plans, 3 renamed and 5 CONFIRMED going-away plans.<br>When activation runs.<br>Then in one transaction the 5 plans get end_date S − 1, the 3 plans get their new names, activated_at is set, and from then the active-plan view returns all 40 NEW plans. | FR-ACT-02, 05 |
| AC-ACT-02 | Given a setup whose data changed after approval.<br>When activation runs.<br>Then activation stops, the request is FAILED (E4) with cause “Setup changed after approval”, and nothing changes. | FR-ACT-01 |
| AC-ACT-03 | Given a database error during activation.<br>When activation runs.<br>Then everything rolls back, activated_at is empty, no plan is active and no end date changed; the request is FAILED (E4); Admin retry re-runs activation only. | FR-ACT-03, FR-EXC-03 |
| AC-ACT-04 | Given a committed activation and the event bus unavailable.<br>When publishing fails.<br>Then activation stays committed and the event is retried until delivered. | FR-ACT-04 |
| AC-ACT-05 | Given a committed activation.<br>When reconciliation runs.<br>Then checks R-01 to R-05 and C-01 to C-06 run, reconciliation_report is stored, completed_at is set and the request is COMPLETED. | FR-ACT-06 |
| AC-ACT-06 | Given a setup that reaches COMPLETED, and another that fails with E1.<br>When the scheduler finishes each.<br>Then bss.setup.completed and bss.setup.failed are published with the payloads in section 12. | Section 12 |
| AC-ACT-07 | Given a downstream service.<br>When it requests active plans for Q.<br>Then it receives only plans with no setup request or an activated setup request. | FR-ACT-05 |

## 14.11 Exceptions, cancel and delta re-pull

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-EXC-01 | Given a FAILED request after E1.<br>When an Admin retries.<br>Then plans tagged with the request are removed, attempt_no increases, the request is PENDING and the next run reads BPL again without duplicating plans. | FR-EXC-01 |
| AC-EXC-02 | Given a request in CONFIGURING with 40 NEW plans, 3 renamed plans and edited configuration.<br>When an Admin cancels it.<br>Then the 40 plans and their child rows effective S and the 3 name rows effective S are deleted, the request is CANCELLED, and a cancel report lists the configuration rows changed during the setup. | FR-EXC-04 |
| AC-EXC-03 | Given a request ACTIVATING or COMPLETED.<br>When an Admin tries to cancel.<br>Then the call is rejected with HTTP 409. | FR-EXC-04 |
| AC-EXC-04 | Given a request in CONFIGURING whose BPL now has one new plan, drops one NEW plan, drops one continuing plan and renames one plan.<br>When an Admin runs a delta re-pull.<br>Then the new plan is loaded as NEW, the dropped NEW plan is deleted, the dropped continuing plan becomes a MISSING_FROM_BPL proposal, the rename is handled, other plans keep their mappings, and the request is MAPPING with current_phase P03. | FR-EXC-05 |

## 14.12 Uploads

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-UPL-01 | Given a ZIP CSV with a valid row, an existing row, an unknown carrier and a 4-digit ZIP.<br>When it is uploaded.<br>Then the results are accepted, skipped, rejected (unknown carrier) and rejected (invalid ZIP), and a result file can be downloaded. | FR-UPL-01, 03 |
| AC-UPL-02 | Given an .xlsx file, a CSV missing a required column, or any upload while the request is AWAITING_APPROVAL or the run lock is held.<br>When it is uploaded.<br>Then it is rejected before any row is processed. | FR-UPL-03 |
| AC-UPL-03 | Given a bundle plan CSV with a missing bundle in one row.<br>When it is uploaded while the request is CONFIGURING.<br>Then valid rows are added effective S and the bad row is rejected with its reason. | FR-UPL-02 |

## 14.13 Audit and access

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-AUD-01 | Given any setup action in this document.<br>When it succeeds.<br>Then one audit row records actor, role, time, setup request, table, key and old and new values. | FR-AUD-01 |
| AC-AUD-02 | Given the application database user.<br>When it tries to update or delete an audit row.<br>Then the database refuses. | FR-AUD-02 |
| AC-AUD-03 | Given audit rows for several setups.<br>When a user filters by setup request and table.<br>Then only matching rows are shown with old and new values side by side. | FR-AUD-03 |
| AC-AUD-04 | Given each role in section 5.<br>When they attempt every action in the permission matrix (including the window screen, create request, retry and cancel).<br>Then allowed actions succeed; all others are hidden in the UI, return HTTP 403 from the API and are audited. | Section 5, FR-RW-06 |

## 14.14 APIs, migration and non-functional

| ID | Given / When / Then | Covers |
|---|---|---|
| AC-API-01 | Given any endpoint in section 11.<br>When it is called with valid and invalid input.<br>Then it has an OpenAPI 3.0 definition, returns standard status codes, paginates lists, and returns RFC 7807 errors. | FR-API-01 |
| AC-API-02 | Given a migrated legacy operation running beside the legacy one.<br>When responses for the same inputs are compared.<br>Then there are no unexplained differences, sizes and times are within limits, and the legacy operation is retired only after callers move. | FR-API-02, 03 |
| AC-API-03 | Given the Setup code base.<br>When it is scanned.<br>Then there are no direct PeopleSoft table reads; remaining reads go through an owning API or a named read-only facade. | FR-API-04 |
| AC-MIG-01 | Given legacy setup data.<br>When migration runs.<br>Then 100% of required records load, migrated plans have no setup request ID, open end dates are 9999-12-31, and row counts, key sets, foreign keys and sampled checksums reconcile. | FR-MIG-01, 02, 03 |
| AC-NFR-01 | Given about 3,000 BPL plans.<br>When the load runs.<br>Then it completes within the agreed limit (default 30 minutes). | NFR-01 |
| AC-NFR-02 | Given a restart of the service during a load or activation.<br>When the service comes back.<br>Then no partial data remains and the request is FAILED with a retry path. | NFR-05, FR-SCH-05 |

# 15. Open items and build defaults

Build with the default until the item is answered. Changing a default must not need a schema change.

| ID | Question | Default to build | Affects |
|---|---|---|---|
| OI-5 | Rules for default and bundle-exclusive plans; editable base-plan fields. | Bundle-exclusive and default-plan flags editable with no extra rules; base-plan fields editable as FR-MAP-06. | FR-PY-05, FR-MAP-06 |
| OI-6 | ZIP CSV columns, size, format, duplicates, add or replace. | As FR-UPL-01 and FR-UPL-03 (add-only, skip duplicates, 10 MB). | FR-UPL-01 |
| OI-7 | Retention of requests, previews, uploads, audit. | No purge. | NFR-08 |
| OI-8 | Polling interval, retry limits, time limits. | Poll 5 min; stale 24 h; load 30 min; activation 5 min; unlimited admin retries. | FR-SCH, NFR-01 |
| OI-9 | Do failed reconciliation checks block Completed? | No: reported only; full-validation BLOCKING checks block approval. | FR-ACT-06 |
| OI-10 | Source and format of the DRT workbook. | C-06 reports NOT_RUN. | Section 10 |
| OI-11 | How prior-year and previous-quarter data are identified. | Prior year: same exchange and quarter, plan year − 1. Previous quarter: previous code in Appendix A for the exchange; none for single-quarter exchanges. | C-01, C-02 |
| OI-13 | How many historical plan years to migrate. | Current and prior plan year. | FR-MIG-01 |
| OI-14 | Handling of legacy data anomalies in migration. | Quarantine to an exception report and continue. | FR-MIG-01 |
| OI-15 | Delta sync during transition or one-way cutover. | One-way cutover through read facades. | FR-API-04 |
| OI-16 | Migration sign-off checks and approvers. | FR-MIG-03 checks plus business-owner sign-off. | FR-MIG-03 |
| OI-17 | Migration tooling. | Liquibase-managed jobs on the approved DCP pattern. | FR-MIG-01 |
| OI-18 | Dual-run period for legacy APIs. | One full setup cycle with clean comparisons. | FR-API-03 |
| OI-19 | Apply non-name attribute changes of continuing plans? | No; WARNING V-16 only. | FR-LOAD-02 |
| OI-21 | Convert legacy 31 Dec 2099 end dates to 9999-12-31? | Yes, during migration. | FR-MIG-02 |
| OI-22 | BPL removes or renames a mapped benefit type. | Keep the BSS type; show a WARNING in Phase 02. | FR-FND-01 |
| OI-24 | Which BPL changes the delta re-pull reviews. | As FR-EXC-05. | FR-EXC-05 |
| OI-25 | A plan returns after going away (same code, quarter already end-dated). | Blocking issue; an Admin must resolve with BPL (new plan code) before Phase 03 can complete. | FR-LOAD-02 |
| OI-26 | BPL field names and contract. | Section 7.4; adapt the mapping layer only. | FR-SCH-03 |
| OI-27 | Business timezone for windows. | Configurable; default UTC. | FR-RW-01 |

Closed by this PRD: OI-1, OI-2, OI-3, OI-4, OI-12, OI-20, OI-23.

# Appendix A. Exchange and quarter model

| Exchange | OE quarter codes (in order) |
|---|---|
| TN-I | AC |
| TN-II | SM, SY |
| TN-III | Q1, Q2, Q3, Q4 |
| TN-IV | 8Y |
| TN-XI | AL |

# Appendix B. Glossary

| Term | Meaning |
|---|---|
| BPL | Benefit plan library: the upstream source of plans, carriers and benefit types. |
| BPL carrier / offering carrier | Company-level carrier in BPL (Kaiser Permanente) / region-level carrier in BSS (Kaiser California). |
| S | New plan-year start date of a setup request; new rows start on S, ended rows end on S − 1. |
| Activation gate | A plan is active when it has no setup request or its setup request is activated. |
| Cohort / cohort plan year | Group of clients by OE quarter / one plan year of that cohort. |
| Bundle | Container of plans offered together; full exchange, custom or static. |
| CDM | Client data management users. |
| DRT / ACA workbooks | Legacy Excel inputs from Insurance Services. |
