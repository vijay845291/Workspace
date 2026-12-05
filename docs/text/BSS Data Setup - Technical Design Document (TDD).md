<!-- Generated from BSS Data Setup - Technical Design Document (TDD).docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS Data Setup – Technical Design Document (TDD)

| Page Version | Version 2026.12.06. Changes are listed in the change history (19.5). |
|---|---|
| Primary Author | Vijay Kudikala |
| Document Contributors | To be added |
| Related documents | BSS Data Setup – PRD · BSS Data Setup – Complex E2E Solution · BSS Data Setup – API Specification |

# 1. Overview

This TDD describes how the BSS Data Setup is built: one new DCP API (api-bs-hw-bss-datasetup) and UI (ui-hw-bss-datasetup) in BSS Next Generation (APM0002504), additions to the BSS setup schema, and integration with the BPL Plan API. Business behaviour is defined in the PRD. This document reads on its own: each rule it relies on is written out, and its PRD ID is kept only as a tag in square brackets. [D-35]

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

- Runs once per exchange, OE quarter and plan year, inside an Admin-opened renewal window. Only one setup can exist for an exchange, quarter and plan year; a new one can be created only after the previous one is cancelled [BR-01]. Peak load is one BPL load of about 3,000 plans.

- Long-running human work (Phases 02–05) holds no lock; the run lock is taken only for the load (Phase 01), a re-pull from BPL and activation (Phase 06).

- Data is written directly to the live setup tables. Plans carry setup_request_id and are active only through v_offering_benefit_plan_active, so plans created by a setup are offered to no one until the setup is activated, and then all of them become active together [BR-06]. Every new or changed row follows the effective-dated change rule (8.1.5).

- Operational owner: Health & Welfare engineering. Business owner: benefits setup team.

# 5. User Stories

| User story | Feature | Description |
|---|---|---|
| TBD | Renewal window and setup request | As an Admin I open a renewal window for an exchange, quarter and plan year, and an Admin or CDM user creates the setup in it. [FR-01 to FR-03] |
| TBD | BPL load | As the system I load plans, carriers, benefit types, regions and base plans from BPL, classify every plan and suggest carriers, or fail the setup with the reason. [FR-04 to FR-06] |
| TBD | Benefit types and carriers | As a CDM or Business user I map new BPL benefit types and set up offering carriers and their ZIP availability. [FR-07 to FR-09] |
| TBD | Plan mapping | As a CDM or Business user I give each new plan its carrier, attributes and base plan, and decide every going-away plan. [FR-10 to FR-14] |
| TBD | Plan-year setup | As a CDM or Business user I change only what differs from last year in rules, bundles, NAICS defaults, disability options and supplements. [FR-15 to FR-20] |
| TBD | Review and activation | As a CDM or Business user who did not create the setup I review the preview and approve or return it; the system then activates all new plans at once and reconciles. [FR-24 to FR-31] |
| TBD | Exceptions | As an Admin I retry a failed setup, cancel one before activation, or re-pull from BPL. [FR-32 to FR-34] |
| TBD | Migration | As engineering I move the legacy Setup APIs to DCP and migrate and reconcile historical setup data. [FR-37, FR-38] |

# 6. DCP and WAF Checklist

BSS Data Setup – DCP Go To Production Checklist (link to be added).

# 7. System Components

## 7.1 Component Responsibilities

| Component | Behaviors and Responsibilities | Sourcing Option | Owner team |
|---|---|---|---|
| BSS Data Setup UI (ui-hw-bss-datasetup) | Angular app for windows, setup list, phase screens, previews, uploads and history. | New | Health & Welfare Team |
| BSS Data Setup API (api-bs-hw-bss-datasetup) | REST API and scheduler: request workflow, BPL load and classification, mapping and configuration endpoints, validation engine, activation, reconciliation, uploads, audit, setup log records. | New | Health & Welfare Team |
| BPL Plan API (api-bs-hw-benplanlib-plan) | Source of plans, carriers, benefit types, regions and base plans; read only. | Reuse | Health & Welfare Team |
| Plan Mapping API (api-bs-hw-benplanlib-mapping) and Bundle Management API (api-bs-hw-bss-benbundle) | Read active plans through the Setup API when they need them (use case 8). | Reuse | Health & Welfare Team |
| BSS Transactional API (repo name to be confirmed) | Main consumer of the active plans (use case 8). | New (next phase) | Transactional team (to be confirmed) |
| Legacy BSS API (api-bss) and setup generator | Legacy Setup APIs and Liquibase generator; strangled. | Strangle | Health & Welfare Team |
| PeopleSoft read facade | Plan-to-employee data for the comparison of plan-to-employee mapping changes [CMP-07]. | Reuse | PeopleSoft owner (TBC) |
| DCP AuthN/AuthZ Service | SSO and role checks. | Reuse | Platform Services |
| HW Library (lib-hw-dcp-stack) | Common benefits helpers. | Reuse | Health & Welfare Team |

### 7.1.1 Component Diagrams

The step numbers on the arrows follow one setup: users work in the UI (1, 2); the API reads BPL (3) and keeps the setup data in Aurora, including the BPL response of each load and re-pull (4). The BSS transactional service (the main consumer), Plan Mapping and Bundle Management read the active plans of a quarter on a date through the Setup API, which reads only the active-plan view (5). Comparison reads plan-to-employee data through the temporary PeopleSoft read facade (6). A setup's plans are visible to consumers the moment activation commits. There is no file storage: nothing is written to S3 [D-39].

### 7.1.2 APM Impact

| APM # | APM Name | Component Name | Purpose | Data Usage | Outbound Interfaces | Inbound Interfaces |
|---|---|---|---|---|---|---|
| APM0002504 | BSS Next Generation | api-bs-hw-bss-datasetup, ui-hw-bss-datasetup | Yearly setup workflow | Benefit plans, carriers, bundles, rules | BPL Plan API, PeopleSoft facade | Setup UI; BSS transactional service, Plan Mapping and Bundle Management (GET /v1/setup/plans) |
| APM0002359 | Benefit Plan Library | api-bs-hw-benplanlib-plan | Plan source | Benefit plans | NA | Setup API |
| APM0001042 | Benefits Strategy Solutions | api-bss (legacy) | Legacy Setup APIs | Setup data | — | Strangled |

### 7.1.3 Logging/Monitoring

- AppDynamics: transaction monitoring and alerts on API latency and errors.

- Sentry: exceptions from UI and API.

- OpenSearch: structured logs with setupRequestId, phase and correlationId on every line.

- Metrics and alerts: load duration, activation duration, setups FAILED by cause (load failure or activation failure), setups stale in IN_PROGRESS/ACTIVATING, an alert on every setup failed log record (8.3).

## 7.2 Component Collaboration

| Source Component | Target Component | Action | Collaboration format |
|---|---|---|---|
| ui-hw-bss-datasetup | api-bs-hw-bss-datasetup | Read/Write | REST |
| api-bs-hw-bss-datasetup | api-bs-hw-benplanlib-plan | Read | REST |
| api-bs-hw-bss-datasetup | Aurora MySQL | Read/Write | JDBC |
| api-bs-hw-bss-datasetup | PeopleSoft read facade | Read | REST |
| BSS transactional service (and other consumers) | api-bs-hw-bss-datasetup: active plans (use case 8) | Read | REST |

### 7.2.1 Use Cases & Sequence Diagrams

Sequences 1 to 4 show the use cases in the table below at operation level: Sequence 1 is use case 1, Sequence 2 is use case 2, Sequence 3 is use case 3, and Sequence 4 covers use cases 5 to 7. Use case 4 (return) is one transition and use case 8 (consumer read) is one call; both are described in the table only. Paths are relative to the service context path /api-bs-hw-bss-datasetup; every endpoint sits under /v1/setup (8.2).

| # | Use Case | Detailed Description | Sequence Diagram |
|---|---|---|---|
| 1 | Create request and load (Phase 01) | 1. The UI calls POST /v1/setup. The API checks that the renewal window is open and inserts the request as PENDING; the unique open_key stops a second open request for the same exchange, quarter and plan year.<br>2. The scheduler, every 5 minutes, takes the ShedLock lock, picks the oldest PENDING request and sets it to IN_PROGRESS.<br>3. The API calls the BPL Plan API for the exchange and quarter.<br>4. It validates the whole response: schema, required fields and duplicates.<br>5. It computes the SHA-256 of the response and notes the time of the pull.<br>6. In one transaction it stores the response exactly as received with its SHA-256 in bpl_snapshot, inserts new benefit types, classifies the plans (8.1.3), inserts NEW plans with their child rows, inserts name rows for renamed plans, writes going-away proposals and suggests carriers. A load that fails leaves no snapshot behind [D-39].<br>7. It sets the status to MAPPING and the phase to P02, then releases the lock.<br>If any step fails: everything rolls back, the request becomes FAILED with the cause (a load failure [E1]), the lock is released and a setup failed log record is written, which raises an alert. | Sequence 1 |
| 2 | Complete a phase | 1. The UI calls POST /v1/setup/{setupId}/transitions with event COMPLETE_PHASE and the phase.<br>2. The API checks the phase order and the setup status.<br>3. The validation engine runs the phase checks.<br>4. If a blocking check fails, the API returns 422 with the check results; the phase stays open and each failure links to the record to fix [E2].<br>5. If all checks pass, the API records a PHASE audit entry and advances current_phase and status. For P04 it runs the full validation and, if clean, sets AWAITING_APPROVAL. | Sequence 2 |
| 3 | Approve and activate | 1. The UI calls POST /v1/setup/{setupId}/transitions with event APPROVE.<br>2. The API checks the role and that the approver is not the creator, then re-reads the BPL hash; if BPL changed, it returns 409.<br>3. It stores approved_by, approved_at and the fingerprint, and sets ACTIVATING.<br>4. The scheduler takes the lock and recomputes the fingerprint; a mismatch is an activation failure [E4].<br>5. In one transaction it end-dates CONFIRMED going-away plans to the last day of the current plan year, syncs the names of renamed plans and sets activated_at.<br>6. It releases the lock and writes a setup activated log record. Consumers see the new plans at once, because they read the active-plan view.<br>7. It runs reconciliation and stores it as a validation run, sets COMPLETED and writes a setup completed log record.<br>If step 5 fails: everything rolls back and the setup becomes FAILED (an activation failure [E4]). | Sequence 3 |
| 4 | Return | 1. The UI calls POST /v1/setup/{setupId}/transitions with event RETURN, a reason and the target phase.<br>2. The API sets the status to RETURNED and current_phase to the target phase.<br>3. Editing is enabled again. | Table only |
| 5 | Retry | 1. An Admin calls POST /v1/setup/{setupId}/transitions with event RETRY.<br>2. The API looks at which step failed and continues as below.<br>After a load failure [E1]: the API deletes the plans tagged with the request and their child rows and sets PENDING, so the scheduler loads it again.<br>After an activation failure [E4]: the API sets ACTIVATING and the scheduler re-runs use case 3 from step 4. | Sequence 4 |
| 6 | Cancel | 1. An Admin calls POST /v1/setup/{setupId}/transitions with event CANCEL. It is refused while the setup is ACTIVATING or COMPLETED.<br>2. In one transaction the API deletes the plans tagged with the setup and their name, region and base-mapping rows effective the plan-year start date, deletes the rename name rows effective that date, and sets CANCELLED.<br>3. It builds the cancel report from audit_log: every configuration change made under this setup_request_id. | Sequence 4 |
| 7 | Delta re-pull | 1. An Admin calls POST /v1/setup/{setupId}/transitions with event RE_PULL.<br>2. The API takes the lock and reads BPL again.<br>3. It compares the response with the stored snapshot (8.1.6) and applies the differences in one transaction.<br>4. In the same transaction it stores the new response as a new bpl_snapshot row, sets MAPPING with phase P03 and releases the lock. | Sequence 4 |
| 8 | Transactional service reads plans | 1. The BSS transactional service, with a service account, calls GET /v1/setup/plans?quarter=&asOf= and receives pages of up to 1,000 plans. Filters by state, region and bundle are planned (19.4).<br>2. The API checks that the caller holds bss-setup:active-plans:read and uses the date form; the live-quarter form (exchange and planYear) is for screens only, otherwise 403.<br>3. The API reads only the active-plan view.<br>4. It returns one page of plans with their regions and base plan.<br>Still open: how the transactional service gets the employee's state or region and the client's bundle (a company object from a read facade, or request parameters) is decided when the api-bss APIs are migrated [OI-35]. | Table only |

### 7.2.2 DCP - Strangle

| System | Component | Strangle Process |
|---|---|---|
| PEO | Setup generator (workbooks → SQL/Liquibase) and validation SQL scripts | Retired after the first full setup cycle runs on DCP with clean reconciliation. |
| PEO | api-bss Setup APIs | Each migrated to api-bs-hw-bss-datasetup; run side by side; callers move once a side-by-side comparison shows no unexplained difference; then the legacy endpoint is retired. No Setup function reads PeopleSoft tables directly. [FR-37] |
| PeopleSoft | Direct setup table reads | Replaced by the BSS setup schema and, where still needed, the read facade with named owner and retirement date. |

# 8. Data Model

## 8.1 Data model and processing logic

### 8.1.1 Schema

The service runs on the existing setup schema (v29). Liquibase applies it as four change logs: the base setup tables, the workflow additions, the ShedLock table and the validation tables. Every dated table has an effective date and an end date (open end 9999-12-31) and follows the change rule of 8.1.5. The proposed v4 data model (db/BSS Master Setup v4.dbml) gives every table a numeric id and numeric foreign keys and renames some tables; it waits for confirmation, and this section changes when it is approved [OI-34].

Tables

| Table | What it holds |
|---|---|
| cohort, cohort_plan_year | One open-enrollment quarter (for example Q1) and the dates of each of its plan years. Plans, windows and setups belong to a quarter. |
| bundle, cohort_bundle | Everything offered is a bundle (an exchange such as TN-III is a full-exchange bundle); cohort_bundle offers a bundle in a quarter under one rule set. |
| offering_rule_set, offering_rule_flag, offering_rule_config | The rule sets of a quarter with their yes/no flags and their values. |
| carrier_rule, carrier_rule_primary | Carrier rules of a rule set per offering carrier and benefit type, and the primary carrier rule a rule points to. |
| bundle_plan, bundle_life_disability_default_plan | The base plans a bundle offers, and its default life or disability plan per benefit type. |
| disability_option, disability_option_plan, bundle_disability_option | Disability options, their plans, and the options each bundle offers. |
| naics_default_bundle | The NAICS codes whose default is a given bundle in a quarter. |
| benefit_supplement_excess_option, benefit_supplement_voluntary_plan_type | Supplements of a rule set: excess options and voluntary plan types. |
| offering_benefit_plan | A plan in a quarter, keyed by plan code and quarter. The setup adds setup_request_id: the setup that created the plan (columns below). |
| offering_benefit_plan_name, offering_benefit_plan_regions, offering_base_benefit_plan_mapping | Every name of a plan with its date; its regions; the base plan it belongs to. |
| offering_carrier, offering_carrier_name, offering_carrier_availability | Offering carriers, their name history, and where each is available by state, county and ZIP code (columns below). |
| benefit_type | Benefit types such as MED, DEN, VIS, LIFE. The setup adds mapped_benefit_type_code: the BSS type a BPL type maps to when they differ [BR-08]. |
| renewal_window, setup_request | Added for the setup: the windows in which setups may be created, and the setups themselves (columns below). |
| bpl_snapshot | Added for the setup: the BPL response of every load and re-pull, stored exactly as received with its SHA-256 and the time of the pull, in the same transaction as the load. Insert-only; the latest row is the current snapshot [D-39]. |
| audit_log | Added for the setup: every change made through the service (columns below). |
| validation_rule, validation_run, validation_result | Added for the setup: the rule library, its runs and their results (columns below). |
| v_offering_benefit_plan_active | View: plans with no setup_request_id, or whose setup has been activated. The only plan source for consumers. |
| shedlock | The scheduler lock (library-managed) [OI-28]. |

These JSON shapes are used: an element of setup_request.going_away_plans, and one check result as reports and stored runs return it (validation_result keeps each check of a run, including expected and actual). source is MISSING_FROM_BPL or MANUAL; decision is PENDING, CONFIRMED or KEPT; result is PASS, FAIL, WARN or NOT_RUN; rows are capped at 500.

| going_away_plans element<br>{<br>"planCode": "KP-2105",<br>"source": "MISSING_FROM_BPL",<br>"decision": "PENDING",<br>"reason": null,<br>"decidedBy": null,<br>"decidedAt": null<br>}<br>Check result (one check of a validation run)<br>{<br>"checkId": "PLN-01",<br>"severity": "BLOCKING",<br>"result": "FAIL",<br>"expected": "0",<br>"actual": "2",<br>"rows": [ { "planCode": "KP-2201" }, { "planCode": "KP-2202" } ],<br>"rowCount": 2,<br>"runAt": "2026-11-10T09:12:44"<br>} |
|---|

Columns of the main tables

The columns of the tables the design depends on, as built. Every table also has created_by, created_at, updated_by and updated_at, which are not repeated. “Required” means the column cannot be empty; a link to another table is shown as “→ table”.

renewal_window

The period in which setups for an exchange, quarter and plan year may be created [FR-01]. Unique: (exchange_code, open_enrollment_quarter, plan_year).

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| exchange_code | varchar(10) | Yes | The exchange, for example TN-III. |
| open_enrollment_quarter | varchar(8) | Yes | The quarter, for example Q1. |
| plan_year | smallint | Yes | The plan year, for example 2027. |
| open_date | date | Yes | First day a setup can be created. |
| close_date | date | Yes | Last day a setup can be created; not before open_date and at most three months after it (checked by the service). |

setup_request

One setup: one exchange, quarter and plan year moving through the six phases. Unique: (open_key).

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| exchange_code | varchar(10) | Yes | The exchange, for example TN-III. |
| open_enrollment_quarter | varchar(8) | Yes | The quarter, for example Q1. |
| plan_year | smallint | Yes | The plan year, for example 2027. |
| plan_year_start_date | date | Yes | The first day of the new plan year; new rows take effect on it. |
| plan_year_end_date | date | Yes | The last day of the new plan year. |
| status | varchar(20) | Yes | Workflow status (8.1.2): PENDING, IN_PROGRESS, MAPPING, CONFIGURING, AWAITING_APPROVAL, ACTIVATING, COMPLETED, RETURNED, FAILED or CANCELLED. Default PENDING. |
| current_phase | varchar(3) | Yes | The phase being worked on, P01 to P06. Default P01. |
| status_reason | varchar(1000) | No | Why the setup is RETURNED or FAILED, shown on the setup page; the audit log keeps every earlier reason. Replaces the return reason and failure cause [D-40]. |
| going_away_plans | json | No | Plans that will not continue, with their decisions (shape above). |
| load_summary | json | No | What the BPL load produced: each plan’s classification (NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY), carrier suggestions, renames, new benefit types, unmapped BPL carriers, unresolved plans and issues. |
| approved_by | varchar(25) | No | Who approved the setup; not its creator. |
| approved_at | datetime | No | When it was approved. |
| approved_fingerprint | char(64) | No | Fingerprint stored at approval and checked again right before activation (8.1.6). |
| activated_at | datetime | No | When activation committed; from then on its plans are in the active-plan view. |
| completed_at | datetime | No | When the setup was completed. |
| open_key | varchar(40) (generated) | No | Exchange, quarter and plan year unless CANCELLED; unique, so a scope has one open setup. |

offering_benefit_plan

A plan offered in one quarter. Key: plan code and quarter.

| Column | Type | Required | Meaning |
|---|---|---|---|
| offering_benefit_plan_code | varchar(24) | Yes | Part of the key. The plan code sent by BPL. |
| open_enrollment_quarter | varchar(8) | Yes | Part of the key. The quarter, for example Q1. |
| effective_date | date | Yes | First day the row applies (8.1.5). |
| end_date | date | Yes | Last day the row applies; 9999-12-31 while open (8.1.5). |
| name | varchar(255) | Yes | The latest name; every name with its date is in offering_benefit_plan_name. |
| benefit_type_code | varchar(10) | No | Benefit type, for example MED. → benefit_type. |
| associated_offering_benefit_plan_code | varchar(24) | No | The dependent or HSA partner plan in the same quarter. → offering_benefit_plan (with open_enrollment_quarter). |
| offering_carrier_id | bigint | No | The offering carrier; empty until one is assigned in the setup. → offering_carrier. |
| situs | varchar(8) | No | The situs state of the plan. |
| plan_category_code | varchar(10) | No | Plan category, for example HMO, PPO, EPO, HSA. |
| is_widely_available | boolean | No | Offered widely, not only in some regions. |
| is_bundle_exclusive | boolean | No | Offered only through a bundle. |

offering_carrier

A carrier as BSS offers it. The id is the legacy portfolio id.

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key: the legacy portfolio id; new carriers get ids above the highest legacy id. |
| name | varchar(255) | Yes | The latest name; every name with its date is in offering_carrier_name. |
| bpl_carrier | varchar(255) | Yes | The company-level carrier name in BPL; used to suggest a carrier for a new plan (8.1.4). |
| excl_med_plan | varchar(4) | No | Legacy flag for excluded medical plans, carried over unchanged. |

audit_log

Every change made through the service. Rows are only inserted, never changed.

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| setup_request_id | bigint | No | The setup the change was made under; empty for changes outside a setup. → setup_request. |
| entity_table | varchar(64) | Yes | The table changed. |
| entity_key | varchar(255) | Yes | The key of the changed row. |
| action | varchar(12) | Yes | CREATE, UPDATE, DELETE, STATUS, PHASE or UPLOAD. |
| old_value | json | No | The row before the change. |
| new_value | json | No | The row after the change. |
| actor | varchar(25) | Yes | Who made the change. |
| actor_role | varchar(20) | Yes | The role they acted in. |
| acted_at | datetime | Yes | When. |

validation_rule

The rule library: one row per version of a rule. Unique: (rule_id, version).

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| rule_id | varchar(10) | Yes | Rule ID, for example PLN-01; unique with version. |
| version | int | Yes | Version; an approved version is never edited. |
| area | varchar(20) | Yes | The area of the setup the rule checks. |
| title | varchar(255) | Yes | What the rule checks, in words. |
| fix_hint | varchar(500) | No | How to fix a failure. |
| severity | varchar(10) | Yes | BLOCKING, WARNING or INFO. |
| stages | varchar(80) | Yes | The stages it runs in: LOAD, P02 to P06, NIGHTLY. |
| kind | varchar(10) | Yes | SQL or BUILT_IN. |
| sql_text | text | No | The read-only SQL for an SQL rule; it returns the offending rows. |
| owner | varchar(60) | No | The team that owns the rule. |
| status | varchar(10) | Yes | DRAFT, APPROVED or RETIRED. |
| approved_by | varchar(25) | No | The approver; not the author. |
| approved_at | datetime | No | When it was approved. |

validation_run

One run of the validation rules.

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| setup_request_id | bigint | No | The setup checked; empty for the nightly run. → setup_request. |
| trigger_type | varchar(12) | Yes | LOAD, PHASE, MANUAL, FULL, ACTIVATION or NIGHTLY. |
| stage | varchar(8) | Yes | The stage the rules were picked for: LOAD, P02 to P06 or NIGHTLY. |
| area | varchar(20) | No | Only rules of this area, when given. |
| started_by | varchar(25) | Yes | Who or what started the run. |
| started_at | datetime | Yes | Start time. |
| finished_at | datetime | No | End time. |
| outcome | varchar(8) | No | PASS, WARN (warnings only) or FAIL (a blocking failure). |
| blocking_failures | int | Yes | Number of blocking failures. Default 0. |
| warnings | int | Yes | Number of warnings. Default 0. |
| passed | int | Yes | Number of rules that passed. Default 0. |

validation_result

The result of one rule in one run.

| Column | Type | Required | Meaning |
|---|---|---|---|
| id | bigint | Yes | Key, generated. |
| run_id | bigint | Yes | The run. → validation_run. |
| rule_id | varchar(10) | Yes | The rule ID. |
| rule_version | int | Yes | The exact version that ran. |
| severity | varchar(10) | Yes | Severity at the time of the run. |
| result | varchar(8) | Yes | PASS, FAIL, WARN, NOT_RUN or ERROR. |
| row_count | int | Yes | Number of offending rows. Default 0. |
| sample_rows | json | No | Up to 500 offending rows. |
| expected | varchar(1000) | No | What the check expected, as a JSON value, for example "<= 10%". |
| actual | varchar(1000) | No | What the check found, as a JSON value, for example "7.1%". With expected, a stored run is a complete report [D-40]. |
| message | varchar(1000) | No | Error text when the rule could not run. |
| duration_ms | int | No | How long the rule took. |

### 8.1.2 Request state machine

| From | Event | To | Guard / effect |
|---|---|---|---|
| — | create | PENDING | Window open; open_key free; current_phase P01 |
| PENDING | scheduler pick-up | IN_PROGRESS | Lock acquired |
| IN_PROGRESS | load ok / load failed | MAPPING / FAILED | P02 / load failure [E1], lock released |
| MAPPING | complete P02 / P03 | MAPPING / CONFIGURING | Phase checks pass |
| CONFIGURING | complete P04 | AWAITING_APPROVAL | P02–P04 checks and full validation pass |
| AWAITING_APPROVAL | approve / return | ACTIVATING / RETURNED | Approver ≠ creator, BPL unchanged, fingerprint stored / reason and target |
| RETURNED | complete target phase | MAPPING or CONFIGURING | Continue from target |
| ACTIVATING | activation ok → reconciliation stored / activation failed | COMPLETED / FAILED | activated_at set / activation failure [E4] |
| FAILED | retry | PENDING (after a load failure [E1]) or ACTIVATING (after an activation failure [E4]) | Admin |
| Any but ACTIVATING, COMPLETED | cancel | CANCELLED | Admin; open_key freed |
| MAPPING, CONFIGURING, RETURNED, AWAITING_APPROVAL | re-pull | MAPPING (P03) | Admin; lock held during diff |

Any other transition returns 409. Writes to a request’s plans, going-away list and its cohort’s configuration return 423 while AWAITING_APPROVAL or ACTIVATING.

### 8.1.3 Classification [BR-05]

- The current plans are the plans of the setup’s quarter with end_date 9999-12-31 that are visible in the active view.

- For each BPL plan: no row for its plan ID in the quarter → NEW; a current plan with the same name → CONTINUING; a current plan with a different name → CONTINUING_RENAMED; a row exists but has ended → issue RETURNING_PLAN, because a plan may not come back under an ID that went away [BPL-06].

- For each current plan that BPL no longer sends → going_away_plans entry {MISSING_FROM_BPL, PENDING}.

- NEW: insert plan (effective the plan-year start date, end 9999-12-31, setup_request_id, benefit_type_code = COALESCE(mapped, code)), one name row, region rows and one base-mapping row, all effective the plan-year start date. RENAMED: insert one name row effective the plan-year start date. CONTINUING: no write.

- For each CONTINUING or CONTINUING_RENAMED plan whose BPL carrier differs from the bpl_carrier of its current offering carrier → issue CARRIER_CHANGED, a warning that a continuing plan's BPL attributes differ from BSS [BPL-05]; the plan keeps its offering carrier, because carrier changes of continuing plans are only reported for now, not applied [BR-15, OI-19]. The plan list returns the old BPL carrier as previousBplCarrier.

### 8.1.4 Carrier suggestion [BR-09]

For each NEW plan, first match wins: OTHER_QUARTER (a plan with the same benefit type and name, trimmed and ignoring case, exists in another quarter of the same exchange; the same plan in another quarter is always found by benefit type and name, never by plan code [BR-14]) → SINGLE_MAPPING (exactly one offering_carrier with bpl_carrier = BPL carrier) → AVAILABILITY_STATE (exactly one of those has offering_carrier_availability in the plan situs state) → UNRESOLVED (carrier NULL). Source is written to the plan’s CREATE audit entry. Re-run for UNRESOLVED plans after a carrier mapping changes.

### 8.1.5 Effective-dated change rule [BR-03]

New plans, names and configuration start on the plan-year start date; anything that stops ends on the last day of the current plan year [BR-02]. Rows from earlier years that have not ended simply continue. The rule is implemented once in a shared repository layer for all effective-dated tables: add → insert (the plan-year start date, 9999-12-31); end → end_date = the last day of the current plan year; change a row with effective_date < the plan-year start date → end it on the last day of the current plan year and insert the changed copy from the plan-year start date; change or delete a row with effective_date = the plan-year start date → in place. Rows effective before the plan-year start date are never deleted. Optimistic locking: a Phase 04 configuration change that sends the row’s updatedAt is refused with 409 stale-update when the row changed since it was read; the same check for the other writes is planned (19.4).

### 8.1.6 Fingerprint and re-pull

- Fingerprint: SHA-256 over everything activation depends on, plus the setup’s going-away decisions. It is stored at approval and computed again right before activation; a difference means the setup changed after approval and is an activation failure [E4].

- Re-pull diff: new BPL plan → NEW load; NEW plan missing → delete with children; CONTINUING missing → MISSING_FROM_BPL proposal; name change → rename handling; other attribute changes → a warning that a continuing plan's BPL attributes differ from BSS [BPL-05].

### 8.1.7 Validation engine and rule library [FR-40 to FR-42]

- Rules as data: each rule of the validation rule catalogue is a row in validation_rule. SQL rules return the offending rows; no rows = PASS. BUILT_IN rules are code for what SQL cannot do: checks of the BPL response itself (right exchange and quarter, unique plan IDs, required fields) [BPL-01 to BPL-03], the year-over-year and quarter comparisons [CMP-01 to CMP-08], and the plan-to-employee comparison through the PeopleSoft facade [CMP-07].

- Parameters: every rule is written once with named parameters bound by the engine: :id (the setup), :exchange, :q (its quarter), :prev_q (the most recent quarter: the quarter of the same exchange that started most recently before the setup’s quarter), :other_q (the other OE quarters of the exchange, used to check that the same plan in those quarters, found by benefit type and name, has the same carrier and situs [PLN-03]), :cohort, :s (the plan-year start date), :s1 (the day before it, the last day of the current plan year), :prior_s (the plan-year start date a year earlier), :pyend (the last day of the new plan year), :confirmed (the confirmed going-away plan codes) and :renamed (the renamed plan codes). No literal dates, quarters or IDs in rule SQL.

- Execution: a separate read-only datasource (SELECT-only database user); statement timeout 30 s per rule; row cap 500 stored with the full count; a rule that errors or times out records ERROR and counts as blocking for gates.

- Triggers: end of load / re-pull (BPL rules and the year-over-year plan comparison [CMP-01]), phase complete (rules tagged with that phase; completing Phase 03 also runs the Phase 02 rules, and completing Phase 04 the Phase 02 and 03 rules; the same selection answers GET /v1/setup/validation/checks?setupId=&phase=, which the screens run before completion), manual run (all or one area, read only), full validation when Phase 04 is completed, and again when a failed activation is retried after the data changed (all rules and comparisons; stored as the approval evidence), activation (the REC rules and the plan comparisons; stored as the reconciliation), nightly at 02:00 business time across all quarters (ShedLock bss-validation-nightly).

- Lifecycle: DRAFT → test-run against a chosen setup (results not stored on the setup) → APPROVED by a second Admin → RETIRED. Changing a rule creates a new version; each result records the version it ran, so old runs stay reproducible.

- Gates: completing a phase runs its checks at that moment, and completing Phase 04 also runs the full validation; any BLOCKING FAIL or ERROR keeps the phase open (422 with the failed rules). Approval does not run the rules again: it checks that BPL is unchanged and stores the fingerprint (8.1.6).

- Monitoring: metric bss_setup_validation_failures{rule,severity}; a new nightly BLOCKING failure raises an alert to the support channel.

### 8.1.8 Comparison engine [FR-43 to FR-45]

Built: the year-over-year plan comparison [CMP-01], the quarter comparison [CMP-02] and rule value changes [CMP-04], as built-in rules of the validation engine (8.1.7). Comparison reads two as-of views of the same effective-dated tables. Before activation the “new” side is projected: plans active on the plan-year start date + plans tagged to the setup − CONFIRMED going-away plans, with renamed plans’ names effective the plan-year start date. After activation both sides are read directly. The rest of the comparison engine is planned (19.4); until it is built, those checks report NOT_RUN.

- Quarter comparison [CMP-02]: this quarter is compared with the most recent quarter of the same exchange, the quarter that started most recently before it: Q1 with Q4 of the previous plan year, Q2 with Q1, Q3 with Q2, Q4 with Q3, and SY with SM; not run for SM or for exchanges with one quarter. Plans are matched by benefit type + plan name (trimmed, ignoring case), because each quarter has its own plan codes [BR-13, BR-14].

## 8.2 API Endpoint Request/Response Signatures

Base path /api-bs-hw-bss-datasetup/v1/setup. Every endpoint is grouped by screen category under this base path, for example /v1/setup/carrier, /v1/setup/plan-mapping or /v1/setup/bundle; the paths are defined once per category in the API's URLConstants class. OpenAPI 3.1 (docs/api/openapi-current.yaml, generated from the running service); JSON; RFC 7807 errors; list endpoints take page, size, sort; configuration reads take setupId (every row on every date, with its status) or exchange, quarter and planYear (what is in effect on the plan year’s first day); only carrier availability and plans take asOf. Roles: Admin, CDM, Business and Viewer, with the permissions in 14.4. Conventions: setup screens and every write take the setup as the query parameter setupId; read-only screens take exchange + quarter + planYear for a LIVE quarter (otherwise 404, because plans of a setup in progress are offered to no one until it is activated [BR-06]); each category returns its own typed response, with no include= parameter; an unknown filter value returns 400; field changes are PATCH on the resource, whole sets are PUT; workflow state changes go through one transitions endpoint.

| # | Endpoint Path | HTTP Verb | Endpoint Description | Validation / behaviour |
|---|---|---|---|---|
| 1 | /v1/setup/windows /v1/setup/windows/{windowId} | GET, POST, PATCH | Renewal windows | Admin only for writes; at most three months from open to close; 400 field errors; 409 duplicate |
| 2 | /v1/setup /v1/setup/{setupId} /{setupId}/load-summary /{setupId}/phase-history | GET, POST | Setups: list and create; one setup; what the BPL load produced; phase and status changes | Create needs an open renewal window; 409 when a setup already exists for the exchange, quarter and plan year |
| 3 | /v1/setup/{setupId}/transitions | POST | Workflow events: COMPLETE_PHASE, APPROVE, RETURN, RETRY, CANCEL, RE_PULL, RESOLVE_ISSUE | Guards per 8.1.2; permission per event (14.4); 409 transition not allowed, 422 failed checks, 423 locked; APPROVE answers 202 |
| 4 | /v1/setup/reports/{type} | GET | Reports of a setup by type: preview, validation, reconciliation or cancellation (setupId) [D-37] | preview runs the rule engine; validation and reconciliation return the latest stored full-validation or activation run, 404 until one exists; cancellation is built from the audit log |
| 5 | /v1/setup/plan-mapping /v1/setup/plan-mapping/{planCode} /v1/setup/plan-mapping/base-plans/import | GET, PATCH, POST | Phase 03 plans of a setup as one resource: one paged list of every plan with its classification (NEW, CONTINUING, RENAMED, GOING_AWAY) and the counts for the tiles, filtered by classification, withoutCarrier, decision and search; one plan; a change to one plan; the same change for many plans; base plans from CSV [D-36] | The fields of a change must fit the plan's classification: a new plan takes carrier, name, category, flags, associated plan, regions and base plan; a continuing plan a new name or an end by hand; a going-away plan a decision. The carrier must be mapped to the plan's BPL carrier; changes of many plans are all or nothing; plan ID, quarter and dates are read only |
| 6 | Going-away actions: PATCH /v1/setup/plan-mapping/{planCode} or PATCH /v1/setup/plan-mapping with goingAway {action, reason} | PATCH | END ends a continuing plan by hand; CONFIRM, KEEP and RESET decide a going-away plan; REMOVE takes a plan ended by hand off the list | Reason required for END and KEEP; requests for many plans are all or nothing; a plan BPL stopped sending cannot be removed, only decided; confirmed plans end on the last day of the current plan year |
| 7 | /v1/setup/benefit-types /benefit-types/{code}/mapping | GET, POST, PUT | Benefit types; map a new BPL type to a BSS type | The target exists and is not itself mapped; create needs setupId; code is 2–10 capital letters or digits |
| 8 | /v1/setup/carrier /carrier/{carrierId} /carrier/{carrierId}/availability /availability/{rowId} /carrier/availability/import | GET, POST, PATCH, DELETE | Offering carriers with their name history and plan count; ZIP availability one row at a time or by CSV | Unique name; ZIP 5 or 9 digits; a carrier can be removed only when nothing refers to it (409 carrier-in-use) |
| 9 | /v1/setup/carrier-mapping | GET | Each BPL carrier of the setup with its new plans and offering carriers | — |
| 10 | /v1/setup/cohort /v1/setup/rules (rule-sets, entries, carrier-rules, primary-carriers) /v1/setup/bundle (plans, quarters, naics-codes, disability-options, default-plans) /v1/setup/life-disability/options (plans) /v1/setup/supplements | GET, POST, PATCH, PUT, DELETE | Phase 04 plan-year configuration in six categories. A rule set's flags and configs are entries told apart by kind (FLAG, CONFIG); supplements are one resource told apart by type (EXCESS, VOLUNTARY) [D-37]. Reads with setupId return every row on every date with its status (ACTIVE, FUTURE, EXPIRED); reads with exchange, quarter and planYear return what is in effect on the plan year's first day. Whole sets (primary carriers, NAICS codes, a bundle's disability options and default plans) are PUT | Change rule 8.1.5; field and reference rules of each table, for example unique bundle names and one default plan per bundle and benefit type |
| 11 | /v1/setup/audit | GET | History of every change | Filters: setupId, table, key, actor, action; paged, newest first |
| 12 | /v1/setup/validation/checks /v1/setup/validation/runs | GET, POST | Run a phase's checks now (setupId and phase; not stored); list stored runs; start a manual run {stage, area?} | Read only; 409 while loading or activating; the Benefit types and carriers and Plan mapping screens run the checks to keep “Complete” unavailable while a blocking check fails |
| 13 | /v1/setup/validation/runs/{runId} | GET | One run with its results and offending rows | Rows capped at 500 per rule |
| 14 | Comparison lines (year over year and quarter): planned, not built yet | GET | Comparison lines | Paged; CSV export |
| 15 | /v1/setup/validation-rules /validation-rules/{ruleId} /validation-rules/test-runs | GET, POST, PATCH | Rule library: add a rule, change it (new draft version), approve or retire it, test-run a rule against a setup | Admin; the approver is not the author; SQL is checked and run read-only before it is saved |
| 16 | /v1/setup/offering | GET | Home-page offering overview: one tile per exchange and OE quarter with status LIVE, IN_SETUP or NOT_SET_UP, plan-year dates, counts of plans, carriers, bundles and rules, and the setup that activated it; plus the available years and the default year [FR-46] | All roles; counts only from the active-plan view and activated configuration; a quarter in setup shows nothing of that setup [BR-06] |
| 17 | /v1/setup/plans /v1/setup/plans/{planCode} | GET | Plans of a quarter: with exchange and planYear the live quarter for the read-only Plans screen; with asOf the active plans on that date for downstream services, including the BSS transactional service (use case 8) [D-37] | Service accounts may use only the asOf form; the two forms cannot be combined; up to 1,000 plans per page; filters by state, region and bundle are planned |

## 8.3 Setup Log Records

There is no event bus in this release. The service writes three structured log records, one JSON line each, which OpenSearch indexes; monitoring raises an alert on every setup failed record. If a consumer later has to react to activation, the same records can be published as MSK events without changing their content. [D-38, OI-37]

| Record | Log name | Content |
|---|---|---|
| Setup activated | hw-bss-setup-activated | Envelope: requestIdentifier (random UUID), producer HW, owner BSS Data Setup, timeStamp, contentType application/json, contentVersion v1, subject setup, verb Activated. Payload: { setupRequestId, exchange, openEnrollmentQuarter, planYear, planYearStartDate, plansActivated, plansEnded, plansRenamed } |
| Setup completed | hw-bss-setup-completed | Same envelope, verb Completed. Payload: { setupRequestId, exchange, openEnrollmentQuarter, planYear, planYearStartDate, reconciliationPassed } |
| Setup failed | hw-bss-setup-failed | Same envelope, verb Failed. Payload: { setupRequestId, exception: E1 (load failed) or E4 (activation failed), cause }; the envelope timeStamp is the time of the failure |

## 8.4 Request/Response Examples

Representative contracts with the service's JSON names; 8.2 says where the full contract is. Each shows the request, then each response with its status; “…” marks fields left out.

### Create a setup

| Request: POST /api-bs-hw-bss-datasetup/v1/setup<br>{<br>"exchange": "TN-III",<br>"quarter": "Q1",<br>"planYear": 2027,<br>"planYearStart": "2027-01-01"<br>}<br>Response: 201 Created<br>{<br>"id": 1042,<br>"exchange": "TN-III",<br>"quarter": "Q1",<br>"planYear": 2027,<br>"planYearStart": "2027-01-01",<br>"planYearEnd": "2027-12-31",<br>"status": "PENDING",<br>"currentPhase": "P01",<br>"createdBy": "jdoe",<br>"createdAt": "2026-11-02T14:05:11"<br>}<br>Response: 409 Conflict (application/problem+json)<br>{<br>"type": "urn:bss-setup:error:scope-already-open",<br>"title": "A setup already exists for this scope",<br>"status": 409,<br>"detail": "Setup 1041 is AWAITING_APPROVAL",<br>"instance": "/api-bs-hw-bss-datasetup/v1/setup"<br>} |
|---|

### Complete a phase

| Request: POST /api-bs-hw-bss-datasetup/v1/setup/1042/transitions<br>{<br>"event": "COMPLETE_PHASE",<br>"phase": "P03"<br>}<br>Response: 200 OK<br>{<br>"id": 1042,<br>"exchange": "TN-III",<br>"quarter": "Q1",<br>"planYear": 2027,<br>"status": "CONFIGURING",<br>"currentPhase": "P04",<br>…<br>}<br>Response: 422 Unprocessable Entity (application/problem+json)<br>{<br>"type": "urn:bss-setup:error:exit-checks-failed",<br>"title": "The phase cannot be completed",<br>"status": 422,<br>"checks": [<br>{<br>"checkId": "PLN-01",<br>"severity": "BLOCKING",<br>"result": "FAIL",<br>"rowCount": 2,<br>"rows": [<br>{ "planCode": "KP-2201" },<br>{ "planCode": "KP-2202" }<br>],<br>"fix": "Assign an offering carrier to each plan"<br>}<br>]<br>} |
|---|

### List a setup’s new plans that have no carrier yet

| Request: GET /api-bs-hw-bss-datasetup/v1/setup/plan-mapping<br>?setupId=1042&classification=NEW&withoutCarrier=true<br>Response: 200 OK<br>{<br>"content": [<br>{<br>"code": "KP-2201",<br>"name": "Kaiser HMO Gold 2027",<br>"classification": "NEW",<br>"status": "PENDING",<br>"benefitType": { "code": "MED", "name": "Medical" },<br>"situs": "CA",<br>"bplCarrier": "Kaiser Permanente",<br>"newPlan": {<br>"category": "HMO",<br>"carrierSource": "UNRESOLVED",<br>"regions": [ { "region": "CA" } ],<br>"basePlan": {<br>"code": "B-KPCA-HMO-G2000",<br>"description": "Kaiser CA HMO Gold 2000"<br>}<br>}<br>}<br>],<br>"page": { "number": 0, "size": 50, "totalElements": 2, "totalPages": 1 },<br>"counts": { … }<br>} |
|---|

### Approve

| Request: POST /api-bs-hw-bss-datasetup/v1/setup/1042/transitions<br>{<br>"event": "APPROVE"<br>}<br>Response: 202 Accepted<br>{<br>"id": 1042,<br>"status": "ACTIVATING",<br>"approvedBy": "mlee",<br>"approvedAt": "2026-11-12T16:02:09",<br>…<br>}<br>Response: 409 Conflict (application/problem+json)<br>{<br>"type": "urn:bss-setup:error:bpl-changed",<br>"title": "BPL data changed since the pull",<br>"status": 409,<br>"detail": "Run a delta re-pull before approving"<br>} |
|---|

### Log record: hw-bss-setup-activated

| Log line: event hw-bss-setup-activated<br>{<br>"requestIdentifier": "3f6c2a9e-8b1d-4c57-9e02-7d4b1a6f5c38",<br>"producer": "HW",<br>"owner": "BSS Data Setup",<br>"timeStamp": "2026-11-12T16:03:55Z",<br>"contentType": "application/json",<br>"contentVersion": "v1",<br>"subject": "setup",<br>"verb": "Activated",<br>"payload": {<br>"setupRequestId": 1042,<br>"exchange": "TN-III",<br>"openEnrollmentQuarter": "Q1",<br>"planYear": 2027,<br>"planYearStartDate": "2027-01-01",<br>"plansActivated": 40,<br>"plansEnded": 5,<br>"plansRenamed": 3<br>}<br>} |
|---|

## 8.5 Error Catalogue

All errors are RFC 7807 application/problem+json with type = urn:bss-setup:error:<code>. The UI shows title, and detail where present.

| Code | HTTP | Raised when | Message (title) |
|---|---|---|---|
| validation-failed | 400 | Field-level validation fails (dates, lengths, formats) | Some fields are not valid (details per field) |
| carrier-in-use | 409 | Removing an offering carrier that a plan, base plan mapping, availability row, carrier rule or bundle plan refers to | This carrier is in use and cannot be removed |
| duplicate | 409 | A record with the same unique key already exists (for example a renewal window or a bundle name) | This record already exists |
| reason-required | 400 | Keeping a going-away plan (KEEP), ending a plan by hand (END), returning or cancelling a setup without a reason | A reason is required |
| carrier-not-allowed | 400 | Offering carrier is not mapped to the plan’s BPL carrier | This carrier is not mapped to the plan’s BPL carrier |
| upload-rejected | 400 | Not a CSV, larger than 10 MB, or a required column is missing; a file over the limit is refused before any line is read | The file cannot be processed |
| forbidden | 403 | The role does not allow the action (section 14.4) | You do not have permission for this action |
| approver-is-creator | 403 | The user who created the setup tries to approve it | The creator of a setup cannot approve it |
| not-found | 404 | Unknown setup, plan or record | Not found |
| method-not-allowed | 405 | The HTTP method is not supported on the path | This method is not allowed on this path |
| window-not-open | 409 | Create outside the renewal window or with no window | The renewal window is not open |
| scope-already-open | 409 | A non-cancelled setup exists for the scope | A setup already exists for this scope |
| invalid-transition | 409 | Action not allowed in the current status (8.1.2) | This action is not allowed in status {status} |
| phase-out-of-order | 409 | A later phase is completed before the current one | Complete phase {current} first |
| bpl-changed | 409 | At approval, BPL answers differently from the latest pull (its SHA-256 differs from the stored snapshot) | BPL data changed since the pull |
| stale-update | 409 | Optimistic lock: the row changed since it was read | This record was changed by someone else — reload |
| exit-checks-failed | 422 | A blocking check fails on phase completion or full validation | Phase {phase} cannot be completed |
| edits-locked | 423 | Write to a setup that is AWAITING_APPROVAL or ACTIVATING | This setup is locked for review |
| bpl-unavailable | 503 | BPL cannot be read when an approval re-checks it or a re-pull reads it | BPL could not be read |

# 9. DCP Data Object/Service Dependencies

| # | Data Service Dependency | Data Service Endpoint | Exception Requested | Additional Comments |
|---|---|---|---|---|
| 1 | BPL | Plans, carriers, benefit types, regions, base plans by exchange and quarter | Not required | Endpoint and field contract still to be confirmed with BPL [OI-26] |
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
| Offering overview | — | Pick a plan year; one tile per exchange and quarter (Live, Setup in progress, Not set up) with counts; a Live tile opens Plans for that quarter [FR-46] |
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
| K8s deployments | UI and API containers |
| Secrets Manager | Secrets |
| AppDynamics, Sentry, OpenSearch | Logging/Monitoring |
| Stage, Support, Prod | Environments |

## 13.1 Database Schemas & Data Structures

See 8.1.1 and the Liquibase change logs; the proposed v4 data model is db/BSS Master Setup v4.dbml [OI-34]. The scheduler lock uses ShedLock (shedlock table, library-managed) unless a DCP standard lock is mandated.

| Operational metric | Estimate |
|---|---|
| Transactions per second | Low (< 5 TPS); bursts during a load |
| Records per load | About 3,000 plans plus children |
| Recovery Time Objective | Standard DCP Aurora |
| Recovery Point Objective | Standard DCP Aurora |
| Data retention | No retention policy yet: setups, previews, uploads and history are kept until one is set [OI-7] |

## 13.2 Microservice Container Orchestration Requirements

Standard DCP. API: 2 replicas (scheduler runs on one through the lock). UI: 2 replicas.

## 13.3 Queues and Topics

None. The service publishes no events and uses no queues in this release; setup activated, completed and failed are log records (8.3). [D-38]

## 13.4 Storage

No file storage in this release. The BPL response of every load and re-pull is kept in the database (bpl_snapshot: setup, time of the pull, SHA-256 and the payload as received; about 2 MB per pull), in the same transaction as the load, so it shares the backup, encryption and retention of the setup schema. Uploaded CSV files are processed line by line and recorded in the audit log; the files themselves are not kept. [D-39]

## 13.5 Configuration Properties

Externalised per environment (Spring configuration); changing a value needs no code change. Only the properties the build reads are listed; planned ones are in 19.4.

| Property | Default | Meaning |
|---|---|---|
| bss.setup.scheduler.poll-interval | PT5M | How often the scheduler looks for PENDING and ACTIVATING requests |
| bss.setup.scheduler.stale-threshold | PT24H | A load (IN_PROGRESS) longer than this becomes FAILED with a load failure [E1]; an ACTIVATING setup is picked up again on the next run |
| bss.setup.bpl.mock-fixture-location / bpl.mock-behaviour | classpath:mock-bpl/ / NORMAL | Local stand-in for BPL until its endpoint is confirmed; behaviour NORMAL, INVALID (duplicate plan ID) or UNAVAILABLE (HTTP 503) [OI-26] |
| bss.setup.checks.going-away-warn-percent | 10 | Warn when going-away plans exceed this share of the active plans [PLN-06, OI-33] |
| bss.setup.checks.plan-count-change-percent | 10 | Warn when the plan count changes by more than this share against the prior year [BPL-08, OI-33] |
| bss.setup.checks.statement-timeout | PT30S | Limit per rule query |
| bss.setup.checks.nightly-cron | 0 0 2 * * * | Nightly run across all quarters |
| bss.setup.checks.required-rule-keys | empty | Rule keys every rule set must have; empty means that check does not run [RUL-03] |
| bss.setup.checks.required-bundle-benefit-types | MED | Benefit types every bundle must offer |
| spring.servlet.multipart.max-file-size / max-request-size | 10MB / 11MB | Largest CSV upload; a bigger file is refused with upload-rejected (400) before any line is read [S4] |
| bss.setup.business-timezone | UTC | Timezone for renewal-window dates; still to be confirmed with the business [OI-27] |
| bss.setup.event-topic-prefix | hw-bss-setup | Name prefix of the setup log records (8.3) |

# 14. Security & Privacy

## 14.1 Security

| Security Team Questions | Product/Engineering Response |
|---|---|
| Are any credentials or passwords collected/displayed by this feature? | No |
| Are we saving new information from customers/vendors/partners? Does it include PII, PHI or other sensitive information? | No. Benefit plan setup data only; audit holds employee user IDs of setup users. |
| Does this feature change/expose banking information or payroll details? | No |
| Does this feature display sensitive information that should be restricted? | No; access by role: Admin, CDM, Business and Viewer (14.4). |
| Does this feature generate any output file or data blob that contains customer data? | No customer data; CSV result files contain setup data only. |
| Does this feature rely on services outside of DCP? | PeopleSoft read facade, used only for the plan-to-employee comparison [CMP-07]; if it is down, that comparison reports NOT_RUN and the setup continues. |
| Does this feature require a new console functionality for support? | No |
| Does this feature share or ingest customer data with/from a partner or vendor? | No |
| Will this feature be available on the mobile app? | No |
| Does this feature add new permission/admin privilege logic? | Yes: Admin, CDM, Business, Viewer roles in DCP AuthZ. Validation rule SQL is stored in the database but runs only through a SELECT-only user, after a second Admin approves it. |

## 14.2 Privacy

| Compliance | Description | Is Applicable? |
|---|---|---|
| N/A | No PII or PHI is saved (14.1). | Yes |
| SOC | Not applicable (14.1). | No |
| HIPAA | No PHI is saved or produced (14.1). | No |
| SOX | Not applicable: no financial reporting data. | No |
| Privacy (state laws) | Not applicable (14.1). | No |
| NACHA | Not applicable: no banking or payroll data (14.1). | No |

## 14.3 Legal/Compliance

Only TriNet-approved open-source libraries (ShedLock, Spring, Angular).

## 14.4 Roles and Permissions

Permissions are checked by DCP AuthZ on every endpoint; the “approver ≠ creator” rule is enforced in the service. Permission keys follow the DCP naming pattern and are to be confirmed with the platform team [OI-29].

| Permission key | Admin | CDM | Business | Viewer | Endpoints |
|---|---|---|---|---|---|
| bss-setup:window:write | ✓ |  |  |  | POST /v1/setup/windows PATCH /v1/setup/windows/{windowId} |
| bss-setup:request:create | ✓ | ✓ |  |  | POST /v1/setup |
| bss-setup:phase:edit | ✓ | ✓ | ✓ |  | Phase 02–04 writes and CSV imports |
| bss-setup:phase:complete | ✓ | ✓ | ✓ |  | POST /v1/setup/{setupId}/transitions (COMPLETE_PHASE) |
| bss-setup:request:approve |  | ✓ | ✓ |  | POST /v1/setup/{setupId}/transitions (APPROVE, RETURN) |
| bss-setup:request:admin | ✓ |  |  |  | POST /v1/setup/{setupId}/transitions (RETRY, CANCEL, RE_PULL) |
| bss-setup:validation:run | ✓ | ✓ | ✓ |  | POST /v1/setup/validation/runs |
| bss-setup:rule:write | ✓ |  |  |  | POST /v1/setup/validation-rules PATCH /v1/setup/validation-rules/{ruleId} POST /v1/setup/validation-rules/test-runs, PATCH status RETIRED |
| bss-setup:rule:approve | ✓ (not the author) |  |  |  | PATCH /v1/setup/validation-rules/{ruleId} status APPROVED |
| bss-setup:read | ✓ | ✓ | ✓ | ✓ | All GET endpoints |
| bss-setup:active-plans:read | service accounts |  |  |  | GET /v1/setup/plans?quarter=&asOf= |

# 15. Development Plan

## 15.1 Software Stack / DCP ADR Compliance

### 15.1.1 Software Stack

| Tier | Software | Component | New? |
|---|---|---|---|
| Web | Angular 20, Design system | ui-hw-bss-datasetup | No |
| API | Docker, Spring Boot 3.5, Corretto 17, REST, ShedLock | api-bs-hw-bss-datasetup | No |
| Database | Aurora MySQL, Liquibase | BSS setup schema | No |

### 15.1.2 DCP ADR Compliance

| Key DCP ADRs that impact the design | Impacted System Components |
|---|---|
| ADR - Bootstrap Microarchitecture; ADR - API Protocol; ADR - Build System | api-bs-hw-bss-datasetup |
| ADR - Database; Configuration Management; CDK Terraform | api-bs-hw-bss-datasetup, BSS setup schema |
| ADR - Authentication Service; Authorization Service | ui-hw-bss-datasetup, api-bs-hw-bss-datasetup |
| ADR - Monitoring | api-bs-hw-bss-datasetup, ui-hw-bss-datasetup |
| ADR - Design System | ui-hw-bss-datasetup |

## 15.2 Test & QA Plan

| Component | Test Approach |
|---|---|
| api-bs-hw-bss-datasetup | Every build (mvnw verify) runs the ArchUnit architecture rules, the BPL load tests and the Spotless format check. Unit and integration tests (classification, carrier suggestion, change rule, fingerprint, Testcontainers MySQL, BPL contract tests, rollback tests) are deferred for now. |
| ui-hw-bss-datasetup | End-to-end checks per phase with browser scripts; component tests are deferred for now. |
| Validation rules | Each rule ships with one dataset that makes it fail and one that makes it pass; the rule library runs against last year’s data in Stage before go-live and its results are reviewed with the business. |
| End to end | Every acceptance criterion of the PRD automated or scripted [AC-01 to AC-55]; BUV on one exchange and quarter in Stage with real BPL data; dual-run comparison with the legacy generator. |

## 15.3 Code Structure and Standards

The API uses layer packages under com.trinet.hw.bss.datasetup with one call chain: controller → service → DAO → repository.

controller — REST endpoints only: validate input, map DTOs, call one service interface. No business logic, no DAO or repository calls.

service, service/impl — every service is an interface with a *ServiceImpl that holds the business logic and the transactions. A service calls DAO interfaces, other service interfaces and clients; never a repository. service/support holds shared components (built-in rules, carrier suggestion, SQL guard).

dao, dao/impl — one DAO per aggregate (interface + *DaoImpl), the service’s only gateway to data: it combines repositories, applies effective dating and maps entities to and from models. No business decisions and no transactions of its own.

repository — all SQL (Spring Data interfaces and JDBC query classes), called only by DAOs. The one exception is the validation engine, which runs rule SQL through its read-only datasource.

entity, model, dto — database entities, shared enums and values, request and response records.

client, helper, util, exception, config, security, scheduler, event — BPL integration, helpers, errors, configuration, roles, scheduled jobs and setup log records.

The build enforces the chain with ArchUnit rules (controllers call only service interfaces; services never call repositories; repositories are called only from DAOs; @Transactional only on services; no field injection; classes in the package for their role; no upward dependencies; no package cycles) and the Spotless format check. Code follows SOLID, uses design patterns where they remove complexity, and chooses data structures and queries by their cost (no quadratic loops over large sets, no N+1 queries).

The team’s coding standards (coding-standards.md) apply to every change in the API and the UI.

# 16. Failure Mode Effects Analysis

| Process Step | Potential Failure | Potential Effect | SEV | Potential Cause | Probability | Current Controls | Improvements Required |
|---|---|---|---|---|---|---|---|
| BPL load | BPL unavailable or invalid | Setup cannot start | Medium | BPL outage, contract change | Low | Setup FAILED with the cause [E1]; Admin retry; alert | Contract tests with BPL once the field contract is confirmed [OI-26] |
| BPL load | Load fails mid-way | Partial data | High | DB error | Low | Single transaction rollback | No |
| Scheduler | Request stuck IN_PROGRESS / ACTIVATING | Setup blocked | Medium | Pod restart | Low | A load stuck for 24 h becomes FAILED [E1]; an ACTIVATING setup is picked up again on the next run; ShedLock expiry | No |
| Activation | Transaction fails | Plans not active | High | DB error, fingerprint mismatch | Low | Rollback; activation failure [E4]; Admin retry | No |
| Activation | A consumer keeps its own copy of plans | It shows last year’s plans after activation | Medium | The consumer caches plans | Low | Consumers read the active-plan view when they need plans; an event is added if a consumer confirms it caches [OI-37] | No |
| Consumers | Consumer reads base table, not view | Inactive plans visible | High | Consumer change | Medium | View-only access for consumers; code review | DB grants on view only |
| Validation | A rule is wrong, slow or fails | Bad data passes or a gate blocks | High | Rule SQL error, schema change | Medium | Second-Admin approval; test-run; 30 s timeout; ERROR counts as blocking | Pass/fail datasets per rule |
| Cancel | Delete fails | Orphan plans | Medium | DB error | Low | Single transaction; check that no name, region or base-mapping row is left without its plan [REC-05] | No |

# 17. AI Addendum

Not applicable. No AI/ML component.

# 18. Launch Plan

- 1 — Liquibase schema additions and historical migration; historical setups, bundles, carrier ZIPs, base mappings and configuration reconciled (counts, keys, relationships, sampled values) and the migration report signed off by the business [FR-38].

- 2 — Release API and UI to Stage; BUV with one exchange and quarter.

- 3 — Pilot in Prod on one exchange and quarter, with the legacy generator run in parallel and outputs compared.

- 4 — Rollout to all exchanges and quarters; strangle legacy Setup APIs one by one (7.2.2).

- 5 — Retire the generator, workbooks and validation scripts after a clean cycle.

# 19. Appendix

## 19.1 Technical open items and build defaults

| ID | Item | Build default |
|---|---|---|
| OI-8 | Polling interval, stale threshold, time limits | Poll 5 min; stale load 24 h; the load (30 min) and activation (5 min) limits are planned, not enforced yet |
| OI-14 | Legacy data anomalies in migration | Quarantine to an exception report and continue |
| OI-15 | Delta sync during transition or one-way cutover | One-way cutover through read facades |
| OI-17 | Migration tooling | Liquibase-managed jobs on the approved DCP pattern |
| OI-18 | Dual-run period for legacy Setup APIs | One full setup cycle with clean comparisons |
| OI-21 | Legacy 31 Dec 2099 end dates | Converted to 9999-12-31 during migration |
| OI-26 | BPL endpoint and field contract | Mapping layer isolated; contract tests |
| OI-28 | Scheduler lock mechanism | ShedLock on Aurora unless a DCP standard applies |
| OI-29 | DCP AuthZ permission keys | Keys in 14.4 until the platform team confirms naming |
| OI-34 | Move the service onto the v4 data model: numeric ids and foreign keys, benefit_plan across quarters, base plans, and the state and region tables | Open. The service runs on the v29 schema until v4 is confirmed |
| OI-35 | Transactional service inputs: the employee’s state or region, the client’s bundle, and whether it calls per employee or keeps its own copy of plans (OI-37) | Decided when the api-bss APIs are migrated: company object from a read facade, or sent as request parameters |
| OI-36 | Whether consumers may see next-plan-year bundle data before the setup is activated; the PRD assumes nothing downstream reads it before activation [A1] | Open. Plans returned are always active; bundle plan rows are effective-dated and are not held back until activation |
| OI-37 | Whether any consumer must be told when a setup is activated, for example to refresh a copy of plans it keeps; if one must, the setup log records (8.3) are published as MSK events [D-38] | Open. No consumer has confirmed; this release has no event bus |

## 19.2 References

- BSS Data Setup – PRD

- BSS Data Setup – Complex E2E Solution

- BSS Data Setup – API Specification

- Denali Customer Platform – Architectural Patterns, Standards and Developer Guides

## 19.3 Documentation Artifacts

- API contract: docs/api/openapi-current.yaml (OpenAPI 3.1, generated from the running service; source of truth for 8.2)

- Data model: the Liquibase change logs of the service (the v29 schema, 8.1.1); the proposed v4 model is db/BSS Master Setup v4.dbml with its SQL, and changes are recorded in docs/BSS Database Review.md [OI-34]

- Validation rule library: apps/api-bs-hw-bss-datasetup/src/main/resources/validation/rules.yml

- Diagrams: docs/diagrams (component and sequence diagrams of 7.1.1 and 7.2.1; generators in tools/)

- Coding standards: coding-standards.md (15.3)

## 19.4 Planned, not in this release

Designed but not built yet. The text marks each of these as planned and points here.

| Item | What it adds | Until then |
|---|---|---|
| Comparison lines | Every year-over-year and quarter difference stored as a line per run (table comparison_line: run, kind, entity, business key, change, old and new value, explained_by), with a paged endpoint and CSV export | Built-in rules report differences in the check results only |
| More year-over-year comparisons [CMP-03] | Bundles, bundle plans and NAICS defaults compared with last year, using the business keys in the table below | Reports NOT_RUN |
| Explained check [CMP-05] | A difference is explained when an audit_log row of this setup has the same table and key, or it comes from the BPL load; any unexplained difference blocks approval | Reports NOT_RUN |
| Approved equals activated [REC-06] | The sorted comparison lines are hashed at approval and compared again after activation; reconciliation fails and lists the differing lines if they differ | Reports NOT_RUN; the approval fingerprint (8.1.6) still stops changes after approval |
| Plan filters by state, region and bundle | Filters on GET /v1/setup/plans for the transactional service (use case 8) | Waiting on OI-35 |
| Optimistic locking for all writes | The stale-update check (8.1.5) for writes other than Phase 04 configuration, for example with an ETag | Last write wins outside Phase 04 |
| Load and activation time limits | bss.setup.load.timeout PT30M and bss.setup.activation.timeout PT5M | Not enforced; stale loads fail after 24 h [OI-8] |
| Lock properties | bss.setup.lock.name and lock.max-hold configurable | Fixed in code: bss-setup-run, 2 hours |
| BPL endpoint properties | bss.setup.bpl.base-url and bpl.read-timeout (PT2M) | Local BPL stand-in; waiting on the BPL contract [OI-26] |
| Rows kept per failed check | bss.setup.checks.max-rows configurable | Fixed in code at 500 |
| PeopleSoft read facade | bss.setup.peoplesoft-facade.enabled; plan-to-employee comparison [CMP-07] | Not connected; reports NOT_RUN |
| Notifications [FR-39] | In-app notifications (email optional per user) when a setup awaits approval, is returned, fails or is completed, each linking to the setup | Users see the status on the setup list and the setup page |
| Vendor plan mapping comparison [CMP-06] | Vendor plan mapping rows added, removed or changed year over year | Reports NOT_RUN; vendor plan mapping is not in the setup schema |
| Validation results as CSV [FR-41] | Download the results of a validation run, with the offending rows, as a CSV file | Results are shown on screen; upload results can already be downloaded |

Planned comparison: business keys and compared columns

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

## 19.5 Change history

| Version | Changes |
|---|---|
| 2026.12.06 | Review against the PRD and E2E: the TDD’s own open items renumbered OI-35 to OI-37 (the PRD keeps OI-30 to OI-32); 8.1.7 says full validation runs when Phase 04 is completed and approval does not run the rules again; bpl-changed reworded; notifications, the validation CSV download and the vendor plan mapping comparison added to the planned list (19.4); upload limit of 10 MB enforced. |
| 2026.12.05 | Aligned with the build after an end-to-end review: log-record payloads, configuration properties, rule parameters, error codes and schema match the code. No event bus; consumers read the active-plan view [D-38]. Use cases as numbered steps. JSON examples laid out line by line; upload size limit described as the service applies it. Schema describes the v29 schema the service runs on, with the main tables and their columns [OI-34]. Repetition removed; planned items collected in 19.4. BPL snapshots kept in the database, no S3 [D-39]. setup_request trimmed to 21 columns; stored runs keep expected and actual [D-40]. Upload limit of 10 MB enforced (it was the framework default of 1 MB, answered with 401). |
| 2026.12.04 | Every rule written out in words [D-35]; API paths under /v1/setup [D-34]; plan mapping as one resource [D-36]; supplements, rule set entries, plans and reports as typed resources [D-37]. |
