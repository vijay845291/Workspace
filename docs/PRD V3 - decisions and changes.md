# BSS NexGen Data Setup: PRD V3 decisions and changes

This document records the decisions made after the PRD V2 review and the call with Ramakrishna, Saket and Atul. It also lists the PRD V2 sections and acceptance criteria that must change. It goes with:

- `bss-setup-process-flow-v3.svg`: the process flow. It replaces `Designer (1).png` and `bss-setup-process-flow-main.svg`.
- `BSS Setup Workflow Additions V3.sql`: the new workflow, staging and audit tables. It runs after `BSS Master Setup Final.sql` and does not change the live tables.

---

## 1. What changed since PRD V2

PRD V2 described a setup driven by the scheduler, with carriers as a side step. The review found that the yearly setup is mostly **business work that must happen in order**: benefit types, carriers, plan-to-carrier mapping, base plan mapping, then the plan-year configuration. This applies every year, not only during migration. The scheduler now does three jobs: the BPL pull and classification, the checks, and the publish.

| Area | PRD V2 | V3 |
|---|---|---|
| Flow | 14 steps. Classify right after the pull, bundles inside review | 6 phases (0–5). Reference data and mapping come before plan-year configuration |
| Benefit types | Created by hand before the request | Copied from BPL after the pull. Remapped to a BSS type if needed |
| Carriers | Optional side step before the request | Phase 2. BPL carrier maps to offering carriers, and each New plan gets a suggested carrier |
| Classification | New, Continuing (= Unchanged), Going away | New, Continuing, Continuing (renamed), Going away (automatic and manual) |
| Plan-year configuration | Not in the flow | Phase 3, copied forward from last year by default |
| Draft storage | A "Draft status" with no column in the DDL | Staging tables (`stg_*`) holding a change set per request |
| Activation | A separate step after approval | Approval starts the publish automatically: one transaction |
| Retry | Every failure goes back to Pending (a new BPL pull) | Only loop A pulls again. Other loops keep finished work |
| Lock | Held from pickup to Awaiting approval, then again for activation | Held only while PULLING and PUBLISHING |
| Open end date | 31 Dec 2099 | **9999-12-31** (the DDL default) |
| Roles | Conflict between section 6.1 and AC-38 | Admin and CDM create requests. The approver must not be the person who created the request |

---

## 2. Decision log

| # | Decision | Decided by |
|---|---|---|
| D1 | After the BPL pull, BPL benefit types are copied into `benefit_type` as they are, with a matching (identity) row in `bpl_benefit_type_map`. To use a different BSS type, a user changes the mapping. | Vijay |
| D2 | Classification runs once, in Phase 1, right after staging. | Vijay |
| D3 | Phase 3 copies forward from the same quarter last year by default. The user can choose to start fresh. | Vijay |
| D4 | Plans are matched on the **legacy plan ID sent by BPL** (= `offering_benefit_plan_code`). | Vijay |
| D5 | Same plan ID with a new name: the plan stays **Continuing** and is not end-dated. A new row is added to `offering_benefit_plan_name` with the new plan-year start as its effective date, and `offering_benefit_plan.name` is updated. | Vijay |
| D6 | Going away is found **both** ways: automatically (the plan is missing from BPL) and manually (a user end-dates a plan). | Vijay |
| D7 | New plans get a suggested offering carrier. The order is: same plan prior year, then `offering_carrier_region_map`, then unresolved. Users resolve only the unresolved plans. | Vijay |
| D8 | The open-ended end date is **9999-12-31** everywhere. | Vijay |
| D9 | Data is split into three tiers. Reference data is written live. Plan data and plan-year configuration are written to staging as a change set (section 4). | Proposed, to confirm |
| D10 | Approval starts the publish: the change set is applied in **one transaction**. | Proposed, to confirm |
| D11 | Retry works per phase. Only loop A pulls from BPL again. A rejection returns the request to a named phase. | Proposed, to confirm |
| D12 | Admin and CDM users create requests. The approver must be a different person from the requester. | Vijay (create), proposed (separation) |
| D13 | One request covers one exchange, one OE quarter and one plan year. | Proposed, to confirm |
| D14 | Mapping one base plan to the plans of every quarter is out of scope for v1. The DDL key already supports it. | Proposed, to confirm |
| D15 | Zip availability is a CSV upload inside the carrier screen until BPL provides it. | Transcript |

---

## 3. The process (replaces PRD V2 section 5)

| Phase | Who | What happens | Request status | Exit |
|---|---|---|---|---|
| 0 · Window and request | Admin, CDM | Admin sets the renewal window. Admin or CDM creates the request inside the window. | PENDING | Scheduler pickup |
| 1 · Pull, stage, classify | System (lock) | Read-only BPL call. Validate the whole response and save a snapshot. Copy new benefit types. Classify plans. Suggest carriers. Release the lock. | PULLING → MAPPING | Automatic |
| 2 · Reference data and mapping | CDM, Business | 2.1 Benefit types · 2.2 Offering carriers and zips · 2.3 Plan → offering carrier · 2.4 Base → regional mapping · 2.5 Confirm Going away | MAPPING | Gate: zero unresolved items, then the user marks the phase complete |
| 3 · Plan-year configuration | CDM, Business | Copy forward or start fresh, then: 3.1 Cohort plan year · 3.2 Rules · 3.3 Bundles · 3.4 Life and disability · 3.5 Excess and voluntary | CONFIGURING | Gate: checks pass, then the user marks the phase complete |
| 4 · Validate and approve | System, then CDM or Business | Draft checks and full validation on the change set. Preview with the diff against last year. Approve, or return with a reason. | IN_REVIEW | Approved by someone who did not create the request |
| 5 · Publish and reconcile | System (lock) | Check whether BPL changed since the snapshot. Publish in one transaction. Reconcile and store the report. | PUBLISHING → RECONCILING → COMPLETED | Report stored |

**Side statuses:** RETURNED (to Phase 2 or 3), FAILED (system failures only), CANCELLED (frees the exchange, quarter and plan year for a new request).

### Retry loops (replace loops A–D in PRD V2)

| Loop | Trigger | Result | Retry |
|---|---|---|---|
| A | The BPL call or response validation fails | FAILED, nothing staged | Admin retry: PENDING, new pull |
| B | A phase gate or Draft check fails | Status unchanged, the cause is shown | Fix in place, rerun the checks |
| C | The reviewer returns the request (reason required) | RETURNED to Phase 2 or 3, work kept | Fix, mark the phase complete, back to Phase 4 |
| D | The publish transaction fails | Rolled back, live data untouched, FAILED | Admin retries the publish only |
| Delta re-pull | BPL changed after the pull | Admin re-pulls. Mappings are kept for plans that did not change | Only the differences go back to Phase 2 |

---

## 4. Data architecture (new; replaces "Draft status" in PRD V2 6.3)

| Tier | Tables | Written to | Why |
|---|---|---|---|
| 1 · Reference | `benefit_type`, `offering_carrier`, `offering_carrier_name`, `offering_carrier_availability`, `bpl_benefit_type_map`, `offering_carrier_region_map` | Live tables, at once, audited | Shared master data used as lookups. Reused by every request. Has no effect until a plan or bundle uses it |
| 2 · Plan data | plans, plan names, plan regions, base → regional mapping | `stg_*` change set | Going-away end dates change existing live rows |
| 3 · Plan-year configuration | cohort plan year, rule sets, flags, configs, carrier rules, bundles, cohort bundles, bundle plans, NAICS, life and disability, excess, voluntary | `stg_*` change set | Open enrollment reads future-dated rows before the plan year starts, so effective dating alone cannot hide half-finished configuration |

Each staged row carries `setup_request_id` and `change_action` (INSERT, UPDATE or END_DATE). Live ids are assigned when a row is staged, so staged rows can refer to each other. As a result:

- The preview is a query on the change set.
- Rejection and cleanup are `DELETE WHERE setup_request_id = ?`.
- Going-away end dates are held as END_DATE rows until publish. This closes OI-4.
- Full validation runs on the change set before approval. This closes OI-12.
- The approver approves a hash of the change set. The publish refuses to run if the change set changed after approval.

### Classification rules (replace PRD V2 6.3 and AC-17 to AC-19)

Matched on legacy plan ID within the request's OE quarter. A plan is "active" when its `end_date` is 9999-12-31.

| Class | Condition | Staged change at publish |
|---|---|---|
| New | In BPL, not in BSS | INSERT plan (effective = plan-year start, end = 9999-12-31), name row, regions, base mapping |
| Continuing | In BPL and BSS, same name | None |
| Continuing (renamed) | In BPL and BSS, name differs | INSERT a name row (effective = plan-year start). UPDATE `offering_benefit_plan.name`. The plan is not ended |
| Going away · missing from BPL | Active in BSS, not in BPL | END_DATE to the current plan-year end, after a user confirms it in 2.5 |
| Going away · manual | A user chooses a plan in 2.5 (reason required) | END_DATE to the current plan-year end |

The data-integrity warning (AC-19) stays: if the Going-away share is above the threshold, the preview shows a warning.

---

## 5. Roles (replace PRD V2 6.8 role text and AC-5, AC-38)

| Action | Admin | CDM | Business | Viewer |
|---|---|---|---|---|
| Renewal window | ✅ | | | |
| Create a setup request | ✅ | ✅ | | |
| Phase 2 and 3 edits, mark a phase complete | ✅ | ✅ | ✅ | |
| Approve or return | | ✅ \* | ✅ \* | |
| Retry, cancel, delta re-pull | ✅ | | | |
| View requests, previews, reports | ✅ | ✅ | ✅ | ✅ |

\* Only a user who did not create the request. This rule replaces AC-38's "a user with only one of create, approve and retry cannot perform the other two".

---

## 6. PRD V2 changes by section

| PRD V2 | Change |
|---|---|
| Section 1 (Context) | Rewrite the "new setup" paragraph to use the six phases. |
| Section 3, items 2–9 | Replace with the phases in section 3 above. Items 7 (Bundles) and 8 (Carriers) move into Phases 3 and 2. |
| Section 5 (flow image) | Replace with `bss-setup-process-flow-v3.svg`. |
| 6.1 | Statuses: PENDING, PULLING, MAPPING, CONFIGURING, IN_REVIEW, PUBLISHING, RECONCILING, COMPLETED, RETURNED, FAILED, CANCELLED. Admin and CDM create requests. A FAILED request blocks a new request for the same scope until it is retried or cancelled. |
| 6.2 | The lock is held in PULLING and PUBLISHING only. |
| 6.3 | Use section 4 above: staging tables, the new classification, 9999-12-31. |
| 6.4 | Approval starts the publish. A rejection becomes RETURNED (not FAILED) and keeps the work. Previews do not expire; a BPL freshness check runs before publish instead. |
| 6.5 | Bundle work happens in Phase 3 and is copied forward. A bulk CSV is blocked only while PULLING or PUBLISHING. |
| 6.6 | Add: create offering carriers, map BPL carrier → offering carriers, the region map, plan → carrier assignment. The BPL carrier stays read-only. |
| 6.7 | Integrity checks block approval. Differences from the prior year only raise warnings. |
| New 6.9 | Benefit-type copy and remap (D1). |
| New 6.10 | Copy forward of plan-year configuration (D3). |

### Acceptance criteria to rewrite

| AC | Change |
|---|---|
| AC-5, AC-38 | Admin and CDM create requests. The approver must not be the requester. |
| AC-6 | Duplicate block covers every status except CANCELLED. |
| AC-7 | Retry reuses the same request (`attempt_no`). Closes OI-1. |
| AC-11, AC-23 | The lock covers PULLING and PUBLISHING only. |
| AC-12 | Restate the end-to-end flow by phase. |
| AC-17 to AC-19 | Use the new classes, 9999-12-31, and manual Going away. |
| AC-20 | The preview includes renamed plans and the prior-year diff. |
| AC-22 | Rejection becomes RETURNED with the work kept. No expiry. Closes OI-2 and OI-3. |
| AC-24, AC-25 | End date 9999-12-31. The publish applies the change set in one transaction. Closes OI-4. |
| AC-26 | Retry per loop, as in the table in section 3. |
| AC-29 | The upload lock covers PULLING and PUBLISHING. |
| AC-30 | Add offering-carrier creation and mapping. |
| AC-43 | Blocking checks versus warnings. Closes OI-9 if D9–D11 are accepted. |

### New acceptance criteria to write

1. BPL benefit types not in BSS are created with an identity mapping. Remapping changes which BSS type staged plans use.
2. Each New plan gets a carrier suggestion and its source. Phase 2 cannot be completed while any plan is unresolved.
3. A renamed Continuing plan writes one name-history row and is not end-dated.
4. A manual Going-away requires a reason and appears in the preview as "manual".
5. Copy forward creates staged copies of last year's Phase 3 rows with the new plan-year dates. Start fresh creates none.
6. A return to Phase 2 or 3 keeps all staged rows and phase checkpoints after the named phase.
7. Publish refuses to run if the change-set hash differs from the approved hash.
8. If BPL changed since the snapshot, publish stops and offers a delta re-pull. Mappings are kept for plans that did not change.

---

## 7. Open items

**Closed by this document** (if D9–D11 are accepted): OI-1, OI-2, OI-3, OI-4, OI-9 (blocking vs warning), OI-12.

**Still open:** OI-5, OI-6, OI-7, OI-8, OI-10, OI-11, OI-13 to OI-18.

**New:**

| ID | Question |
|---|---|
| OI-19 | Continuing plans whose BPL attributes change, other than the name (carrier, benefit type, situs, category): apply them, or show them in the preview only? V3 assumes preview only. |
| OI-20 | Does the "current plan-year end date" for Going away mean the day before the new plan-year start? |
| OI-21 | Must legacy data that uses 31 Dec 2099 be converted to 9999-12-31 during migration? |
| OI-22 | When BPL removes or renames a benefit type that is already mapped, what happens? |
| OI-23 | Who maintains `offering_carrier_region_map`, and is state code enough to pick a regional carrier (for example Kaiser CA vs Kaiser NorCal)? |
| OI-24 | Delta re-pull: which BPL changes send a plan back for review (new plan, removed plan, name, carrier)? |
