# Open questions and facts: BSS Data Setup

Types: **Blocking** (must be answered before the related build), **Assumption** (we proceed with a stated guess), **Nice to know**, **Fact** (answered; recorded for every agent to follow).

## Answered facts

Since 27-Nov-2026 these facts are written into the PRD, E2E and TDD (column "Now written in"). The documents are the source of truth; agents read them, not this file. A new answer goes into the documents in the same step.

| ID | Fact | Answered by / date | Impact still to handle | Now written in |
|---|---|---|---|---|
| Q-01 | Each quarter has its **own plan codes**; a plan code is never shared between quarters. | user, 27-Nov-2026 | Done 27-Nov-2026: mock BPL codes are unique per quarter; "shared with another quarter" guards removed; carrier suggestion matches type + name (D-22). Still open: v4 `benefit_plan` was designed for shared codes (kept by D-15; revisit) | PRD BR-13, BR-04, PLN-03; TDD 8.1.4 |
| Q-02 | A plan code carries over year to year within its quarter. | user, 27-Nov-2026 | Year-over-year comparison matches on plan code | PRD BR-13 |
| Q-03 | BPL sends each quarter separately; "the same plan" in another quarter is matched by benefit type + description. | user, 27-Nov-2026 | Recent-quarter comparison | PRD BR-14, FR-43, AC-52; TDD 8.1.4, 8.1.8 |
| Q-04 | Within an exchange, quarters can share a description with different plan codes. | user, 27-Nov-2026 | Not an error | PRD BR-13 |
| Q-05 | 5 exchanges, 8 quarters. TN-III: Q1 1-Jan, Q2 1-Apr, Q3 1-Jul, Q4 1-Oct (12-month plan years, one setup every 3 months). TN-II: SM and SY both 1-Apr. TN-I AC 1-Jan, TN-XI AL 1-Jan, TN-IV 8Y 1-Oct. | user, 27-Nov-2026 | Plan-year dates per cohort | PRD Appendix A |
| Q-06 | SM has different plans from SY and is closed to prospects; SM retires once no existing clients remain. | user, 27-Nov-2026 | Future: mark SM renewals-only, retire later | PRD Appendix A, future scope (section 3) |
| Q-07 | Each setup compares with **the same quarter last year** and **the most recent quarter** of the same exchange (e.g. Q2 with Q1). | user, 27-Nov-2026 | Comparison engine | PRD FR-43, OI-11, Appendix A; TDD 8.1.8 |
| Q-08 | A carrier or plan change ends the current row and creates a new one; a name change goes to the name history only. | user, 27-Nov-2026 | Effective dating | PRD BR-15 |
| Q-09 | Benefit type is fixed for a plan code. | user, 27-Nov-2026 | | PRD BR-15 |
| Q-10 | Base plans are tied to a quarter today; may span quarters in future. | user, 27-Nov-2026 | | PRD future scope (section 3) |
| Q-11 | Plan attributes live in BPL; the plan mapping service identifies replacements and mappings; the bundle service identifies bundles. | user, 27-Nov-2026 | Integrate, don't duplicate attributes | PRD D4, D5; E2E Logical Solution |
| Q-12 | Bundles (low / medium / high) exist since last year; on-the-fly and all-exchange bundles are future scope. | user, 27-Nov-2026 | Design must leave room (D-01) | PRD future scope (section 3), Appendix A |
| Q-13 | The most recent quarter crosses plan years: TN-III Q1 is compared with Q4 of the previous plan year. TN-II SY is compared with SM. | user, 27-Nov-2026 | Comparison engine | PRD Appendix A, FR-43; TDD 8.1.8 |
| Q-14 | Renewal windows are configured explicitly by an Admin (none pre-created), and a window is at most 3 months from open date to close date. | user, 27-Nov-2026 | Done: demo seed windows removed; backend, UI and tests enforce the limit | PRD FR-01, AC-01; TDD 8.1.1 |
| Q-15 | After setup and approval, all live plans and configuration are shown read-only: the home page shows tiles per exchange and quarter for a chosen plan year (year picker, default the year in effect today); a tile opens the quarter's plans and configuration. | user, 28-Nov-2026 | WO-04 backend endpoints, WO-05 UI | PRD FR-46, AC-56; TDD 8.2 #22–26, 10 |
| Q-16 | Going-away plans keep the rule: confirmed plans end on the last day of the current plan year; the screen shows that date read-only with bulk Confirm / Keep (one reason for all selected); no user-entered end dates. | user, 29-Nov-2026 | WO-09 design, then build | PRD BR-07, BR-02 (unchanged) |
| Q-17 | SMEs receive base plan corrections for dozens of plans each year, so base plan correction needs a bulk option (CSV upload and bulk edit of selected rows) in addition to per-row correction (design DD-10 b). | user, 29-Nov-2026 | WO-10 mock, then build | Design DD-10; PRD FR-13 to update at build |
## Open

| ID | Type | Question | Current assumption | Impact if wrong |
|---|---|---|---|---|
| Q-20 | Blocking | Real BPL API contract and sample payloads per exchange and quarter? | Mock fixtures in the format of `BplPayload` | Load and mapping logic |
| Q-21 | Blocking | Contracts of the plan mapping service and bundle service? | Not integrated | Carrier suggestion, replacements, bundle checks |
| Q-22 | Blocking | Authentication provider and role mapping? | Demo users in the UI | Security, approvals |
| Q-30 | Blocking | Confirm the v4 data model. | v4 as in db/ | Backend move to v4 |
| Q-31 | Assumption | Carrier availability: may postal code and county be empty (state-wide)? | Yes, nullable | Unique key, rules |
| Q-32 | Assumption | `disability_option.description` NOT NULL? | Yes | Migration of empty values |
| Q-33 | Assumption | `offering_rule_flag.rule_value` NOT NULL default false? | Yes | Migration |
| Q-34 | Assumption | Rename `display_sequence` → `display_order`? | Yes | Naming |
| Q-35 | Nice to know | Delete `archive/export-v4/diagrams` (old images)? | Keep in archive | none |
| Q-36 | Nice to know | Region editing screen and notifications: in scope for this release? | Later | UI scope |
| Q-37 | Assumption | Plan-year setup unlocks Rules/Bundles/Disability/Supplemental when a cohort plan year covers the new plan year's first day. COH-02 is stricter (must run exactly from that day to the plan-year end). Should the unlock use the strict COH-02 test? | Covers the first day (WO-03 A1) | A plan year that started earlier unlocks sections but still fails COH-02 at phase completion |
| Q-38 | Nice to know | If a setup's quarter has no cohort yet (COH-01), should the plan-year screen offer an "Add cohort" primary action? | Card says "No cohort for Q1 yet. Add it under Plan year › Cohorts" | UI only |
| Q-39 | Deferred | Transactional service inputs: does it send the employee's state and region code, or an address/ZIP; does it know the client's bundle code; does it call per employee or keep a copy on setup-activated? Also the state matching rule (situs state, plan regions in the state). Decided when the api-bss APIs are migrated (company object from a read facade, or request parameters). | Sends state, region code and bundle code as request parameters | `GET /v1/plans` filters (TDD OI-35), volume and response-time needs |
| Q-40 | Blocking | Must bundle data wait for activation as plans do, now that the transactional service reads bundle plans (PRD A1)? | No: plans returned are always active; bundle plan rows are effective-dated only | A consumer could see next year's bundle contents before approval (TDD OI-36) |
| Q-41 | Assumption | Does any consumer (plan mapping api-bs-hw-benplanlib-mapping, bundle management api-bs-hw-bss-benbundle, or the transactional service if it keeps a copy) need to be told when a setup is activated, for example to refresh a cache? | No: consumers read active plans through the Setup API when they need them (D-38); an MSK event is added if one says yes | If a consumer caches plans, it shows last year's plans until it re-reads (TDD OI-37) |
