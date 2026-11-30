<!-- Generated from BSS Data Setup - Technical Design Document (TDD).docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS Data Setup – Technical Design Document (TDD)

| Page Version | 2026.11.30 (API names: /v1/setups and carrier mapping, 8.2 (D-33); home page without the plan-year summary panel, 10; going-away actions as plan changes and BPL carriers as a setup include, 8.2 #2, #6, #13 (D-32); plan-year configuration as six grouped resources and screens, 8.2 #15 and 10 (D-31); the BSS transactional service is the main consumer: 7.1, 7.1.1, 7.2, 7.2.1 use case 8, 8.2 #5, 13.3, 14.4, 19.1 OI-30 and OI-31; Phase 02 renamed “Benefit types and carriers”; endpoint paths in 7.2.1 and 14.4 match the OpenAPI contract; TriNet team pattern: 7.2.1 sequence column, 14.2 descriptions, 14.3/14.4 order, 15.1.1/15.1.2, 19.3; house-style diagrams in 7.1.1 and 7.2.1; Phase 02 and 03 redesign: 8.1.3, 8.1.7, 8.2, 8.5, 10) |
|---|---|
| Primary Author | Vijay Kudikala |
| Document Contributors | To be added |
| Related documents | BSS Data Setup – PRD (FR, BR, validation rules, AC referenced here) · BSS Data Setup – Complex E2E Solution |

# 1. Overview

This TDD describes how the BSS Data Setup is built: one new DCP API (api-bs-hw-bss-datasetup) and UI (ui-hw-bss-datasetup) in BSS Next Generation (APM0002504), additions to the BSS setup schema, and integration with the BPL Plan API and the MSK event bus. Business behaviour is defined in the PRD; this document references PRD IDs (FR, BR, V, AC) instead of repeating them.

# 2. Team

| Role | Name |
|---|---|
| Solution Architect / Tech Lead |  |
| Engineering Manager |  |
| Enterprise Architect |  |
| Product Owner |  |
| Primary Author | Vijay Kudikala |

# 3. Approvers

| Approver role | Name |
|---|---|
| Tech Lead of Domain |  |
| Architect of Domain |  |
| Security Architect |  |
| Site Reliability Architect |  |
| DCP Architect |  |

# 4. System Overview and Operational Considerations

- Runs once per exchange, OE quarter and plan year, inside an Admin-opened renewal window (PRD BR-01). Peak load is one BPL load of about 3,000 plans.

- Long-running human work (Phases 02–05) holds no lock; the scheduler lock is taken only for the load (Phase 01) and activation (Phase 06).

- Data is written directly to the live setup tables. Isolation: plans carry setup_request_id and are active only through v_offering_benefit_plan_active; configuration is effective-dated from the plan-year start date (PRD BR-02, BR-03, BR-06).

- Operational owner: Health & Welfare engineering. Business owner: benefits setup team.

# 5. User Stories

| User story | Feature | Description |
|---|---|---|
| TBD | Renewal window and setup request | As an Admin or CDM user I create a setup inside an open window (FR-01–03). |
| TBD | BPL load | As the system I load and classify BPL data for a setup (FR-04–06). |
| TBD | Benefit types and carriers | As a CDM/Business user I map benefit types and carriers (FR-07–09). |
| TBD | Plan mapping | As a CDM/Business user I map plans to carriers and decide going-away plans (FR-10–14). |
| TBD | Plan-year setup | As a CDM/Business user I change only what differs from last year (FR-15–20). |
| TBD | Review and activation | As a reviewer I approve a validated setup and the system activates it (FR-24–31). |
| TBD | Exceptions | As an Admin I retry, cancel or re-pull a setup (FR-32–34). |
| TBD | Migration | As engineering I migrate history and strangle legacy Setup APIs (FR-37–38). |

# 6. DCP and WAF Checklist

BSS Data Setup – DCP Go To Production Checklist (link to be added).

# 7. System Components

## 7.1 Component Responsibilities

| Component | Behaviors and Responsibilities | Sourcing Option | Responsibilities |
|---|---|---|---|
| BSS Data Setup UI (ui-hw-bss-datasetup) | Angular app for windows, setup list, phase screens, previews, uploads and history. | New | Health & Welfare Team |
| BSS Data Setup API (api-bs-hw-bss-datasetup) | REST API and scheduler: request workflow, BPL load and classification, mapping and configuration endpoints, validation engine, activation, reconciliation, uploads, audit, events. | New | Health & Welfare Team |
| BPL Plan API (api-bs-hw-benplanlib-plan) | Source of plans, carriers, benefit types, regions and base plans; read only. | Reuse | Health & Welfare Team |
| Plan Mapping API (api-bs-hw-benplanlib-mapping) | Consumes setup-activated; reads active plans. | Reuse | Health & Welfare Team |
| Bundle Management API (api-bs-hw-bss-benbundle) | Consumes setup-activated. | Reuse | Health & Welfare Team |
| BSS Transactional API (repo name to be confirmed) | Main consumer: reads active plans by state, region and bundle through GET /plans (consumer scope, use case 8); consumes setup-activated. | New (next phase) | Transactional team (to be confirmed) |
| Legacy BSS API (api-bss) and setup generator | Legacy Setup APIs and Liquibase generator; strangled. | Strangle | Health & Welfare Team |
| PeopleSoft read facade | Plan-to-employee data for comparison CMP-07. | Reuse | PeopleSoft owner (TBC) |
| DCP Eventbus (MSK) | Publishes setup events. | Reuse | Platform |
| DCP AuthN/AuthZ Service | SSO and role checks. | Reuse | Platform Services |
| HW Library (lib-hw-dcp-stack) | Common benefits helpers. | Reuse | Health & Welfare Team |

### 7.1.1 Component Diagrams

The step numbers on the arrows follow one setup: users work in the UI (1, 2); the API reads BPL (3), stores the BPL snapshot and uploads in S3 (4) and the setup data in Aurora (5), and publishes setup events (6) that the consumers receive (7). The BSS transactional service, the main consumer, reads active plans by state, region and bundle through the Setup API, which reads only the active-plan view (8). Comparison reads plan-to-employee data through the temporary PeopleSoft read facade (9).

### 7.1.2 APM Impact

| APM # | APM Name | Component Name | Purpose | Data Usage | Outbound Interfaces | Inbound Interfaces |
|---|---|---|---|---|---|---|
| APM0002504 | BSS Next Generation | api-bs-hw-bss-datasetup, ui-hw-bss-datasetup | Yearly setup workflow | Benefit plans, carriers, bundles, rules | BPL Plan API, MSK, PeopleSoft facade | Setup UI |
| APM0002359 | Benefit Plan Library | api-bs-hw-benplanlib-plan | Plan source | Benefit plans | NA | Setup API |
| APM0002349 | Event bus (MSK) | Event bus | Setup events | Setup metadata | Consumers | Setup API |
| APM0001042 | Benefits Strategy Solutions | api-bss (legacy) | Legacy Setup APIs | Setup data | — | Strangled |

### 7.1.3 Logging/Monitoring

- AppDynamics: transaction monitoring and alerts on API latency and errors.

- Sentry: exceptions from UI and API.

- OpenSearch: structured logs with setupRequestId, phase and correlationId on every line.

- Metrics and alerts: load duration, activation duration, setups FAILED by cause (E1/E4), setups stale in IN_PROGRESS/ACTIVATING, event publish retries.

## 7.2 Component Collaboration

| Source Component | Target Component | Action | Collaboration format |
|---|---|---|---|
| ui-hw-bss-datasetup | api-bs-hw-bss-datasetup | Read/Write | REST |
| api-bs-hw-bss-datasetup | api-bs-hw-benplanlib-plan | Read | REST |
| api-bs-hw-bss-datasetup | Aurora MySQL | Read/Write | JDBC |
| api-bs-hw-bss-datasetup | S3 | Write/Read | AWS SDK |
| api-bs-hw-bss-datasetup | MSK | Publish Event | MSK EventBus |
| api-bs-hw-bss-datasetup | PeopleSoft read facade | Read | REST |
| MSK | BSS transactional service, api-bs-hw-benplanlib-mapping, api-bs-hw-bss-benbundle | Consume Event | MSK EventBus |
| BSS transactional service (and other consumers) | api-bs-hw-bss-datasetup: GET /plans, consumer scope (reads only v_offering_benefit_plan_active) | Read | REST |

### 7.2.1 Use Cases & Sequence Diagrams

Sequences 1 to 4 show the use cases in the table below at operation level: Sequence 1 is use case 1, Sequence 2 is use case 2, Sequence 3 is use case 3, and Sequence 4 covers use cases 5 to 7. Use case 4 (return) is one transition and use case 8 (consumer read) is one call; both are described in the table only. Paths are relative to the base path /api-bs-hw-bss-datasetup/v1 (8.2).

| # | Use Case | Detailed Description | Sequence Diagram |
|---|---|---|---|
| 1 | Create request and load (Phase 01) | 1. UI POST /setups; API checks window, inserts PENDING (open_key unique). 2. Scheduler (every 5 min) takes the ShedLock lock, selects oldest PENDING, sets IN_PROGRESS. 3. GET BPL Plan API for exchange and quarter. 4. Validate full response (schema, required fields, duplicates). 5. Store payload in S3; save hash, location, time. 6. In one transaction: insert new benefit types, classify (8.1.3), insert NEW plans with children, insert rename name rows, write going-away proposals, suggest carriers. 7. Set MAPPING / P02, release lock. Any failure: rollback, FAILED with cause (E1), release lock, publish hw-bss-setup-failed. | Sequence 1 |
| 2 | Complete a phase | 1. UI POST /setups/{id}/transitions {event: COMPLETE_PHASE, phase}. 2. API checks order and status. 3. Validation engine runs the phase checks. 4. Blocking failure: return 422 with check results (E2). 5. Pass: record PHASE audit, advance current_phase/status; for P04 run full validation and, if clean, compute fingerprint and set AWAITING_APPROVAL. | Sequence 2 |
| 3 | Approve and activate | 1. UI POST /setups/{id}/transitions {event: APPROVE}. 2. API checks role and approver ≠ creator, re-reads the BPL hash (mismatch → 409). 3. Store approved_by/at/fingerprint, set ACTIVATING. 4. Scheduler takes the lock, recomputes the fingerprint (mismatch → E4). 5. One transaction: end-date CONFIRMED going-away plans to the last day of the current plan year, sync renamed plan names, set activated_at. 6. Release lock, publish hw-bss-setup-activated (retry until acknowledged). 7. Run reconciliation, store report, set COMPLETED, publish hw-bss-setup-completed. Failure in 5: rollback, FAILED (E4). | Sequence 3 |
| 4 | Return | UI POST /setups/{id}/transitions {event: RETURN} with reason and target phase → RETURNED, current_phase = target; edits re-enabled. | Table only |
| 5 | Retry | Admin POST /setups/{id}/transitions {event: RETRY}. After E1: delete plans tagged with the request and their children, attempt_no + 1, PENDING. After E4: ACTIVATING, scheduler re-runs use case 3 from step 4. | Sequence 4 |
| 6 | Cancel | Admin POST /setups/{id}/transitions {event: CANCEL} (status not ACTIVATING/COMPLETED). One transaction: delete tagged plans and their name, region and base-mapping rows effective the plan-year start date; delete rename name rows effective the plan-year start date; set CANCELLED. Build cancel report from audit_log (configuration changed with this setup_request_id). | Sequence 4 |
| 7 | Delta re-pull | Admin POST /setups/{id}/transitions {event: RE_PULL}. Take lock, read BPL, diff against stored snapshot (8.1.6), apply in one transaction, replace snapshot, set MAPPING / P03, release lock. | Sequence 4 |
| 8 | Transactional service reads plans | 1. The BSS transactional service (service account) calls GET /plans?quarter=&asOf=&status=ACTIVE with state or region, and bundle= for a client’s bundle, with include=regions,baseMapping. 2. API checks the caller holds bss-setup:active-plans:read and uses only the consumer scope (otherwise 403). 3. API reads only the active-plan view: for a bundle, the base plans the bundle offers in the quarter and their regional plans in the state or region. 4. Returns one page of plans with their regions and base plan. How the transactional service gets the employee’s state or region and the client’s bundle (company object from a read facade, or request parameters) is decided when the api-bss APIs are migrated (OI-30). | Table only |

### 7.2.2 DCP - Strangle

| System | Component | Strangle Process |
|---|---|---|
| PEO | Setup generator (workbooks → SQL/Liquibase) and validation SQL scripts | Retired after the first full setup cycle runs on DCP with clean reconciliation. |
| PEO | api-bss Setup APIs | Each migrated to api-bs-hw-bss-datasetup; run side by side; callers move after clean comparison; legacy endpoint retired (PRD FR-37). |
| PeopleSoft | Direct setup table reads | Replaced by the BSS setup schema and, where still needed, the read facade with named owner and retirement date. |

# 8. Data Model

## 8.1 Data model and processing logic

### 8.1.1 Schema

Base tables: “BSS Master Setup Final.sql”. Additions: “BSS Setup Workflow Additions V3.sql”, applied by Liquibase:

| Object | Definition |
|---|---|
| renewal_window | Window per exchange, OE quarter, plan year; unique on the three; close ≥ open and close no later than three months after open (checked by the service, PRD FR-01). No windows are seeded; an Admin creates each one. |
| setup_request | Scope, plan_year_start_date (the plan-year start date), plan_year_end_date, status, current_phase, returned_to_phase, return_reason, failure_cause, attempt_no, bpl_pulled_at / bpl_payload_sha256 / bpl_payload_location, going_away_plans (JSON), approved_by / approved_at / approved_fingerprint, activated_at, completed_at, validation_report, reconciliation_report (JSON). Generated open_key = scope unless CANCELLED; unique. |
| audit_log | Insert-only: setup_request_id, entity_table, entity_key, action, old_value, new_value (JSON), actor, actor_role, acted_at. |
| offering_benefit_plan.setup_request_id | Set on plans created by a setup; FK to setup_request; never overwritten. |
| benefit_type.mapped_benefit_type_code | Self-FK; BPL type → BSS type when they differ. |
| v_offering_benefit_plan_active | Plans with setup_request_id NULL or whose request has activated_at set. Only plan source for consumers. |
| validation_rule | Rule library: rule_id, version, area, title, fix_hint, severity (BLOCKING\|WARNING\|INFO), phases, kind (SQL\|BUILT_IN), sql_text, owner, status (DRAFT\|APPROVED\|RETIRED), created_by, approved_by, approved_at. (rule_id, version) unique; an approved version is never edited. |
| validation_run | run_id, setup_request_id (NULL for nightly), trigger (LOAD\|PHASE\|MANUAL\|APPROVAL\|ACTIVATION\|NIGHTLY), area filter, started_by, started_at, finished_at, outcome, comparison_hash. |
| validation_result | run_id, rule_id, rule_version, result (PASS\|FAIL\|WARN\|NOT_RUN\|ERROR), row_count, sample_rows (JSON ≤ 500), duration_ms. |
| comparison_line | run_id, kind (YOY\|QOQ), entity, business_key, change (ADDED\|REMOVED\|CHANGED), old_value, new_value (JSON), explained_by (BPL_LOAD\|AUDIT:{id}\|NULL). |

going_away_plans element: {planCode, source: MISSING_FROM_BPL|MANUAL, decision: PENDING|CONFIRMED|KEPT, reason, decidedBy, decidedAt}. Check and report results: {checkId, severity, result: PASS|FAIL|WARN|NOT_RUN, expected, actual, rows[≤500], rowCount, runAt}.

### 8.1.2 Request state machine

| From | Event | To | Guard / effect |
|---|---|---|---|
| — | create | PENDING | Window open; open_key free; current_phase P01 |
| PENDING | scheduler pick-up | IN_PROGRESS | Lock acquired |
| IN_PROGRESS | load ok / load failed | MAPPING / FAILED | P02 / E1, lock released |
| MAPPING | complete P02 / P03 | MAPPING / CONFIGURING | Phase checks pass |
| CONFIGURING | complete P04 | AWAITING_APPROVAL | P02–P04 checks and full validation pass; fingerprint stored |
| AWAITING_APPROVAL | approve / return | ACTIVATING / RETURNED | Approver ≠ creator, BPL unchanged / reason and target |
| RETURNED | complete target phase | MAPPING or CONFIGURING | Continue from target |
| ACTIVATING | activation ok → reconciliation stored / activation failed | COMPLETED / FAILED | activated_at set / E4 |
| FAILED | retry | PENDING (E1) or ACTIVATING (E4) | Admin |
| Any but ACTIVATING, COMPLETED | cancel | CANCELLED | Admin; open_key freed |
| MAPPING, CONFIGURING, RETURNED, AWAITING_APPROVAL | re-pull | MAPPING (P03) | Admin; lock held during diff |

Any other transition returns 409. Writes to a request’s plans, going-away list and its cohort’s configuration return 423 while AWAITING_APPROVAL or ACTIVATING.

### 8.1.3 Classification (PRD BR-05)

- A = plans in quarter Q with end_date 9999-12-31 and visible in the active view.

- For each BPL plan b: no row (b.planId, Q) → NEW; in A with equal name → CONTINUING; in A with different name → CONTINUING_RENAMED; row exists but end-dated → issue RETURNING_PLAN (BPL-06).

- For each plan in A not in BPL → going_away_plans entry {MISSING_FROM_BPL, PENDING}.

- NEW: insert plan (effective the plan-year start date, end 9999-12-31, setup_request_id, benefit_type_code = COALESCE(mapped, code)), one name row, region rows and one base-mapping row, all effective the plan-year start date. RENAMED: insert one name row effective the plan-year start date. CONTINUING: no write.

- For each CONTINUING or CONTINUING_RENAMED plan whose BPL carrier differs from the bpl_carrier of its current offering carrier → issue CARRIER_CHANGED (BPL-05, warning); the plan keeps its offering carrier (PRD BR-15, OI-19). The plan list returns the old BPL carrier as previousBplCarrier.

### 8.1.4 Carrier suggestion (PRD BR-09)

For each NEW plan, first match wins: OTHER_QUARTER (a plan with the same benefit type and name, trimmed and ignoring case, exists in another quarter of the same exchange; PRD BR-14) → SINGLE_MAPPING (exactly one offering_carrier with bpl_carrier = BPL carrier) → AVAILABILITY_STATE (exactly one of those has offering_carrier_availability in the plan situs state) → UNRESOLVED (carrier NULL). Source is written to the plan’s CREATE audit entry. Re-run for UNRESOLVED plans after a carrier mapping changes.

### 8.1.5 Effective-dated change rule (PRD BR-03)

Implemented once in a shared repository layer for all effective-dated tables: add → insert (the plan-year start date, 9999-12-31); end → end_date = the last day of the current plan year; change a row with effective_date < the plan-year start date → end it on the last day of the current plan year and insert the changed copy from the plan-year start date; change or delete a row with effective_date = the plan-year start date → in place. Rows effective before the plan-year start date are never deleted. Optimistic locking on updated_at (409 on conflict).

### 8.1.6 Fingerprint, activation, cancel and re-pull

- Fingerprint: SHA-256 over the canonical JSON of the sorted preview line items, going_away_plans and configuration rows with effective_date = the plan-year start date or end_date = the last day of the current plan year.

- Activation transaction: UPDATE plans SET end_date = the last day of the current plan year for CONFIRMED going-away; UPDATE renamed plans’ name from their name row effective the plan-year start date; UPDATE setup_request SET activated_at = now(). Commit, then publish the event (outbox-style retry from the request row).

- Cancel / E1 retry: DELETE children (name, regions, base mapping effective the plan-year start date) then plans WHERE setup_request_id = ?; DELETE rename name rows effective the plan-year start date for Q.

- Re-pull diff: new BPL plan → NEW load; NEW plan missing → delete with children; CONTINUING missing → MISSING_FROM_BPL proposal; name change → rename handling; other attribute changes → BPL-05 warning.

### 8.1.7 Validation engine and rule library (PRD FR-40 – FR-42)

- Rules as data: each PRD rule (Appendix B) is a row in validation_rule. SQL rules return the offending rows; no rows = PASS. BUILT_IN rules are code for what SQL cannot do: BPL payload checks (BPL-01 – 03), comparisons (CMP-01 – 08), the PeopleSoft facade (CMP-07).

- Parameters: every rule is written once with named parameters bound by the engine: :setup_id, :exchange, :quarter, :prev_quarter (the most recent quarter, PRD Appendix A), :cohort_id, :s, :s_minus_1, :prior_s. No literal dates, quarters or IDs in rule SQL. :s is the plan-year start date and :s_minus_1 the day before it. :other_q is the other OE quarters of the setup’s exchange (PLN-03, PRD BR-14).

- Execution: a separate read-only datasource (SELECT-only database user); statement timeout 30 s per rule; row cap 500 stored with the full count; a rule that errors or times out records ERROR and counts as blocking for gates.

- Triggers: end of load / re-pull (BPL rules + CMP-01), phase complete (rules tagged with that phase; completing Phase 03 also runs the Phase 02 rules, and completing Phase 04 the Phase 02 and 03 rules; the same selection answers GET …/reports/checks?phase=, which the screens run before completion), manual run (all or one area, read only), approval (all rules + comparisons; stored as approval evidence), activation (REC rules + comparison), nightly at 02:00 business time across all quarters (ShedLock bss-validation-nightly).

- Lifecycle: DRAFT → test-run against a chosen setup (results not stored on the setup) → APPROVED by a second Admin → RETIRED. Changing a rule creates a new version; each result records the version it ran, so old runs stay reproducible.

- Gates: phase completion and approval use only the latest run of that trigger; any BLOCKING FAIL or ERROR keeps the gate closed (422 with the failed rules).

- Monitoring: metric bss_setup_validation_failures{rule,severity}; a new nightly BLOCKING failure raises an alert to the support channel.

### 8.1.8 Comparison engine (PRD FR-43 – FR-45)

Comparison reads two as-of views of the same effective-dated tables. Before activation the “new” side is projected: plans active on the plan-year start date + plans tagged to the setup − CONFIRMED going-away plans, with renamed plans’ names effective the plan-year start date. After activation both sides are read directly.

| Entity | Business key | Compared columns |
|---|---|---|
| offering_benefit_plan (+ name) | plan code | name, carrier, benefit type, situs, category, flags, associated plan, end date |
| offering_benefit_plan, quarter comparison | benefit type + plan name | carrier, situs, category, flags |
| offering_benefit_plan_regions | plan code + region + sub-region | mandatory flag |
| offering_base_benefit_plan_mapping | plan code | base plan code, carrier, descriptions |
| bundle / cohort_bundle | bundle name (+ cohort) | bundle type; membership |
| bundle_plan | bundle name + carrier + base plan code + benefit type | presence |
| naics_default_bundle | cohort + NAICS code | default bundle name |
| offering_rule_flag / offering_rule_config | cohort + key | value (ACA FPL amount excluded) |
| carrier_rule / carrier_rule_primary | cohort + carrier + benefit type | rule, restriction, primary flag, HQ state; primary link |
| disability_option(+_plan), bundle_disability_option, bundle_life_disability_default_plan | description / bundle + benefit type + plan | flags, plans |

- Explained: a CHANGED, ADDED or REMOVED line is explained when an audit_log row of this setup has the same entity_table and entity_key, or the line comes from the BPL load (setup-tagged plans, BPL renames, going-away decisions). Otherwise explained_by is NULL and CMP-05 fails (blocking).

- Approved = activated: at approval the sorted comparison lines are hashed into validation_run.comparison_hash. After activation the comparison runs again; REC-06 fails if the hash differs and lists the differing lines.

- Quarter comparison (CMP-02): the most recent quarter of the same exchange (PRD Appendix A): Q1 with Q4 of the previous plan year, Q2 with Q1, Q3 with Q2, Q4 with Q3, and SY with SM; not run for SM or for exchanges with one quarter. Plans are matched by benefit type + plan name (trimmed, ignoring case), because each quarter has its own plan codes (PRD BR-13, BR-14).

## 8.2 API Endpoint Request/Response Signatures

Base path /api-bs-hw-bss-datasetup/v1. OpenAPI 3.1 (docs/api/openapi.yaml); JSON; RFC 7807 errors; list endpoints take page, size, sort; configuration lists take asOf (default: the plan-year start date of the open request). Roles per PRD section 4. Conventions: one collection endpoint per resource; scope is setupRequestId, or exchange + quarter + planYear for a LIVE quarter (otherwise 404, BR-06); include= takes a fixed list per resource; an unknown include or filter value returns 400; field changes are PATCH on the resource; workflow state changes go through one transitions endpoint; roles per operation are in x-roles.

| Sr. No | Endpoint Path | HTTP Verb | Endpoint Description | Validation / behaviour |
|---|---|---|---|---|
| 1 | /renewal-windows, /renewal-windows/{id} | GET, POST, PATCH | Windows | Admin only for writes; 400 field errors; 409 duplicate |
| 2 | /setups, /setups/{id} | GET, POST | Requests; GET /setups/{id}?include=loadSummary,goingAway,phaseHistory,carrierMappings | Window open; 409 when open_key taken |
| 3 | /setups/{id}/transitions | POST | Workflow events: COMPLETE_PHASE, APPROVE, RETURN, RETRY, CANCEL, RE_PULL, RESOLVE_ISSUE | Guards per 8.1.2; permission per event (14.4); 409 transition not allowed, 422 failed checks, 423 locked; APPROVE answers 202 |
| 4 | /setups/{id}/reports/{kind}: validation, reconciliation, cancel, preview, checks?phase= | GET | Reports | checks and preview may run the rule engine; 404 until a stored report exists; the Benefit types and carriers and Plan mapping screens run checks?phase= to show the checks and keep “Complete” unavailable while a blocking check fails |
| 5 | /plans (scope; status, classification, unresolved, search; include=carrier,regions,baseMapping,nameHistory), PATCH /plans (bulk carrier assignment, or base plan code and description), PATCH /plans/{code}?setupRequestId= (fields, regions, newName, baseMapping) | GET, PATCH | Plans of a setup or of a live quarter; also the consumer read of active plans (quarter + asOf + status=ACTIVE; filters state, region and bundle for the BSS transactional service, use case 8) | Carrier must map to the plan’s BPL carrier; bulk changes are all or nothing and apply to new plans only; key fields read only; service accounts limited to the consumer read |
| 6 | Going-away actions are plan changes (D-32): PATCH /plans (many plans) or PATCH /plans/{code} with goingAway {action: END, CONFIRM, KEEP, RESET or REMOVE; reason} | POST, PATCH, DELETE | Going-away decisions (read through include=goingAway; no endpoints of their own) | Reason required for KEPT and MANUAL; bulk requests are all or nothing; PENDING resets a decision; confirmed plans end on the last day of the current plan year |
| 11 | /benefit-types, /benefit-types/{code} | GET, POST, PATCH | Benefit types; the mapping is a field | Mapped target exists and is not itself mapped; POST needs setupRequestId; code 2–10 capital letters or digits |
| 12 | /offering-carriers (scope; include=nameHistory,planCount), /offering-carriers/{id} (include=nameHistory,availability), /offering-carriers/{id}/availability, /{availabilityId} | GET, POST, PATCH, DELETE | Carriers, names, ZIPs | Unique name; ZIP 5 or 9 digits; DELETE /offering-carriers/{id} only when nothing refers to the carrier (409 carrier-in-use) |
| 13 | GET /setups/{id}?include=carrierMapping (D-32; no endpoint of its own) | GET | BPL carriers in snapshot with mappings | — |
| 15 | /{group} for six groups: /cohorts (plan years), /rule-sets (flags, configs), /carrier-rules (primaries), /bundles (plans, quarters, NAICS defaults, disability options, default plans), /disability-options (plans), /supplements (excess options, voluntary plan types); GET returns the parent rows with their parts and form metadata: setup scope every date with a status (ACTIVE, FUTURE, EXPIRED), live scope the plan year’s first day. Writes: /{group}/{id} and /{group}/{id}/{part}/{partId} (D-31) | GET, POST, PATCH, DELETE, POST …/end | Plan-year configuration (17 tables in 6 groups) | Change rule 8.1.5; FK and field rules per PRD FR-17–19 |
| 16 | /audit-log | GET | History | Filters: setupRequestId, table, actor, date |
| 18 | /setups/{id}/validation-runs | GET, POST | List runs; start a manual run {area?} | Read only; 409 while loading or activating |
| 19 | /validation-runs/{runId}, /validation-runs/{runId}/results?format=csv | GET | Run results and offending rows | Rows capped at 500 per rule |
| 20 | /setups/{id}/comparisons?kind=YOY\|QOQ&entity=&change=&explained= | GET | Comparison lines | Paged; CSV export |
| 21 | /validation-rules, /validation-rules/{ruleId}?include=versions, PATCH /validation-rules/{ruleId} (definition, or status APPROVED or RETIRED), POST /validation-rules/test-runs | GET, POST, PATCH | Rule library | Admin; approver ≠ author; SQL parsed and run read-only before save |
| 22 | /offerings?planYear= | GET | Home-page offering overview: one tile per exchange and OE quarter with status LIVE, IN_SETUP or NOT_SET_UP, plan-year dates, counts of plans, carriers, bundles and rules, the activating setup; plus availableYears and defaultYear (FR-46) | All roles; counts only from the active-plan view and activated configuration; an IN_SETUP quarter shows nothing of its setup (BR-06) |
| 23 | /uploads?target=bundle-plans\|carrier-availability\|base-mappings | POST (multipart) | CSV uploads | 400 upload-rejected; per-row results as JSON or CSV; base-mappings: plan_code, base_plan_code, base_plan_description, new plans of the setup only |

## 8.3 Event Specifications

| Event Name | Topic Name | Event Specification |
|---|---|---|
| Setup activated | hw-bss-setup-activated | Envelope: RequestIdentifier (UUIDv7), Producer: H&W, Owner: BSS Data Setup, TimeStamp, ContentType: application/json, ContentVersion: v1, Subject: setup, Verb: Activated. Payload: { setupRequestId, exchange, quarter, planYear, planYearStart, activatedAt, counts: { new, continuing, renamed, goingAway } } |
| Setup completed | hw-bss-setup-completed | Same envelope, Verb: Completed. Payload: { setupRequestId, completedAt, reconciliation: { pass, fail, warn } } |
| Setup failed | hw-bss-setup-failed | Same envelope, Verb: Failed. Payload: { setupRequestId, exception: E1\|E4, cause, failedAt } |

## 8.4 Request/Response Examples

Representative contracts. The OpenAPI 3.1 specification (docs/api/openapi.yaml) is the source of truth; field names here are the agreed JSON names.

### Create a setup request

| POST /api-bs-hw-bss-datasetup/v1/setups{ "exchange": "TN-III", "openEnrollmentQuarter": "Q1", "planYear": 2027, "planYearStartDate": "2027-01-01" } 201 Created{ "id": 1042, "status": "PENDING", "currentPhase": "P01",  "exchange": "TN-III", "openEnrollmentQuarter": "Q1", "planYear": 2027,  "planYearStartDate": "2027-01-01", "planYearEndDate": "2027-12-31",  "createdBy": "jdoe", "createdAt": "2026-11-02T14:05:11Z", "attemptNo": 1 } 409 Conflict  (application/problem+json){ "type": "urn:bss-setup:error:scope-already-open", "title": "A setup already exists for this scope",  "status": 409, "detail": "Setup 1041 for TN-III Q1 2027 is AWAITING_APPROVAL", "instance": "/setups" } |
|---|

### Complete a phase

| POST /api-bs-hw-bss-datasetup/v1/setups/1042/transitions { "event": "COMPLETE_PHASE", "phase": "P03" } 200 OK{ "id": 1042, "status": "CONFIGURING", "currentPhase": "P04",  "phase": { "code": "P03", "completedBy": "asmith", "completedAt": "2026-11-09T10:21:40Z" } } 422 Unprocessable Entity{ "type": "urn:bss-setup:error:exit-checks-failed", "title": "Phase P03 cannot be completed", "status": 422,  "checks": [ { "checkId": "PLN-01", "severity": "BLOCKING", "result": "FAIL", "rowCount": 2,                "rows": [ { "planCode": "KP-2201" }, { "planCode": "KP-2202" } ],                "fix": "Assign an offering carrier to each plan" } ] } |
|---|

### List the setup’s plans

| GET /api-bs-hw-bss-datasetup/v1/plans?setupRequestId=1042&classification=NEW&unresolved=true&page=0&size=50 200 OK{ "content": [    { "planCode": "KP-2201", "openEnrollmentQuarter": "Q1", "name": "Kaiser HMO Gold 2027",      "classification": "NEW", "benefitTypeCode": "MED", "bplCarrier": "Kaiser Permanente",      "offeringCarrierId": null, "suggestionSource": "UNRESOLVED", "situs": "CA",      "effectiveDate": "2027-01-01", "endDate": "9999-12-31", "updatedAt": "2026-11-02T14:20:03Z" } ],  "page": 0, "size": 50, "totalElements": 2 } |
|---|

### Approve

| POST /api-bs-hw-bss-datasetup/v1/setups/1042/transitions { "event": "APPROVE" } 202 Accepted{ "id": 1042, "status": "ACTIVATING", "approvedBy": "mlee", "approvedAt": "2026-11-12T16:02:09Z" } 409 Conflict{ "type": "urn:bss-setup:error:bpl-changed", "title": "BPL data changed since the pull", "status": 409,  "detail": "Run a delta re-pull before approving" } |
|---|

### Event: hw-bss-setup-activated

| { "requestIdentifier": "01938f2e-7c41-7d2a-9b3e-5a1f0c6d4e21",  "producer": "HW", "owner": "BSS Data Setup", "timeStamp": "2026-11-12T16:03:55Z",  "contentType": "application/json", "contentVersion": "v1", "subject": "setup", "verb": "Activated",  "payload": { "setupRequestId": 1042, "exchange": "TN-III", "quarter": "Q1", "planYear": 2027,               "planYearStart": "2027-01-01", "activatedAt": "2026-11-12T16:03:54Z",               "counts": { "new": 40, "continuing": 812, "renamed": 3, "goingAway": 5 } } } |
|---|

## 8.5 Error Catalogue

All errors are RFC 7807 application/problem+json with type = urn:bss-setup:error:<code>. The UI shows title, and detail where present.

| Code | HTTP | Raised when | Message (title) |
|---|---|---|---|
| validation-failed | 400 | Field-level validation fails (dates, lengths, formats) | Some fields are not valid (details per field) |
| carrier-in-use | 409 | Removing an offering carrier that a plan, base plan mapping, availability row, carrier rule or bundle plan refers to | This carrier is in use and cannot be removed |
| reason-required | 400 | Return, KEPT or MANUAL going-away without a reason | A reason is required |
| carrier-not-allowed | 400 | Offering carrier is not mapped to the plan’s BPL carrier | This carrier is not mapped to the plan’s BPL carrier |
| upload-rejected | 400 | Not a CSV, over 10 MB, or a required column is missing | The file cannot be processed |
| forbidden | 403 | The role does not allow the action (section 14.4) | You do not have permission for this action |
| approver-is-creator | 403 | The user who created the setup tries to approve it | The creator of a setup cannot approve it |
| not-found | 404 | Unknown setup, plan or record | Not found |
| window-not-open | 409 | Create outside the renewal window or with no window | The renewal window is not open |
| scope-already-open | 409 | A non-cancelled setup exists for the scope | A setup already exists for this scope |
| invalid-transition | 409 | Action not allowed in the current status (8.1.2) | This action is not allowed in status {status} |
| phase-out-of-order | 409 | A later phase is completed before the current one | Complete phase {current} first |
| bpl-changed | 409 | BPL fingerprint differs at approval | BPL data changed since the pull |
| stale-update | 409 | Optimistic lock: the row changed since it was read | This record was changed by someone else — reload |
| exit-checks-failed | 422 | A blocking check fails on phase completion or full validation | Phase {phase} cannot be completed |
| edits-locked | 423 | Write to a setup that is AWAITING_APPROVAL or ACTIVATING | This setup is locked for review |

# 9. DCP Data Object/Service Dependencies

| # | Data Service Dependency | Data Service Endpoint | Exception Requested | Additional Comments |
|---|---|---|---|---|
| 1 | BPL | Plans, carriers, benefit types, regions, base plans by exchange and quarter | Not required | Endpoint and field contract to confirm (OI-26) |
| 2 | PeopleSoft plan-to-employee | Read facade | Yes (temporary) | Named owner and retirement date required |

# 10. User Interface

Look and feel: a light, calm, elegant palette; no dark or high-contrast themes.

Figma: to be added. Screens:

| Screen | Phase | Main actions |
|---|---|---|
| Renewal windows | — | Create, edit |
| Home | — | Tiles for the work areas (Setups, Renewal windows, Plans, Carriers, Rules and configs, Offering overview, Validation rule library, Audit log), each with one line of counts. No summary panel: the plan year in effect is shown on Offering overview. |
| Plans (read only) | — | Exchange, quarter and plan year, plus one plan picker that narrows every tab; tabs Full plans, Bundle plans, Default plans, Base to regional plan mappings; column-header filters (text contains, value lists) |
| Rules and configs (read only) | — | Same scope bar; the six Plan-year setup screens, read only, as in effect on the plan year’s first day |
| Offering overview | — | Pick a plan year; one tile per exchange and quarter (Live, Setup in progress, Not set up) with counts; a Live tile opens Plans for that quarter (FR-46) |
| Setup list / setup page | All | Create, filter, phase stepper, issues, history; “Complete phase” unavailable, with the reason, while a blocking check of the phase fails |
| Benefit types and carriers | 02 | Checks panel (blocking checks with links; Phase 03 preview as information); carriers table (BPL carrier, status, new plans, plans without a carrier as Phase 03 information, offering carriers; add, rename, availability and ZIP CSV, remove an unused carrier); benefit types (map a new type, keep it, or create a BSS type and map to it) |
| Plan mapping | 03 | Checks panel; tiles Unresolved, Going away, Renamed, New, Continuing, Base mappings, Carrier changed; one table (plan ID, name, benefit type, offering carrier, region, status, plus view columns) with column filters, selection across pages and “select all of a BPL carrier”; bulk assign carrier, confirm / keep / reset going-away, end plans, set base plan; base plan CSV upload; detail drawer |
| Plan-year setup: Cohorts, Rule sets, Carrier rules, Bundles, Disability options and Supplements | 04 | One list per screen (parent rows on the left, the chosen one with its parts on the right); every row of every date with its status Active, Future or Expired; filter and search; add, change, end or delete by the change rule |
| Preview and approval | 05 | Review, approve, return |
| Reports | 05, 06 | Validation, reconciliation, cancel reports |

# 11. Environments

| Application | Environment | Users |
|---|---|---|
| ui-hw-bss-datasetup, api-bs-hw-bss-datasetup | Stage / QE | Engineering, BUV users |
| ui-hw-bss-datasetup, api-bs-hw-bss-datasetup | Support | Engineering |
| ui-hw-bss-datasetup, api-bs-hw-bss-datasetup | Prod | Admin, CDM, Business users |

# 12. Compliance Service Requirements

Not applicable. Container orchestration follows the DCP standard.

# 13. Infrastructure Requirements

| Resource | Resource Type |
|---|---|
| api-bs-hw-bss-datasetup, ui-hw-bss-datasetup repositories and CI/CD | Code repository |
| AWS Aurora MySQL (H&W cluster, BSS setup schema) | Database |
| AWS MSK topics (13.3) | Event bus |
| AWS S3 bucket (13.4) | Storage |
| K8s deployments | UI and API containers |
| Secrets Manager | Secrets |
| AppDynamics, Sentry, OpenSearch | Logging/Monitoring |
| Stage, Support, Prod | Environments |

## 13.1 Database Schemas & Data Structures

See 8.1.1 and the two SQL files. The scheduler lock uses ShedLock (shedlock table, library-managed) unless a DCP standard lock is mandated.

| Operational metric | Estimate |
|---|---|
| Transactions per second | Low (< 5 TPS); bursts during a load |
| Records per load | About 3,000 plans plus children |
| Recovery Time Objective | Standard DCP Aurora |
| Recovery Point Objective | Standard DCP Aurora |
| Data retention | Per OI-7; default no purge |

## 13.2 Microservice Container Orchestration Requirements

Standard DCP. API: 2 replicas (scheduler runs on one through the lock). UI: 2 replicas.

## 13.3 Queues and Topics

| Topic Name | Producer App | Consumer App | Use case |
|---|---|---|---|
| hw-bss-setup-activated | api-bs-hw-bss-datasetup | BSS transactional service, api-bs-hw-benplanlib-mapping, api-bs-hw-bss-benbundle (to confirm) | Setup plans became active |
| hw-bss-setup-completed | api-bs-hw-bss-datasetup | Monitoring / reporting | Reconciliation stored |
| hw-bss-setup-failed | api-bs-hw-bss-datasetup | Monitoring / alerts | E1 or E4 |
| <topic>-<consumer-app>-dlt | — | — | Each consumer owns its dead-letter topic per H&W convention |

## 13.4 Storage

S3 bucket for BPL payloads (bpl/{setupRequestId}/{pulledAt}.json) and uploads (uploads/{type}/{uploadId}.csv plus result file). Encrypted (SSE-KMS); private.

## 13.5 Configuration Properties

Externalised per environment (Spring configuration); changing a value needs no code change.

| Property | Default | Meaning |
|---|---|---|
| bss.setup.scheduler.poll-interval | PT5M | How often the scheduler looks for PENDING and ACTIVATING requests |
| bss.setup.scheduler.stale-threshold | PT24H | IN_PROGRESS / ACTIVATING longer than this becomes FAILED (Timed out) |
| bss.setup.lock.name / lock.max-hold | bss-setup-run / PT2H | ShedLock name and maximum hold time |
| bss.setup.load.timeout | PT30M | Upper limit for one load |
| bss.setup.activation.timeout | PT5M | Upper limit for one activation |
| bss.setup.bpl.base-url / bpl.read-timeout | per env / PT2M | BPL Plan API endpoint and read timeout |
| bss.setup.validation.going-away-warn-percent | 10 | PLN-06 threshold (OI-33) |
| bss.setup.validation.plan-count-change-percent | 10 | BPL-08 threshold (OI-33) |
| bss.setup.validation.statement-timeout | PT30S | Limit per rule query |
| bss.setup.validation.nightly-cron | 0 0 2 * * * | Nightly run across all quarters |
| bss.setup.business-timezone | UTC | Timezone for renewal-window dates (OI-27) |
| bss.setup.upload.max-size | 10MB | Largest CSV accepted |
| bss.setup.checks.max-rows | 500 | Rows stored per failed check |
| bss.setup.events.topic-prefix | hw-bss-setup | MSK topic prefix |
| bss.setup.peoplesoft-facade.enabled | true | If false, CMP-07 reports NOT_RUN |

# 14. Security & Privacy

## 14.1 Security

| Security Team Questions | Product/Engineering Response |
|---|---|
| Are any credentials or passwords collected/displayed by this feature? | No |
| Are we saving new information from customers/vendors/partners? Does it include PII, PHI or other sensitive information? | No. Benefit plan setup data only; audit holds employee user IDs of setup users. |
| Does this feature change/expose banking information or payroll details? | No |
| Does this feature display sensitive information that should be restricted? | No; role-based access per PRD section 4. |
| Does this feature generate any output file or data blob that contains customer data? | No customer data; CSV result files contain setup data only. |
| Does this feature rely on services outside of DCP? | PeopleSoft read facade (CMP-07 only); if down, CMP-07 reports NOT_RUN and the setup continues. |
| Does this feature require a new console functionality for support? | No |
| Does this feature share or ingest customer data with/from a partner or vendor? | No |
| Will this feature be available on the mobile app? | No |
| Does this feature add new permission/admin privilege logic? | Yes: Admin, CDM, Business, Viewer roles in DCP AuthZ. Validation rule SQL is stored in the database but runs only through a SELECT-only user, after a second Admin approves it. |

## 14.2 Privacy

| Compliance | Description | Is Applicable? |
|---|---|---|
| N/A | Benefit plan setup data only; no PII or PHI is saved. The audit log holds the employee user IDs of setup users (14.1). | Yes |
| SOC | Not applicable: benefit plan setup data only. | No |
| HIPAA | No PHI is saved or produced (14.1). | No |
| SOX | Not applicable: no financial reporting data. | No |
| Privacy (state laws) | No customer personal data; the audit log holds the user IDs of setup users only. | No |
| NACHA | Not applicable: no banking or payroll data (14.1). | No |

## 14.3 Legal/Compliance

Only TriNet-approved open-source libraries (ShedLock, Spring, Angular).

## 14.4 Roles and Permissions

Permissions are checked by DCP AuthZ on every endpoint; the “approver ≠ creator” rule is enforced in the service. Permission keys follow the DCP naming pattern and are to be confirmed with the platform team (OI-29).

| Permission key | Admin | CDM | Business | Viewer | Endpoints |
|---|---|---|---|---|---|
| bss-setup:window:write | ✓ |  |  |  | POST /renewal-windows, PATCH /renewal-windows/{id} |
| bss-setup:request:create | ✓ | ✓ |  |  | POST /setups |
| bss-setup:phase:edit | ✓ | ✓ | ✓ |  | Phase 02–04 writes, uploads |
| bss-setup:phase:complete | ✓ | ✓ | ✓ |  | POST …/transitions (COMPLETE_PHASE) |
| bss-setup:request:approve |  | ✓ | ✓ |  | POST …/transitions (APPROVE, RETURN) |
| bss-setup:request:admin | ✓ |  |  |  | POST …/transitions (RETRY, CANCEL, RE_PULL) |
| bss-setup:validation:run | ✓ | ✓ | ✓ |  | POST …/validation-runs |
| bss-setup:rule:write | ✓ |  |  |  | POST /validation-rules, PATCH /validation-rules/{ruleId}, POST /validation-rules/test-runs, PATCH status RETIRED |
| bss-setup:rule:approve | ✓ (not the author) |  |  |  | PATCH /validation-rules/{ruleId} status APPROVED |
| bss-setup:read | ✓ | ✓ | ✓ | ✓ | All GET endpoints |
| bss-setup:active-plans:read | service accounts |  |  |  | GET /plans?quarter=&asOf=&status=ACTIVE (with state, region, bundle) |

# 15. Development Plan

## 15.1 Software Stack / DCP ADR Compliance

### 15.1.1 Software Stack

| Tier | Software | Component | New? |
|---|---|---|---|
| Web | Angular 20, Design system | ui-hw-bss-datasetup | No |
| API | Docker, Spring Boot 3.5, Corretto 17, REST, ShedLock | api-bs-hw-bss-datasetup | No |
| Event bus | MSK Kafka | DCP event bus | No |
| Database | Aurora MySQL, Liquibase | BSS setup schema | No |
| Storage | S3 | Setup bucket | No |

### 15.1.2 DCP ADR Compliance

| Key DCP ADRs that impact the design | Impacted System Components |
|---|---|
| ADR - Bootstrap Microarchitecture; ADR - API Protocol; ADR - Build System | api-bs-hw-bss-datasetup |
| ADR - Database; Configuration Management; CDK Terraform | api-bs-hw-bss-datasetup, BSS setup schema |
| ADR - Authentication Service; Authorization Service | ui-hw-bss-datasetup, api-bs-hw-bss-datasetup |
| ADR - DCP Event Based Integration using MSK | api-bs-hw-bss-datasetup |
| ADR - Monitoring | api-bs-hw-bss-datasetup, ui-hw-bss-datasetup |
| ADR - Design System | ui-hw-bss-datasetup |

## 15.2 Test & QA Plan

| Component | Test Approach |
|---|---|
| api-bs-hw-bss-datasetup | Every build (mvnw verify) runs the ArchUnit architecture rules, the BPL load tests and the Spotless format check. Unit and integration tests (classification, carrier suggestion, change rule, fingerprint, Testcontainers MySQL, BPL contract tests, rollback tests) are deferred for now. |
| ui-hw-bss-datasetup | End-to-end checks per phase with browser scripts; component tests are deferred for now. |
| Validation rules | Each rule ships with one dataset that makes it fail and one that makes it pass; the rule library runs against last year’s data in Stage before go-live and its results are reviewed with the business. |
| End to end | Every PRD acceptance criterion (AC-01–AC-55) automated or scripted; BUV on one exchange and quarter in Stage with real BPL data; dual-run comparison with the legacy generator. |

## 15.3 Code Structure and Standards

The API uses layer packages under com.trinet.hw.bss.datasetup with one call chain: controller → service → DAO → repository.

controller — REST endpoints only: validate input, map DTOs, call one service interface. No business logic, no DAO or repository calls.

service, service/impl — every service is an interface with a *ServiceImpl that holds the business logic and the transactions. A service calls DAO interfaces, other service interfaces and clients; never a repository. service/support holds shared components (built-in rules, carrier suggestion, SQL guard).

dao, dao/impl — one DAO per aggregate (interface + *DaoImpl), the service’s only gateway to data: it combines repositories, applies effective dating and maps entities to and from models. No business decisions and no transactions of its own.

repository — all SQL (Spring Data interfaces and JDBC query classes), called only by DAOs. The one exception is the validation engine, which runs rule SQL through its read-only datasource.

entity, model, dto — database entities, shared enums and values, request and response records.

client, helper, util, exception, config, security, scheduler, event — BPL integration, helpers, errors, configuration, roles, scheduled jobs and events.

The build enforces the chain with ArchUnit rules (controllers call only service interfaces; services never call repositories; repositories are called only from DAOs; @Transactional only on services; no field injection; classes in the package for their role; no upward dependencies; no package cycles) and the Spotless format check. Code follows SOLID, uses design patterns where they remove complexity, and chooses data structures and queries by their cost (no quadratic loops over large sets, no N+1 queries).

The team’s coding standards (coding-standards.md) apply to every change in the API and the UI.

# 16. Failure Mode Effects Analysis

| Process Step | Potential Failure | Potential Effect | SEV | Potential Cause | Probability | Current Controls | Improvements Required |
|---|---|---|---|---|---|---|---|
| BPL load | BPL unavailable or invalid | Setup cannot start | Medium | BPL outage, contract change | Low | E1 with cause; Admin retry; alert | Contract tests (OI-26) |
| BPL load | Load fails mid-way | Partial data | High | DB error | Low | Single transaction rollback | No |
| Scheduler | Request stuck IN_PROGRESS / ACTIVATING | Setup blocked | Medium | Pod restart | Low | Stale threshold 24 h → FAILED; ShedLock expiry | No |
| Activation | Transaction fails | Plans not active | High | DB error, fingerprint mismatch | Low | Rollback; E4; Admin retry | No |
| Activation | Event not delivered | Consumers miss activation | Medium | MSK outage | Low | Retry until acknowledged; consumers can poll active view | No |
| Consumers | Consumer reads base table, not view | Inactive plans visible | High | Consumer change | Medium | View-only access for consumers; code review | DB grants on view only |
| Validation | A rule is wrong, slow or fails | Bad data passes or a gate blocks | High | Rule SQL error, schema change | Medium | Second-Admin approval; test-run; 30 s timeout; ERROR counts as blocking | Pass/fail datasets per rule |
| Cancel | Delete fails | Orphan plans | Medium | DB error | Low | Single transaction; REC-05 check | No |

# 17. AI Addendum

Not applicable. No AI/ML component.

# 18. Launch Plan

- 1 — Liquibase schema additions and historical migration; migration report signed off (PRD FR-38).

- 2 — Release API and UI to Stage; BUV with one exchange and quarter.

- 3 — Pilot in Prod on one exchange and quarter, with the legacy generator run in parallel and outputs compared.

- 4 — Rollout to all exchanges and quarters; strangle legacy Setup APIs one by one (7.2.2).

- 5 — Retire the generator, workbooks and validation scripts after a clean cycle.

# 19. Appendix

## 19.1 Technical open items and build defaults

| ID | Item | Build default |
|---|---|---|
| OI-8 | Polling interval, stale threshold, time limits | Poll 5 min; stale 24 h; load 30 min; activation 5 min |
| OI-14 | Legacy data anomalies in migration | Quarantine to an exception report and continue |
| OI-15 | Delta sync during transition or one-way cutover | One-way cutover through read facades |
| OI-17 | Migration tooling | Liquibase-managed jobs on the approved DCP pattern |
| OI-18 | Dual-run period for legacy Setup APIs | One full setup cycle with clean comparisons |
| OI-21 | Legacy 31 Dec 2099 end dates | Converted to 9999-12-31 during migration |
| OI-26 | BPL endpoint and field contract | Mapping layer isolated; contract tests |
| OI-28 | Scheduler lock mechanism | ShedLock on Aurora unless a DCP standard applies |
| OI-29 | DCP AuthZ permission keys | Keys in 14.4 until the platform team confirms naming |
| OI-30 | Transactional service inputs: the employee’s state or region, the client’s bundle, and whether it calls per employee or keeps a copy on setup-activated | Decided when the api-bss APIs are migrated: company object from a read facade, or sent as request parameters |
| OI-31 | Bundle data seen by consumers before activation (PRD A1) | Open. Plans returned are always active; bundle plan rows are effective-dated and are not held back until activation |

## 19.2 References

- BSS Data Setup – PRD

- BSS Data Setup – Complex E2E Solution

- BSS Master Setup Final.sql; BSS Setup Workflow Additions V3.sql

- Denali Customer Platform – Architectural Patterns, Standards and Developer Guides

## 19.3 Documentation Artifacts

- API contract: docs/api/openapi.yaml (OpenAPI 3.1, source of truth for 8.2)

- Data model: db/BSS Master Setup v4.dbml and the generated db/BSS Master Setup v4.sql; changes recorded in docs/BSS Database Review.md

- Validation rule library: apps/api-bs-hw-bss-datasetup/src/main/resources/validation/rules.yml

- Diagrams: docs/diagrams (component and sequence diagrams of 7.1.1 and 7.2.1; generators in tools/)

- Coding standards: coding-standards.md (15.3)
