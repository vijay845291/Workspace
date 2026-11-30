<!-- Generated from BSS Data Setup - Complex E2E Solution.docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS Data Setup – Complex E2E Solution

| Page Version | 2026.11.29 (the BSS transactional service is the main consumer: Conceptual components, logical components, data ownership, diagrams; Phase 02 renamed “Benefit types and carriers”; TriNet team pattern: contents, Overview impact, Team roles, Conceptual components, Alternative dispositions, Resources; house-style diagrams) |
|---|---|
| Primary Author | Vijay Kudikala |
| Document Contributors | To be added |
| Related documents | BSS Data Setup – PRD (requirements) · BSS Data Setup – TDD (build design) |

Table of Contents

Overview

Team

Solution Approach

Approvers

Non-Functional Requirements

Business, Platform, and Technical Capabilities

Conceptual Solution

Alternative Analysis

Logical Solution

Data Ownership

Automated Validation and Comparison

Transition and PeopleSoft Exit

Risks and Mitigations

Resources

# Overview

| Problem Statement | The yearly BSS data setup (plans, plan mappings, carriers and bundles for five exchanges and every OE quarter) is a manual, engineer-run process: Excel workbooks from Insurance Services, hand-edited generator configuration, generated SQL and Liquibase, manual comparison with the prior year and a hand-edited validation script. It repeats per exchange and quarter, depends on a few people, and leaves no reliable record of inputs, decisions or approvals. The legacy Setup APIs read PeopleSoft tables directly, which DCP does not allow. |
|---|---|
| Impact | Engineer actions per standard setup: none. Manual SQL during setup or validation: none. Setups with a recorded approval and full audit trail: 100%. Setups reconciled against the prior year after activation: 100%. Business effort from request to activated setup: baseline in the first cycle, target to be agreed (OI-9). (PRD section 3) |
| Solution Hypothesis | If BPL becomes the single source of plan data and the setup becomes a guided, approved workflow on DCP, then setups need no engineer effort or manual SQL, only year-over-year differences are entered, every setup is approved and auditable, and downstream products see a complete setup at one moment. |
| Solution | A new DCP service and UI (BSS Data Setup) inside BSS Next Generation. A scheduler reads BPL through the BPL Plan API (read-only) and loads plans, carriers and benefit types directly into the BSS setup schema on Aurora MySQL. Business users complete six phases in the UI. Plans created by a setup are tagged with the setup request and stay inactive until an approved setup is activated in one step. Validation and reconciliation are automated; activation is published on MSK. Legacy Setup APIs are migrated to DCP and the generator, workbooks and scripts are retired. |
| Roadmap | 1 · Schema, migration and Setup API foundation · 2 · Phases 01–03 (load, benefit types and carriers, plan mapping) · 3 · Phases 04–06 (plan-year setup, review, activation) · 4 · Pilot on one exchange and quarter with dual running · 5 · Rollout to all exchanges; retire legacy tooling |
| Project Tracking | Jira epics to be linked |
| Target Platform | DCP on K8s (H&W): Angular 20 UI, Spring Boot 3.5 API (Java 17, Amazon Corretto), Aurora MySQL, MSK event bus, S3; DCP AuthN/AuthZ; AppDynamics, Sentry, OpenSearch. |
| ServiceNow PRJ # | To be added |

# Team

| Role | Name |
|---|---|
| Value Stream Lead |  |
| Sub-stream Lead |  |
| Product Leader |  |
| Engineering Leader / Manager |  |
| Design Leader |  |
| Enterprise Architect |  |
| Product Legal Counsel |  |
| Business Advisory |  |
| Agile Release Train Engineer / Domain Coach |  |
| Program / Project Manager |  |
| Product Manager / Product Owner |  |
| Technical Lead / Solution Architect |  |
| Scrum Lead |  |
| Scrum Dev Team |  |
| UX Researcher |  |
| UX Writer |  |
| UX Designer |  |
| Primary Author | Vijay Kudikala |

# Solution Approach

## Approvers

| Approver role | Name |
|---|---|
| Senior Manager, Benefits Engineering |  |
| Principal Software Engineer |  |
| Benefits Engineering Lead |  |
| Enterprise Architect |  |
| Product Owner |  |
| Business Transformation |  |

## Non-Functional Requirements

- Security — Standard DCP security: SSO through DCP AuthN/AuthZ, role-based access (Admin, CDM, Business, Viewer), secrets in Secrets Manager, encryption at rest and in transit.

- Scale — Peak is one load of about 3,000 plans at a time and a few concurrent business users per setup; standard DCP scaling.

- Resiliency — Load, activation and cancel are single database transactions; the scheduler resumes or fails stale runs; event publishing is retried without undoing activation.

- Extensibility — Validation checks are pluggable rules; BPL contract changes are isolated in one mapping layer.

- Maintainability — End-to-end checks, the validation rule library, architecture rules (ArchUnit) and coding standards; unit and integration tests are deferred for now; Liquibase-managed schema; versioned API contracts (OpenAPI 3.1).

- Manageability — AppDynamics and Sentry alerts, OpenSearch logs, metrics for load and activation duration and failures by cause.

- Audit — Insert-only audit log of every change, decision and status, with old and new values.

- Disaster Recovery — Standard DCP Aurora HA/DR; BPL payloads kept in S3 for replay.

- SLA — Standard DCP page operation SLAs; load within 30 minutes and activation within 5 minutes.

## Business, Platform, and Technical Capabilities

| Capability | How the capability changes |
|---|---|
| Offering Management | Yearly plan, carrier and bundle setup moves from engineers and files to a business-run, approved workflow in BSS. |
| Benefit Plan Data Management | BPL becomes the single source; BSS maps BPL carriers and benefit types once and reuses the mapping every year. |
| Change Control and Audit | Every setup has phases, exit checks, an independent approver, and an immutable history. |
| Validation and Reconciliation | Manual SQL checklists are replaced by automated checks before approval and reconciliation after activation, stored per setup. |
| Platform Modernization | Legacy Setup APIs move to DCP REST services; direct PeopleSoft reads are removed; the Liquibase generator path is retired. |

## Conceptual Solution

The diagram shows who uses the setup, what it does, the automated services behind it and where its data is kept. Plans come from the Benefit Plan Library (read only); consumers see a setup's plans only after the approved setup is activated.

| Component | Responsibility |
|---|---|
| Setup users | Admin opens renewal windows and can retry, cancel or re-pull; Admin or CDM creates a setup; CDM and Business work Phases 02 to 04; a reviewer who did not create the setup approves or returns it; everyone can see the live offering (read only). |
| BSS Data Setup UI | Six phase screens, previews, validation and comparison results, uploads, history and the live offering home page. |
| BSS Data Setup API | Setup workflow and phase gates, the scheduler (one load or activation at a time), BPL load and sorting of plans, mapping and plan-year configuration, validation rule library, comparison, activation, reconciliation, audit and uploads. |
| Benefit Plan Library (BPL) | Source of plans, carriers, benefit types, regions and base plans. Read only; BSS never writes to it. |
| BSS setup schema (Aurora MySQL) | System of record for offering plans, carriers, mappings, plan-year configuration, setup requests and the audit log. Consumers read plans only through the active-plan view. |
| S3 | BPL snapshot of every load with its SHA-256, and uploaded CSV files with their row results. |
| DCP Event Bus (MSK) | Carries setup activated, completed and failed events after the database commit; publishing is retried until acknowledged. |
| Consumers | The BSS transactional service is the main consumer: it reads active plans, bundle plans and base-to-regional plans for an employee’s state or region through the Setup API. Plan Mapping and Bundle Management react to the activated event and read the active plans. |

## Alternative Analysis

Two decisions shaped the solution: where the setup runs, and how setup data that is not yet approved is kept away from consumers. Each option is scored on the same criteria; the disposition gives the reason.

Decision 1 — Where the setup runs

| Criterion | A · New DCP setup service and UI in BSS Next Gen | B · Extend the legacy PEO generator and api-bss | C · Add setup to api-bs-hw-bss-core |
|---|---|---|---|
| Functional coverage | Built for the six-phase workflow, approval and audit. | Generator is file-driven; workflow, approval and UI would be new on a platform being retired. | Possible, but mixes yearly setup with prospect and funding logic. |
| Platform direction | Meets DCP standards and removes PeopleSoft reads. | Keeps PeopleSoft reads and the legacy platform. | Meets DCP standards. |
| Risk and coupling | Isolated releases; legacy kept until dual running passes. | Changes the only path that works today. | Couples releases of a high-traffic service to a yearly process. |
| Effort | New service onboarding; reuse of DCP stack and BPL API. | Low onboarding, high rework later. | Lower onboarding, harder ownership. |
| Disposition | RECOMMENDED. Built for the six-phase workflow and DCP direction; the legacy path stays until dual running passes. | Rejected. Invests in a file-driven platform that is being retired and keeps PeopleSoft reads. | Rejected. Couples a yearly business process to the releases of a high-traffic service. |

Decision 2 — How unapproved setup data is kept away from consumers

| Criterion | A · Staging copy of every setup table | B · Status column on every live table | C · Activation gate on the setup request ID |
|---|---|---|---|
| Tables changed | About 20 new copy tables. | About 20 live tables altered. | One column on plans, two on the setup request, one view. |
| Consumer impact | None until promotion. | Every consumer must filter every table; one miss leaks drafts. | Consumers read plans through one active-plan view; configuration is effective-dated. |
| Activation | Copy 20 tables in one transaction. | Update every row’s status. | One update of the request plus going-away end dates. |
| Maintenance | Every schema change made twice. | Status logic spread everywhere. | Rule lives in one view. |
| Disposition | Rejected. Every schema change is made twice and activation copies about 20 tables. | Rejected. Every consumer must filter every table; one missed filter shows unapproved plans. | RECOMMENDED (agreed). The visibility rule lives in one view; activation is one update. |

## Logical Solution

Current state: the yearly setup today, run by an engineer for each exchange and OE quarter. The numbered steps are explained under the diagram.

Future state: the business-run, approved setup on DCP. New components are blue and new integrations have yellow numbers; the steps are explained under the diagram.

Logical components:

| Logical component | APM name / # | Data service exception | Team owner | Sourcing option | Usage |
|---|---|---|---|---|---|
| ui-hw-bss-datasetup | BSS Next Generation / APM0002504 | No | Health & Welfare | New | Six-phase setup UI |
| api-bs-hw-bss-datasetup | BSS Next Generation / APM0002504 | No | Health & Welfare | New | Setup workflow, scheduler, load, validation, activation, audit, Setup APIs |
| Aurora MySQL (BSS setup schema) | BSS Next Generation / APM0002504 | No | Health & Welfare | Extend | Setup tables, setup requests, audit, active-plan view |
| api-bs-hw-benplanlib-plan | Benefit Plan Library / APM0002359 | No | Health & Welfare | Reuse | Read plans, carriers, benefit types, regions, base plans |
| MSK event bus | Event bus / APM0002349 | No | Platform | Reuse | Publish setup activated, completed, failed |
| BSS transactional service (repo name to be confirmed), api-bs-hw-benplanlib-mapping, api-bs-hw-bss-benbundle | BSS Next Generation / APM0002504 | No | Health & Welfare | Reuse (consumers) | The transactional service (main consumer, built by another team) reads active plans by state, region and bundle through the Setup API; the others read active plans and react to activation; the plan mapping service also identifies plan replacements and mappings, and the bundle service identifies bundles (PRD D5) |
| PeopleSoft read facade | To confirm | Yes – temporary facade | HR / PeopleSoft owner | Reuse | Plan-to-employee comparison (CMP-07) |
| api-bss (legacy Setup APIs, generator) | Benefits Strategy Solutions / APM0001042 | No | Health & Welfare | Strangle | Migrated to DCP, then retired |
| S3 | Platform | No | Platform | Reuse | BPL snapshots, CSV uploads |

## Data Ownership

| Data | System of record (owner) | How others use it |
|---|---|---|
| Plan definitions, BPL carriers, benefit types, regions, base plans | Benefit Plan Library (APM0002359) | BSS reads at load time (read-only); never writes back |
| Offering plans per quarter, plan names, regions, base-plan mapping | BSS Data Setup (APM0002504) | Consumers (main: the BSS transactional service) read through the Setup API, which reads only v_offering_benefit_plan_active |
| Offering carriers, BPL→BSS carrier and benefit-type mapping, ZIPs | BSS Data Setup | Reused by every later setup |
| Plan-year configuration (rules, bundles, defaults) | BSS Data Setup | Effective-dated; read by bundle management, and by the BSS transactional service through the Setup API |
| Setup requests, approvals, audit, reports | BSS Data Setup | Read by users and support |
| Plan-to-employee enrollment | PeopleSoft HR | Read via temporary facade for comparison CMP-07 |

## Automated Validation and Comparison

The manual validation queries are replaced by one rule library inside api-bs-hw-bss-datasetup (PRD section 8, Appendix B). Rules are data, approved by a second Admin, versioned, and run through a read-only database user, so a new rule needs no release.

| Point in the flow | What runs automatically | Effect |
|---|---|---|
| BPL load / re-pull | BPL rules; first plan comparison | Problems visible before anyone starts Phase 02 |
| Phase 02, 03, 04 complete | Rules of that phase; Phase 03 also re-runs the Phase 02 rules, and Phase 04 the Phase 02 and 03 rules | Blocking failures keep the phase open |
| Before approval | All rules; year-over-year and quarter comparison; unexplained-change check | Evidence for the reviewer; unexplained changes block approval |
| After activation | Reconciliation; comparison again | Must equal what was approved |
| Nightly | Rules on all quarters and plan years | Catches changes made outside the tool; alerts support |

Year-over-year comparison needs no copies: because every table is effective-dated, it compares the quarter as of the last day of the current plan year with the quarter as of the plan-year start date, matching records on business keys (plan ID within a quarter, bundle + carrier + base plan, cohort + rule key). Each difference is either explained by the BPL load or a recorded change of the setup, or it is unexplained and blocks approval. The quarter comparison uses the most recent quarter of the exchange and matches plans by benefit type and description, because each quarter has its own plan codes (PRD BR-13, BR-14). The users see the result on two screens of the setup: Validation and Compare.

## Transition and PeopleSoft Exit

Historical data is migrated and reconciled first. One exchange and quarter is piloted while the legacy generator still runs for comparison. Each legacy Setup API is retired only after its DCP replacement passes side-by-side comparison and its callers have moved.

| Workstream | Today | Transition | Target |
|---|---|---|---|
| Plan data intake | DRT / ACA workbooks + PeopleSoft extracts | Pilot BPL load for one exchange and quarter; workbooks kept for comparison | BPL is the only source (read-only API) |
| Setup generation | Engineer edits config; generator writes SQL / Liquibase | Six-phase setup on DCP in parallel with the generator | Business-run, approved setup; generator retired |
| Validation | About 50 hand-run validation queries + manual compare | Rule library run on last year’s data in Stage; results reviewed with the business | Automated rule library and year-over-year comparison; manual queries retired |
| Setup APIs | Legacy api-bss Setup APIs (PEO) | DCP APIs dual-run; responses compared; callers move | DCP Setup APIs only; legacy endpoints retired |
| PeopleSoft reads | Setup reads PeopleSoft tables directly | Read facade with named owner and retirement date | No direct PeopleSoft reads; facade retired |
| Historical data | Setup history in PeopleSoft / Oracle | Migrated to MySQL; reconciled; business sign-off | MySQL is the system of record |

## Risks and Mitigations

| Risk | Impact | Likelihood | Mitigation | Owner |
|---|---|---|---|---|
| BPL field contract not yet confirmed (OI-26) | High — the load cannot be built or tested | Medium | Confirm before build; isolate mapping in one layer; contract tests in CI | BPL + BSS engineering |
| A consumer reads offering_benefit_plan directly instead of the active view | High — unapproved plans visible | Medium | Grant consumer accounts SELECT on the view only; code review; reconciliation REC-01 | H&W engineering |
| A downstream reads next-year configuration before activation (assumption A1) | High — partial configuration used | Low | Confirm with each consumer before pilot; if needed, extend the gate to configuration | Product owner |
| Pilot does not finish before the quarter’s renewal deadline | Medium — legacy needed for that quarter | Medium | Pilot on the quarter with the earliest window; keep the legacy generator ready | Delivery lead |
| PeopleSoft read facade has no owner or end date | Medium — exit stalls | Medium | Name owner and retirement date before go-live; CMP-07 reports NOT_RUN if unavailable | Enterprise architect |
| Legacy data anomalies during migration | Medium — gaps in history | Medium | Quarantine and report; reconcile counts, keys and samples; business sign-off | Data + H&W |
| A plan returns after going away under the same ID (OI-25) | Low — one plan blocked | Low | Blocking issue; Admin resolves with BPL (new plan ID) | Benefits setup team |

# Resources

- BSS Data Setup – PRD (requirements and acceptance criteria)

- BSS Data Setup – Technical Design Document (TDD)

- BSS Master Setup Final.sql and BSS Setup Workflow Additions V3.sql

- Value Stream Ways of Working / Requirements Artifact Standards

- AI-ML Intake Questionnaire (not applicable: no AI or ML in this solution)

- Business Relationship Management Engagement for New Software Licenses (Buy) (not applicable: no software is bought)
