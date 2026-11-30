# BSS Data Setup API: consolidated contract (proposal for review)

| Field | Value |
|---|---|
| Work order | WO-05; v1.1 deltas WO-11 (section 12) |
| Status | v1 implemented (WO-06). v1.1, 29-Nov-2026: deltas of the approved Phase 02 and 03 redesign (decision D-28), contract only; the code follows in slices B1 to B5 (`docs/design/Benefit types, carriers and plan mapping.md` section 7). v1.2, 30-Nov-2026: plan-year configuration as six grouped resources instead of 17 table resources (decision D-31, section 13); implemented. v1.3, 30-Nov-2026: going-away actions as plan changes and BPL carriers as a setup include (decision D-32, section 14); implemented. |
| New contract | `docs/api/openapi.yaml` v1.1 (OpenAPI 3.1, Redocly lint: valid, no errors, no warnings) |
| Current contract ("before") | `docs/api/openapi-current.yaml` (springdoc output of the running build, identical to `/v3/api-docs` on 28-Nov-2026 apart from the server URL) |
| Sources | PRD sections 4 and 7 (FR-01 to FR-46), TDD 8.1.2, 8.2, 8.5, 14.4; controllers and DTOs; UI `core/api/*.api.ts` |

## 1. Summary

| | Before | After (v1) | v1.1 (WO-11) |
|---|---|---|---|
| Operations (method + path) | 67 | 42 | **44**; v1.2: 46; v1.3: **41** |
| Paths | 54 | 29 | 29; v1.2: 30; v1.3: **27** |
| Operations the UI calls | 56 (one per UI method) | 39 (the same 56 UI methods) | 43 once slices U2 to U6 are built (today 40: WO-07 added #36) |

v1.1 adds two methods on existing paths and no new path (section 12). The figures below describe v1 unless a row says v1.1.

The target was "about 30". The new contract has **29 paths and 42 operations**. Behaviour is unchanged
except for the small, listed differences in section 7. Section 9 shows how to go down to 36 operations if
you want to; each step has a cost, so the recommendation is to stop at 42.

What changes:
- **Workflow:** 7 action endpoints become one `POST /v1/setups/{id}/transitions` (your decision).
- **Plans:** 4 read endpoints become one `GET /v1/plans`. Three write endpoints become `PATCH /v1/plans/{code}`, and bulk assignment becomes `PATCH /v1/plans`.
- **Setup reads:** 3 setup reads become `include=` on the setup. 5 report reads become `GET .../reports/{kind}`.
- **Live offering:** 5 endpoints become `GET /v1/offerings`, plus the quarter scope on plans, carriers and configuration.
- **Rules:** 8 operations become 5.
- **Uploads:** 2 upload endpoints become `POST /v1/uploads`.

## 2. Principles

1. **One collection endpoint per resource.** A path names a business thing (plan, offering carrier, setup request), never a screen.
2. **Variations go through parameters.**
   - **Scope:** exactly one of these.
     - `setupRequestId`: the data as one setup sees it, on its plan-year start date.
     - `exchange` + `quarter` + `planYear`: the live offering of one exchange and OE quarter, on the quarter's plan-year start date. Only a LIVE quarter answers; any other quarter gives 404 (PRD BR-06, FR-46).
     - Giving both scopes is a 400.
   - **Date:** `asOf`. Each operation states its default.
   - **Filters:** for example `classification`, `bplCarrier`, or a column filter on configuration tables.
   - **Related data:** `include=a,b`, from a fixed list per resource, written next to each operation.
3. **Field changes are PATCH on the resource,** including bulk PATCH where the UI works in bulk (carrier assignment).
4. **A new endpoint needs a reason:** it is a different resource, has different access rules, has a different consistency or performance profile, or its response is mostly fields the resource does not have. Section 5 gives the reason for every endpoint that is not a plain collection or item.
5. **Guard rails.**
   - An unknown `include`, filter or scope combination gives 400 `validation-failed`.
   - Every include is loaded set-based: one query per include, never one per row.
   - Each resource has one response shape everywhere. Include fields and setup-only fields are absent when they do not apply.
6. **Kept from today.**
   - RFC 7807 errors with today's codes (TDD 8.5).
   - The permissions of TDD 14.4, written as `x-permission` and `x-roles` on every operation.
   - Writes that belong to a setup carry `setupRequestId`. The change is dated from that setup's plan-year start date (BR-02, BR-03) and audited against it (BR-12).
   - Writes return 423 `edits-locked` while the setup is AWAITING_APPROVAL or ACTIVATING (FR-23).

## 3. The new contract at a glance

| # | Operation | Purpose | Permission (roles) | PRD |
|---|---|---|---|---|
| 1 | `GET /v1/renewal-windows` | List windows | read (all) | FR-01 |
| 2 | `POST /v1/renewal-windows` | Open a window | window:write (Admin) | FR-01 |
| 3 | `PATCH /v1/renewal-windows/{id}` | Change dates | window:write (Admin) | FR-01 |
| 4 | `GET /v1/setups` | List setups, filters, paged | read (all) | FR-03 |
| 5 | `POST /v1/setups` | Create a setup | request:create (Admin, CDM) | FR-02, BR-01 |
| 6 | `GET /v1/setups/{id}` | One setup; `include=loadSummary,goingAway,phaseHistory` | read (all) | FR-03, FR-05, FR-12 |
| 7 | `POST /v1/setups/{id}/transitions` | Every workflow event | by event, see 5.1 | FR-21 to FR-34 |
| 8 | `GET /v1/setups/{id}/reports/{kind}` | validation, reconciliation, cancel, preview, checks | read (all) | FR-21, FR-24, FR-25, FR-31, FR-33 |
| 9 | ~~`POST /v1/setups/{id}/going-away`~~ | v1.3 (D-32): merged into `PATCH /v1/plans` with `goingAway: { action: END, reason }` | | FR-12, BR-07 |
| 10 | ~~`PATCH /v1/setups/{id}/going-away/{code}`~~ | v1.3: merged into `PATCH /v1/plans/{code}` with `goingAway: { action: CONFIRM, KEEP or RESET }` | | FR-12 |
| 11 | ~~`DELETE /v1/setups/{id}/going-away/{code}`~~ | v1.3: merged into `PATCH /v1/plans` or `/v1/plans/{code}` with `goingAway: { action: REMOVE }` | | FR-12 |
| 12 | ~~`GET /v1/setup-requests/{id}/bpl-carriers`~~ | v1.3: merged into `GET /v1/setups/{id}?include=carrierMapping` | | FR-08 |
| 13 | `GET /v1/setups/{id}/validation-runs` | Stored runs | read (all) | FR-40 |
| 14 | `POST /v1/setups/{id}/validation-runs` | Run validation now | validation:run (Admin, CDM, Business) | FR-41 |
| 15 | `GET /v1/validation-runs/{runId}` | One run with rows | read (all) | FR-40, FR-41 |
| 16 | `GET /v1/plans` | Plans in a scope; `include=carrier,regions,baseMapping,nameHistory`; consumer filters `state`, `region`, `bundle` for the BSS transactional service (D-30, planned) | read (all) or active-plans:read (service accounts) | FR-10 to FR-13, FR-30, FR-46 |
| 17 | `PATCH /v1/plans` | Bulk change: carrier assignment; v1.1 also base plan | phase:edit | FR-10, FR-13 |
| 18 | `PATCH /v1/plans/{code}` | Change one plan: fields, regions, new name, base mapping | phase:edit | FR-10 to FR-13 |
| 19 | `GET /v1/offering-carriers` | Carriers, optional scope; `include=nameHistory,planCount` | read (all) | FR-08, FR-46 |
| 20 | `POST /v1/offering-carriers` | Create | phase:edit | FR-08 |
| 21 | `GET /v1/offering-carriers/{id}` | One carrier; `include=nameHistory,availability` | read (all) | FR-08 |
| 22 | `PATCH /v1/offering-carriers/{id}` | Rename or remap | phase:edit | FR-08 |
| 23 | `POST /v1/offering-carriers/{id}/availability` | Add a ZIP row | phase:edit | FR-08 |
| 24 | `DELETE /v1/offering-carriers/{id}/availability/{availabilityId}` | Remove a ZIP row | phase:edit | FR-08 |
| 25 | `GET /v1/benefit-types` | Benefit types (with setup marks) | read (all) | FR-07 |
| 26 | `POST /v1/benefit-types` | Create a BSS benefit type (v1.1: `setupRequestId`, code and name required) | phase:edit | FR-07 |
| 27 | `PATCH /v1/benefit-types/{code}` | Map or unmap | phase:edit | FR-07, BR-08 |
| 28 | `GET /v1/{group}` | v1.2 (D-31): one configuration screen (cohorts, rule-sets, carrier-rules, bundles, disability-options, supplements) with its parent rows and their parts; every date with a status | read (all) | FR-15 to FR-19, FR-46 |
| 29 | `POST /v1/{group}` | Add a parent row (not supplements) | phase:edit | FR-15 to FR-19 |
| 30 | `PATCH /v1/{group}/{id}` | Change a parent row by the change rule | phase:edit | BR-03 |
| 31 | `DELETE /v1/{group}/{id}` | Delete a parent row from the plan-year start date, or an undated one | phase:edit | BR-03 |
| 32 | `POST /v1/{group}/{id}/end` | End a parent row and its parts | phase:edit | BR-02 |
| 33 | `POST /v1/{group}/{id}/{part}` | Add a part row (the parent comes from the URL) | phase:edit | FR-15 to FR-19 |
| 34 | `PATCH`, `DELETE /v1/{group}/{id}/{part}/{partId}`, `POST …/end` | Change, delete or end a part row; 404 when it is not the parent's | phase:edit | BR-02, BR-03 |
| 35 | `POST /v1/uploads?target=` | CSV upload (bundle plans, carrier availability; v1.1 base mappings) | phase:edit | FR-35, FR-13 |
| 36 | `GET /v1/offerings` | Home-page tiles and plan years | read (all) | FR-46 |
| 37 | `GET /v1/validation-rules` | Rule library | read (all) | FR-42 |
| 38 | `POST /v1/validation-rules` | Add a rule (DRAFT) | rule:write (Admin) | FR-42 |
| 39 | `GET /v1/validation-rules/{ruleId}` | One rule; `include=versions` | read (all) | FR-42 |
| 40 | `PATCH /v1/validation-rules/{ruleId}` | New version, approve or retire | rule:write; rule:approve for APPROVED (Admin, not the author) | FR-42 |
| 41 | `POST /v1/validation-rules/test-runs` | Test a saved rule or a draft | rule:write (Admin) | FR-42 |
| 42 | `GET /v1/audit-log` | History search | read (all) | FR-36, BR-12 |
| 43 | ~~`PATCH /v1/setups/{id}/going-away`~~ | v1.3: merged into `PATCH /v1/plans` with `goingAway: { action: CONFIRM, KEEP or RESET, reason }` | | FR-12, BR-07 |
| 44 | `DELETE /v1/offering-carriers/{id}` | v1.1: remove an offering carrier that nothing uses | phase:edit | FR-08 |

"read (all)" means `bss-setup:read`: Admin, CDM, Business and Viewer. "phase:edit" means `bss-setup:phase:edit`: Admin, CDM and Business. These match PRD section 4 row by row (checked in section 8).

## 4. Before and after, every current operation

Outcome:
- **Kept**: same method and path.
- **Kept, changed**: same resource with a small path or body change.
- **Merged into #n**: the operation is gone, and the new operation n does the job.

No current behaviour is removed.

| # | Today | Outcome | After |
|---|---|---|---|
| 1 | `GET /v1/active-plans?quarter&asOf` | Merged into #16 | `GET /v1/plans?quarter=&asOf=&status=ACTIVE` (consumer scope; service accounts keep access) |
| 2 | `GET /v1/audit-log` | Kept | #42 |
| 3 | `GET /v1/benefit-types` | Kept | #25 |
| 4 | `POST /v1/benefit-types` | Kept | #26 |
| 5 | `PATCH /v1/benefit-types/{code}/mapping` | Kept, changed | #27 `PATCH /v1/benefit-types/{code}` (the mapping is a field) |
| 6 | `POST /v1/bundle-plans/upload` | Merged into #35 | `POST /v1/uploads?target=bundle-plans` |
| 7 | `GET /v1/config-resources` | Kept, changed | #28, adds optional scope and `counts=true` |
| 8 | `GET /v1/live-offering?planYear` | Merged into #36 | `GET /v1/offerings?planYear=` (`tiles`) |
| 9 | `GET /v1/live-offering/years` | Merged into #36 | `GET /v1/offerings` (`availableYears`, `defaultYear`) |
| 10 | `GET /v1/live-offering/{exchange}/{quarter}/{planYear}/carriers` | Merged into #19 | `GET /v1/offering-carriers?exchange=&quarter=&planYear=&include=planCount` |
| 11 | `GET /v1/live-offering/{exchange}/{quarter}/{planYear}/config/{path}` | Merged into #29 | `GET /v1/{resource}?exchange=&quarter=&planYear=` |
| 12 | `GET /v1/live-offering/{exchange}/{quarter}/{planYear}/plans` | Merged into #16 | `GET /v1/plans?exchange=&quarter=&planYear=&include=carrier,regions,baseMapping&search=` |
| 13 | `GET /v1/offering-carriers` | Kept, changed | #19, adds scope and includes; `names` becomes `include=nameHistory` |
| 14 | `POST /v1/offering-carriers` | Kept | #20 |
| 15 | `POST /v1/offering-carriers/availability/upload` | Merged into #35 | `POST /v1/uploads?target=carrier-availability` |
| 16 | `GET /v1/offering-carriers/{id}` | Kept, changed | #21, adds includes |
| 17 | `PATCH /v1/offering-carriers/{id}` | Kept | #22 |
| 18 | `GET /v1/offering-carriers/{id}/availability?asOf` | Merged into #21 | `GET /v1/offering-carriers/{id}?include=availability&asOf=` |
| 19 | `POST /v1/offering-carriers/{id}/availability` | Kept | #23 |
| 20 | `DELETE /v1/offering-carriers/{id}/availability/{availabilityId}` | Kept | #24 |
| 21 | `GET /v1/renewal-windows` | Kept | #1 |
| 22 | `POST /v1/renewal-windows` | Kept | #2 |
| 23 | `PATCH /v1/renewal-windows/{id}` | Kept | #3 |
| 24 | `GET /v1/setups` | Kept | #4 |
| 25 | `POST /v1/setups` | Kept | #5 |
| 26 | `GET /v1/setups/{id}` | Kept, changed | #6; `loadSummary` and `goingAwayPlans` move behind `include` (C-1) |
| 27 | `POST /v1/setups/{id}/approve` | Merged into #7 | `{ "event": "APPROVE" }` |
| 28 | `GET /v1/setups/{id}/base-mappings` | Merged into #16 | `GET /v1/plans?setupRequestId=&classification=NEW&include=baseMapping` |
| 29 | `PATCH /v1/setups/{id}/base-mappings/{planCode}` | Merged into #18 | `PATCH /v1/plans/{code}?setupRequestId=` with `baseMapping` |
| 30 | `GET /v1/setups/{id}/bpl-carriers` | Kept | #12 |
| 31 | `POST /v1/setups/{id}/cancel` | Merged into #7 | `{ "event": "CANCEL", "reason": … }`; the cancel report is at #8 `cancel` |
| 32 | `GET /v1/setups/{id}/cancel-report` | Merged into #8 | `GET .../reports/cancel` |
| 33 | `GET /v1/setups/{id}/checks?phase` | Merged into #8 | `GET .../reports/checks?phase=` |
| 34 | `GET /v1/setups/{id}/going-away` | Merged into #6 | `GET /v1/setups/{id}?include=goingAway` |
| 35 | `POST /v1/setups/{id}/going-away` | Kept | #9 |
| 36 | `DELETE /v1/setups/{id}/going-away/{planCode}` | Kept | #11 (path variable named `code`, same value) |
| 37 | `PATCH /v1/setups/{id}/going-away/{planCode}` | Kept | #10 |
| 38 | `POST /v1/setups/{id}/issues/resolve` | Merged into #7 | `{ "event": "RESOLVE_ISSUE", "issueId": …, "reason": … }` |
| 39 | `GET /v1/setups/{id}/phase-history` | Merged into #6 | `GET /v1/setups/{id}?include=phaseHistory` |
| 40 | `POST /v1/setups/{id}/phases/{phase}/complete` | Merged into #7 | `{ "event": "COMPLETE_PHASE", "phase": "P03" }` |
| 41 | `GET /v1/setups/{id}/plans` | Merged into #16 | `GET /v1/plans?setupRequestId=&classification=&unresolved=` |
| 42 | `POST /v1/setups/{id}/plans/assign-carrier` | Merged into #17 | `PATCH /v1/plans?setupRequestId=` with `{ planCodes, changes: { offeringCarrierId } }` |
| 43 | `PATCH /v1/setups/{id}/plans/{planCode}` | Merged into #18 | `PATCH /v1/plans/{code}?setupRequestId=` |
| 44 | `PUT /v1/setups/{id}/plans/{planCode}/new-name` | Merged into #18 | `PATCH /v1/plans/{code}?setupRequestId=` with `newName` |
| 45 | `GET /v1/setups/{id}/preview` | Merged into #8 | `GET .../reports/preview` |
| 46 | `POST /v1/setups/{id}/re-pull` | Merged into #7 | `{ "event": "RE_PULL" }` |
| 47 | `GET /v1/setups/{id}/reconciliation-report` | Merged into #8 | `GET .../reports/reconciliation` |
| 48 | `POST /v1/setups/{id}/retry` | Merged into #7 | `{ "event": "RETRY" }` |
| 49 | `POST /v1/setups/{id}/return` | Merged into #7 | `{ "event": "RETURN", "targetPhase": …, "reason": … }` |
| 50 | `GET /v1/setups/{id}/validation-report` | Merged into #8 | `GET .../reports/validation` |
| 51 | `GET /v1/setups/{id}/validation-runs` | Kept | #13 |
| 52 | `POST /v1/setups/{id}/validation-runs` | Kept | #14 |
| 53 | `GET /v1/validation-rules` | Kept | #37 |
| 54 | `POST /v1/validation-rules` | Kept | #38 |
| 55 | `POST /v1/validation-rules/test?setupRequestId` | Merged into #41 | `POST /v1/validation-rules/test-runs` with `{ setupRequestId, draft }` |
| 56 | `PUT /v1/validation-rules/{ruleId}` | Merged into #40 | `PATCH /v1/validation-rules/{ruleId}` with definition fields |
| 57 | `POST /v1/validation-rules/{ruleId}/approve` | Merged into #40 | `PATCH` with `{ "status": "APPROVED" }` (second-Admin rule kept) |
| 58 | `POST /v1/validation-rules/{ruleId}/retire` | Merged into #40 | `PATCH` with `{ "status": "RETIRED" }` |
| 59 | `POST /v1/validation-rules/{ruleId}/test-run?setupRequestId` | Merged into #41 | `POST /v1/validation-rules/test-runs` with `{ setupRequestId, ruleId }` |
| 60 | `GET /v1/validation-rules/{ruleId}/versions` | Merged into #39 | `GET /v1/validation-rules/{ruleId}?include=versions` |
| 61 | `GET /v1/validation-runs/{runId}` | Kept | #15 |
| 62 | `GET /v1/{resource}` | Kept, changed | #29, adds the quarter scope; unknown filters give 400 |
| 63 | `POST /v1/{resource}` | Kept | #30 |
| 64 | `DELETE /v1/{resource}/{id}` | Kept | #33 |
| 65 | `GET /v1/{resource}/{id}` | Kept | #31 |
| 66 | `PATCH /v1/{resource}/{id}` | Kept | #32 |
| 67 | `POST /v1/{resource}/{id}/end` | Kept | #34 (C-4) |

Totals: 26 Kept, 6 Kept with changes, 35 Merged. 0 Removed.

## 5. Endpoints that are not a plain collection or item, and why

| Endpoint | Reason (principle 4) |
|---|---|
| `POST /v1/setups/{id}/transitions` | Your decision of 28-Nov-2026. A state change is not a field change: it has guards (TDD 8.1.2), checks and side effects such as activation and removal of data. |
| `GET /v1/setups/{id}/reports/{kind}` | **Performance profile.** `checks` and `preview` can run the rule engine, which takes seconds on the read-only datasource with a 30-second limit per rule. The stored reports are large. The setup itself is polled by the UI and must stay cheap, so these are not includes on the setup (this changes the target map; see 6.2). |
| Going-away sub-collection (`POST`, `PATCH /{code}`, `DELETE /{code}`) | **A different resource with its own rules.** It is a list on the setup (JSON in `setup_request.going_away_plans`), with a reason required for KEPT and MANUAL. See C-3 for the alternatives. |
| v1.1: `PATCH /v1/setups/{id}/going-away` (bulk) | Principle 3, as `PATCH /v1/plans`: the Going away view decides up to 50 or more plans at once. One request is one transaction and one write of the JSON list; 50 item PATCHes took 3.5 s, could fail half way and rewrote the list 50 times (design DD-7). |
| v1.1: `DELETE /v1/offering-carriers/{id}` | Same resource, a new method. Removal is not a field change, and it is refused while any data refers to the carrier (design DD-9). |
| `GET /v1/setups/{id}/bpl-carriers` | **A different resource.** BPL carriers exist only in a setup's BPL snapshot (the setup's data copy), so there is no other scope to put in a parameter. The path is unchanged, so the UI needs no change. |
| Validation runs (`.../validation-runs`, `/validation-runs/{runId}`) | Unchanged. A run is a stored resource of its own, and starting a run has its own permission (`validation:run`). |
| `PATCH /v1/plans` (bulk) | Principle 3: the UI assigns a carrier to many plans at once, in one transaction (all or none). |
| Availability sub-collection (`POST`, `DELETE /{availabilityId}`) | **A different resource.** Each row belongs to one carrier and is not tied to a cohort. Each change re-runs the carrier suggestion for unresolved plans (BR-09). See C-5. |
| `POST /v1/{resource}/{id}/end` | Ending a row also ends its child rows (for example, ending a bundle ends its bundle plans). That makes it an action, not a field change. See C-4. |
| `POST /v1/uploads?target=` | **Consistency and performance profile.** The request is multipart, processes many rows in one call and gives a result per row, or a CSV file. It uses its own path because availability is not a configuration table, and `/v1/{resource}/upload` would clash with `/v1/{resource}/{id}`. |
| `GET /v1/offerings` | **The response is mostly new fields:** status, counts and the activating setup per exchange and OE quarter, plus the plan years to choose from. It is a read model across exchanges. |
| `POST /v1/validation-rules/test-runs` | **Performance profile and a different response.** It runs SQL read-only (up to 30 seconds), returns rows rather than a rule, and stores nothing. |
| `GET /v1/config-resources` | **A different resource:** metadata about the tables, not rows. `counts=true` replaces the 17 calls the section tabs make today. |

### 5.1 Transitions: events, permissions and errors

| Event | Body | Permission (roles) | State guard (TDD 8.1.2) | Success |
|---|---|---|---|---|
| COMPLETE_PHASE | `phase`: P02, P03 or P04 | phase:complete (Admin, CDM, Business) | MAPPING, CONFIGURING or RETURNED; phases in order | 200 setup |
| APPROVE | none | request:approve (CDM, Business), not the creator (BR-10) | AWAITING_APPROVAL; BPL unchanged | 202 setup (ACTIVATING) |
| RETURN | `targetPhase`: P02, P03 or P04, and `reason` | request:approve (CDM, Business) | AWAITING_APPROVAL | 200 setup (RETURNED) |
| RETRY | none | request:admin (Admin) | FAILED | 200 setup (PENDING or ACTIVATING) |
| CANCEL | `reason` | request:admin (Admin) | any status except IN_PROGRESS, ACTIVATING, COMPLETED, CANCELLED | 200 setup (CANCELLED) |
| RE_PULL | none | request:admin (Admin) | MAPPING, CONFIGURING, RETURNED, AWAITING_APPROVAL | 200 setup (MAPPING, P03) |
| RESOLVE_ISSUE | `issueId` and `reason` | request:admin (Admin) | an open load issue exists | 200 setup |

Errors, kept from today:

| HTTP | Code | When |
|---|---|---|
| 400 | `validation-failed` | Unknown event, or a missing or extra field |
| 400 | `reason-required` | RETURN, CANCEL or RESOLVE_ISSUE without a reason |
| 403 | `forbidden` | The role does not allow the event |
| 403 | `approver-is-creator` | The creator tries to approve |
| 404 | `not-found` | Unknown setup |
| 409 | `invalid-transition` | The state does not allow the event |
| 409 | `phase-out-of-order` | A later phase is completed before the current one |
| 409 | `bpl-changed` | APPROVE after BPL changed since the pull |
| 422 | `exit-checks-failed` | A blocking check failed; `checks` lists the failures |
| 423 | `edits-locked` | The setup is AWAITING_APPROVAL or ACTIVATING |
| 503 | `bpl-unavailable` | RETRY or RE_PULL cannot read BPL |

## 6. Where this differs from the target map, and why

| # | Target map said | Contract does | Why |
|---|---|---|---|
| 6.1 | `GET /v1/carriers` | Keeps `/v1/offering-carriers` | The PRD separates a **BPL carrier** (company level) from an **offering carrier** (region level), BR-09. A bare "carriers" path would sit next to `bpl-carriers` and invite confusion. Keeping the path also avoids a needless UI change. |
| 6.2 | `include=checks,preview` on the setup | `GET .../reports/checks?phase=` and `.../reports/preview` | Both can run the rule engine (seconds). The setup GET is polled while a setup loads or activates, so it must never run validation. |
| 6.3 | `GET /v1/setups/{id}?include=goingAway` plus going-away writes | Same, and adds `include=loadSummary` | Today the setup body always carries the full load summary, which holds a classification entry for every plan (around 850). Making it an include keeps the list and the polling light (C-1). |
| 6.4 | `POST /v1/{table}/upload` | `POST /v1/uploads?target=` | Carrier availability is not a configuration table, and `/v1/{resource}/upload` is ambiguous with `/v1/{resource}/{id}` in OpenAPI and in Spring routing. The catalog now tells the UI which tables accept a CSV (`uploadTarget`). |
| 6.5 | `GET /v1/plans` with `exchange` + `quarter` + `planYear` | Also accepts `quarter` + `asOf` without `planYear` | This scope keeps today's consumer read (`/active-plans`, FR-30): active plans of a quarter on any date, read only from the active-plan view. Service accounts are limited to it (C-6). |
| 6.6 | BPL carriers: path or parameter, architect's call | Keeps `/v1/setups/{id}/bpl-carriers` | BPL carriers exist only inside a setup's snapshot; a top-level path would always need `setupRequestId`. |
| 6.7 | Rules: `PATCH {status}` for approve and retire | Also merges `PUT /{ruleId}` into the same `PATCH` | A definition change is a field change too (principle 3). It still creates a new DRAFT version; approved versions are never edited. Sending definition fields and `status` together gives 400. |
| 6.8 | Availability: configuration table or sub-collection | Sub-collection for writes, read through `include=availability` | Recommended in C-5. |

## 7. Behaviour differences the implementation must handle

These are contract changes, not business changes. Each needs a matching UI change.

| # | Difference | Today | New |
|---|---|---|---|
| B1 | Load summary and going-away list on the setup | Always in the body | `include=loadSummary,goingAway` (C-1) |
| B2 | Carrier name history | Always sent, as `names` | `include=nameHistory`, field `nameHistory` |
| B3 | A renamed plan's new name | `renamedTo` in the plan list; `PUT .../new-name` | `newName`, both read and write |
| B4 | Response of a rename | `LoadSummary` | The `Plan` (the UI ignores the response today) |
| B5 | Response of CANCEL | `CancelReport` | The setup; the report is at `reports/cancel` |
| B6 | Live plan's carrier and base plan | `carrierId`, `carrierName`, `basePlanCode` | `offeringCarrierId` plus `include=carrier,baseMapping` |
| B7 | Live carrier | `carrierId`, `name`, `planCount` | `OfferingCarrier` with `id`, `name` and `include=planCount` |
| B8 | Consumer active plans | Plain array | Paged (`size` up to 1000). Downstream consumers must page; C-6 |
| B9 | Unknown filter on configuration lists | Silently ignored | 400 |
| B10 | Rule list item | `RuleView` | `ValidationRule` (same fields plus optional `versions`) |
| B11 | Rule change | `PUT` with the full definition | `PATCH` with only the fields that change |
| B12 | Issue identifier | None; resolve takes `code` and `planCode` | Server-given `Issue.id` = `<code>:<planCode>`, sent as `issueId` (C-2) |
| B13 | Catalog | Columns only | Adds `uploadTarget`, and `rowCount` with `counts=true` |
| B14 | Live offering years and tiles | Two calls | One call, `GET /v1/offerings` |

## 8. Checks against the Done-when list

### 8.1 Every UI call maps to the new contract

There are 56 methods in `apps/ui-hw-bss-datasetup/src/app/core/api/*.api.ts`.

| UI method | New operation |
|---|---|
| `ActivePlanApi.list` | #16 `GET /v1/plans?quarter&asOf&status=ACTIVE` |
| `AuditApi.search` | #42 unchanged |
| `BenefitTypeApi.list` / `map` | #25 unchanged / #27 `PATCH /v1/benefit-types/{code}?setupRequestId` |
| `CarrierApi.list` | #19 `GET /v1/offering-carriers?bplCarrier&include=nameHistory` |
| `CarrierApi.create` / `change` | #20 / #22 unchanged |
| `SetupRequestApi.get` with `include=carrierMapping` | #12 unchanged |
| `CarrierApi.availability` | #21 `GET /v1/offering-carriers/{id}?include=availability&asOf` |
| `CarrierApi.addAvailability` / `removeAvailability` | #23 / #24 unchanged |
| `CarrierApi.uploadAvailability` | #35 `POST /v1/uploads?target=carrier-availability` |
| `ConfigurationApi.read` | #28 (v1.2: replaces `catalog` and the per-table `rows`) |
| `ConfigurationApi.create` / `change` / `remove` / `end` | #29 / #30 / #31 / #32 |
| `ConfigurationApi.createPart` / `changePart` / `removePart` / `endPart` | #33 / #34 |
| `ConfigurationApi.uploadBundlePlans` | #35 `POST /v1/uploads?target=bundle-plans` |
| `RenewalWindowApi.list` / `create` / `changeDates` | #1 / #2 / #3 unchanged |
| `RuleApi.list` / `create` | #37 / #38 |
| `RuleApi.versions` | #39 `?include=versions` |
| `RuleApi.change` / `approve` / `retire` | #40 PATCH (definition / `status: APPROVED` / `status: RETIRED`) |
| `RuleApi.testDraft` / `testSaved` | #41 with `draft` / `ruleId` |
| `SetupPlanApi.plans` | #16 `GET /v1/plans?setupRequestId&classification&unresolved&page&size` |
| `SetupPlanApi.changePlan` / `rename` / `changeBaseMapping` | #18 `PATCH /v1/plans/{code}?setupRequestId` (fields / `newName` / `baseMapping`) |
| `SetupPlanApi.assignCarrier` | #17 `PATCH /v1/plans?setupRequestId` |
| `SetupPlanApi.addGoingAway` / `decide` / `removeGoingAway` | #9 / #10 / #11 unchanged (v1.1: #9 takes `planCodes`; new methods for #43 bulk decide, #44 carrier removal, #26 benefit-type create, #35 `base-mappings` and #8 `checks` follow in slices U2 to U6) |
| `SetupPlanApi.baseMappings` | #16 `GET /v1/plans?setupRequestId&classification=NEW&include=baseMapping&size=1000` |
| `SetupRequestApi.list` / `create` | #4 / #5 unchanged |
| `SetupRequestApi.get` | #6 with `include=loadSummary,goingAway` where the page needs them |
| `SetupRequestApi.phaseHistory` | #6 `?include=phaseHistory` |
| `SetupRequestApi.completePhase` / `approve` / `returnTo` / `retry` / `cancel` / `rePull` / `resolveIssue` | #7 transitions |
| `SetupRequestApi.preview` / `reconciliationReport` / `cancelReport` | #8 `reports/preview` / `reports/reconciliation` / `reports/cancel` |
| `ValidationApi.run` / `runs` / `detail` | #14 / #13 / #15 unchanged |

All 56 methods map. The UI does not call the live-offering endpoints yet. The home page will use #36, then #16, #19 and #29 with the quarter scope.

### 8.2 Every PRD FR with an API today is still covered

| FR | Operations |
|---|---|
| FR-01 | #1 to #3 |
| FR-02, FR-03 | #4 to #6 |
| FR-05, FR-06 | #6 `include=loadSummary` (issues), #7 RESOLVE_ISSUE |
| FR-07 | #25 to #27 |
| FR-08 | #12, #19 to #24, #35 |
| FR-09, FR-14, FR-20, FR-21, FR-22 | #7 COMPLETE_PHASE (422 with the failed checks), #8 `checks` |
| FR-10 to FR-13 | #16 to #18, #9 to #11 |
| FR-15 to FR-19 | #28 to #35 |
| FR-23 | 423 on every setup write |
| FR-24, FR-25 | #7, #8 `validation`, `preview` |
| FR-26, FR-27 | #7 APPROVE, RETURN |
| FR-28, FR-29, FR-31 | system steps after APPROVE; #7 RETRY; #8 `reconciliation` |
| FR-30 | #16, consumer scope |
| FR-32 to FR-34 | #7 RETRY, CANCEL, RE_PULL; #8 `cancel` |
| FR-35 | #35 |
| FR-36 | #42, #6 `include=phaseHistory` |
| FR-40, FR-41 | #13 to #15 |
| FR-42 | #37 to #41 |
| FR-46 | #36, plus #16, #19 and #29 with the quarter scope |

FR-39 (notifications), FR-43 to FR-45 (comparison lines) and FR-37 and FR-38 (migration) have no API in today's code. They are not added here; see finding F1.

### 8.3 Roles match PRD section 4

| PRD action | Roles in PRD | Operations and `x-roles` |
|---|---|---|
| Open or change a renewal window | Admin | #2, #3: ADMIN |
| Create a setup request | Admin, CDM | #5: ADMIN, CDM |
| Work in Phases 02 to 04 and mark a phase complete | Admin, CDM, Business | phase:edit writes, #7 COMPLETE_PHASE: ADMIN, CDM, BUSINESS |
| Approve or return (not one they created) | CDM, Business | #7 APPROVE and RETURN: CDM, BUSINESS; `approver-is-creator` |
| Retry, cancel, re-pull | Admin | #7 RETRY, CANCEL, RE_PULL (and RESOLVE_ISSUE): ADMIN |
| View setups, previews, reports and history | all four | every GET: ADMIN, CDM, BUSINESS, VIEWER |

The following are not rows in PRD section 4. They follow TDD 14.4 and today's code:
- Running validation (Admin, CDM, Business).
- The rule library: Admin, with a second Admin to approve (FR-42).
- The service-account read of active plans.

## 9. Examples

### 9.1 Plans of a setup with includes

```http
GET /api-bs-hw-bss-datasetup/v1/plans?setupRequestId=1042&classification=NEW&unresolved=true&include=carrier,baseMapping&page=0&size=50
```
```json
{
  "content": [
    {
      "code": "KP-2201", "openEnrollmentQuarter": "Q1", "name": "Kaiser HMO Gold 2027",
      "benefitTypeCode": "MED", "offeringCarrierId": null, "situs": "CA",
      "planCategoryCode": null, "widelyAvailable": false, "bundleExclusive": false, "associatedPlanCode": null,
      "effectiveDate": "2027-01-01", "endDate": "9999-12-31", "setupRequestId": 1042, "status": "PENDING",
      "classification": "NEW", "newName": null, "bplCarrier": "Kaiser Permanente", "suggestionSource": "UNRESOLVED",
      "carrier": null,
      "baseMapping": { "basePlanCode": "KP-HMO-G", "offeringCarrierId": null,
                       "basePlanDescription": "Kaiser HMO Gold", "offeringPlanDescription": "Kaiser HMO Gold 2027",
                       "effectiveDate": "2027-01-01" }
    }
  ],
  "page": { "size": 50, "number": 0, "totalElements": 2, "totalPages": 1 }
}
```
The same call with `include=foo` gives 400 `validation-failed` ("Unknown include foo; allowed: carrier, regions, baseMapping, nameHistory").

### 9.2 Home-page tiles

```http
GET /api-bs-hw-bss-datasetup/v1/offerings?planYear=2027
```
```json
{
  "planYear": 2027,
  "availableYears": [2026, 2027],
  "defaultYear": 2026,
  "tiles": [
    { "exchange": "TN-III", "quarter": "Q1", "planYear": 2027, "status": "LIVE",
      "planYearStartDate": "2027-01-01", "planYearEndDate": "2027-12-31",
      "counts": { "plans": 852, "carriers": 14, "bundles": 9, "rules": 31 },
      "activation": { "setupRequestId": 1042, "approvedBy": "mlee",
                      "approvedAt": "2026-11-12T16:02:09Z", "activatedAt": "2026-11-12T16:03:54Z" } },
    { "exchange": "TN-III", "quarter": "Q2", "planYear": 2027, "status": "IN_SETUP",
      "planYearStartDate": null, "planYearEndDate": null, "counts": null, "activation": null },
    { "exchange": "TN-IV", "quarter": "8Y", "planYear": 2027, "status": "NOT_SET_UP",
      "planYearStartDate": null, "planYearEndDate": null, "counts": null, "activation": null }
  ]
}
```
Opening the TN-III Q1 tile:
- `GET /v1/plans?exchange=TN-III&quarter=Q1&planYear=2027&include=carrier,regions,baseMapping`
- `GET /v1/offering-carriers?exchange=TN-III&quarter=Q1&planYear=2027&include=planCount`
- `GET /v1/config-resources?exchange=TN-III&quarter=Q1&planYear=2027&counts=true`

The same calls for Q2 give 404, because that quarter is in setup (BR-06).

The setup IDs, users and plan counts in these examples are illustrations taken from the TDD 8.4 examples (setup 1042: 40 new + 812 continuing). They are not real figures.

### 9.3 One transition

```http
POST /api-bs-hw-bss-datasetup/v1/setups/1042/transitions
Content-Type: application/json

{ "event": "COMPLETE_PHASE", "phase": "P03" }
```
Success, `200 OK`:
```json
{ "id": 1042, "status": "CONFIGURING", "currentPhase": "P04", "exchange": "TN-III",
  "openEnrollmentQuarter": "Q1", "planYear": 2027, "planYearStartDate": "2027-01-01", "planYearEndDate": "2027-12-31",
  "createdBy": "jdoe", "createdAt": "2026-11-02T14:05:11Z", "attemptNo": 1 }
```
Blocking check failed, `422 Unprocessable Entity`, `application/problem+json`:
```json
{ "type": "urn:bss-setup:error:exit-checks-failed", "title": "The phase cannot be completed", "status": 422,
  "detail": "Phase P03 has 1 blocking failure",
  "checks": [ { "checkId": "PLN-01", "severity": "BLOCKING", "result": "FAIL", "rowCount": 2,
                "rows": [ { "planCode": "KP-2201" }, { "planCode": "KP-2202" } ],
                "fix": "Assign an offering carrier to each plan" } ] }
```
Sending `{ "event": "APPROVE" }` while the setup is CONFIGURING gives `409 invalid-transition`.

### 9.4 A configuration table in the quarter scope

```http
GET /api-bs-hw-bss-datasetup/v1/bundle-plans?exchange=TN-III&quarter=Q1&planYear=2027&bundleId=17
```
```json
[
  { "id": 5531, "bundleId": 17, "offeringCarrierId": 31, "baseBenefitPlanCode": "KP-HMO-G", "benefitTypeCode": "MED",
    "effectiveDate": "2027-01-01", "endDate": "9999-12-31", "continues": false },
  { "id": 4410, "bundleId": 17, "offeringCarrierId": 31, "baseBenefitPlanCode": "KP-PPO-S", "benefitTypeCode": "MED",
    "effectiveDate": "2026-01-01", "endDate": "9999-12-31", "continues": true }
]
```
In this example, audit columns are left out.

Behaviour of this call:
- Rows are those of the quarter's cohort, in effect on the quarter's plan-year start date.
- `asOf` is not allowed in this scope.
- `bundleId` is a column filter. An unknown filter name, such as `bundle=17`, gives 400.

## 10. Open choices

| # | Choice | Options | Recommendation |
|---|---|---|---|
| C-1 | Load summary and going-away list on the setup | (a) Behind `include` (as written). (b) Always in the body, as today. | **(a).** Lists and polling stay light. The UI asks for them on the pages that need them. |
| C-2 | How `RESOLVE_ISSUE` names the issue | (a) Server-given `Issue.id` = `<code>:<planCode>`, sent as `issueId` (as written; keeps your decided body shape). (b) Send `issueCode` + `planCode` instead of `issueId`. (c) Store issues as rows with a numeric id (data model change). | **(a).** No data model change. The client never builds the id itself. Move to (c) only if issues ever get a lifecycle of their own. |
| C-3 | Going-away writes | (a) Sub-collection, 3 operations (as written). (b) Fold into `PATCH /v1/setups/{id}` with the whole `goingAwayPlans` list. (c) A `goingAway` field on `PATCH /v1/plans/{code}`. | **(a).** (b) replaces the whole list, so two users can overwrite each other, and audit per decision is harder. (c) saves 3 operations but adds a third kind of field to plan PATCH; keep it as a later simplification. |
| C-4 | End a configuration row | (a) Keep `POST /{id}/end` (as written). (b) Fold into `DELETE`: the server ends a row already in effect and deletes a row that starts on the plan-year start date (they never apply to the same row). | **(a)** for now. Ending cascades to child rows, and the UI shows "End" and "Delete" as different actions with different confirmations. (b) saves one operation, and is safe if the UI drops one of the two buttons. |
| C-5 | Carrier availability | (a) Sub-collection for writes, `include=availability` for reads (as written). (b) A configuration table `carrier-availabilities` in the generic catalog. | **(a).** (b) saves 2 operations but needs three hooks in the generic engine: re-running the carrier suggestion (BR-09), the state-code-to-id lookup, and ZIP checks. Availability is also Phase 02 (Benefit types and carriers) data and is not tied to a cohort. |
| C-6 | Downstream (consumer) read of active plans | (a) Part of `GET /v1/plans`, with service accounts limited to the consumer scope (as written). (b) Keep a separate `GET /v1/active-plans` as the published consumer contract. | **(a)**, provided no downstream product calls `/active-plans` yet (please confirm). If one does, choose (b) for one release and retire it after the side-by-side comparison (FR-37). |
| C-7 | Further reduction toward 30 operations | Take C-3 (c), C-4 (b) and C-5 (b): 42 becomes 36. | **Stop at 42.** Every remaining operation has a stated reason, and the extra steps each add rules to an existing endpoint. |

## 11. Findings outside this work order

These are for the tech lead. Nothing here was changed.

| # | Finding | Evidence |
|---|---|---|
| F1 | TDD 8.2 rows 19 (`/validation-runs/{runId}/results?format=csv`) and 20 (`/setups/{id}/comparisons`) have no code. FR-41 asks for CSV download of results; FR-43 and FR-44 ask for comparison lines. | No controller maps them; `openapi-current.yaml` has neither |
| F2 | TDD 8.2 says "OpenAPI 3.0"; the code and this contract are 3.1. | TDD 8.2 header |
| F3 | TDD 8.5 says uploads over 10 MB are rejected; the code rejects over 5 MB. | `UploadServiceImpl.java:123` |
| F4 | TDD 8.2 row 13 says `/bpl-carriers?setupRequestId=`, and row 14 says `/base-plan-mappings`. The code has `/setups/{id}/bpl-carriers` and `/setups/{id}/base-mappings`. The new rows in the handover fix both. | TDD 8.2; `CarrierController`, `PlanMappingController` |
| F5 | TDD 14.4 says `PATCH /validation-rules`; the code has `PUT`. This contract uses PATCH. | `RuleController.java` |
| F6 | The configuration list in the setup scope is not filtered by the setup's cohort. It returns every cohort's rows in effect on the plan-year start date unless a column filter is given. That may be intended, but it is not written in the TDD. | `ConfigResourceServiceImpl.list` (lines 57 to 63) |
| F7 | The TDD 8.1.5 optimistic lock (409 `stale-update` on `updatedAt`) is not visible in any request body today. No `updatedAt` or `If-Match` is sent. | `openapi-current.yaml` |

## 12. Change log

### v1.1, 29-Nov-2026 (WO-11): Phase 02 and 03 redesign

Source: the approved mock `docs/ui-mock/plan-mapping.html` and the options the user took (decisions D-27 and D-28). Design: `docs/design/Benefit types, carriers and plan mapping.md` sections 3 and 5. Lint: Redocly, valid, no errors, no warnings. **44 operations, 29 paths** (two new methods on existing paths; no new path, D-25).

| # | Operation or schema | Change | Design ref | Decision | Breaking for today's UI |
|---|---|---|---|---|---|
| 1 | `PATCH /v1/setups/{id}/going-away` (#43, `decideGoingAwayPlans`) | New method: `GoingAwayBulkDecision { planCodes, decision, reason }`, all or nothing; 400 `reason-required` for KEPT without a reason; 404 lists unknown codes in `plans` | A1 | DD-7 a | No (new) |
| 2 | `POST /v1/setups/{id}/going-away` (#9) | `GoingAwayCreate` takes `planCodes[]` instead of `planCode`; all or nothing; 409 `duplicate` and 400 list the plans in `plans` | A2 | DD-7 a | **Yes**: `SetupPlanApi.addGoingAway` changes in the same slice (U3) |
| 3 | `PATCH /v1/setups/{id}/going-away/{code}` (#10) | PENDING accepted (reset), as the enum already said | A3 | DD-7 a | No |
| 4 | `GET /v1/setups/{id}/reports/{kind}` (#8) | `checks` documented for the blocker panel; P03 also runs the P02 rules | A5, X1 | DD-4 a | No |
| 5 | `CheckResult` | `checkId`, `description` and the row link keys (`planCode`, `bplCarrier`, `carrierId`, `benefitTypeCode`) documented | A4 | — | No |
| 6 | `PATCH /v1/plans` (#17), `PlanBulkChange`, new `BaseMappingBulkChange` | `changes` takes `offeringCarrierId`, `baseMapping { basePlanCode, basePlanDescription }`, or both; all or nothing; new plans only | G2 | DD-10 b | No (`changes` was required to hold `offeringCarrierId`; it still may) |
| 7 | `POST /v1/uploads` (#35) | New `target=base-mappings`: columns `plan_code`, `base_plan_code`, `base_plan_description`; new plans of the setup only; per-row ACCEPTED, SKIPPED or REJECTED | G1 | DD-10 b | No |
| 8 | `DELETE /v1/offering-carriers/{id}` (#44, `removeOfferingCarrier`) | New method: 204; 409 `carrier-in-use` with `references` per table; 423; audited | A8 | DD-9 b | No (new) |
| 9 | `POST /v1/benefit-types` (#26), `BenefitTypeCreate` | `setupRequestId` required; `code` (2 to 10 capitals or digits) and `name` required | A7 | DD-2 b | No: no UI method calls it today (WO-02 A4) |
| 10 | `Plan` | New setup-scope field `previousBplCarrier` (continuing plan whose BPL carrier changed) | A9 (reduced) | DD-5 a | No (new field) |
| 11 | `Issue.code` | New code CARRIER_CHANGED, reported by BPL-05 as a warning | R3 | DD-5 a | No |
| 12 | `Problem` | New optional fields `plans` (codes that blocked an all-or-nothing request) and `references` (for `carrier-in-use`) | A1, A2, A8, G2 | — | No |
| 13 | Responses `Conflict` | Adds `carrier-in-use` | A8 | DD-9 b | No |

**Not in v1.1, on purpose:**
- Design A9 in full (a `carrierChanged` filter on `GET /v1/plans`, and `offeringCarrierId` accepted for continuing plans with a carrier change). It belongs to DD-5 b, which waits for a data-model review. The read-only `previousBplCarrier` is all DD-5 a needs, and DD-5 b can build on it.
- A bulk `DELETE` of manual going-away entries. "Remove from going away (n)" calls #11 once per entry; it is rare, and an entry removed by mistake can be added again with #9.
- A new error code for the TDD 8.5 catalogue other than `carrier-in-use`.

**For the TDD (tech lead):** add `carrier-in-use` (409) to 8.5, and the rows in the design document section 10.

## 13. v1.2: configuration groups (decision D-31, 30-Nov-2026)

The plan-year configuration was one resource per table: 17 resources behind `/v1/{resource}`, a catalog
(`/v1/config-resources`) and 17 sub-tabs. A cohort and its plan years, or a rule set and its flags and configs,
were separate resources and separate screens, and each screen switched between the new and the current plan year.

| Before (17 table resources) | After (6 groups) |
|---|---|
| cohorts, cohort-plan-years | `cohorts` with `planYears` |
| rule-sets, rule-flags, rule-configs | `rule-sets` with `flags`, `configs` |
| carrier-rules, carrier-rule-primaries | `carrier-rules` with `primaries` |
| bundles, cohort-bundles, bundle-plans, naics-default-bundles, bundle-disability-options, life-disability-default-plans | `bundles` with `plans`, `quarters`, `naicsDefaults`, `disabilityOptions`, `defaultPlans` |
| disability-options, disability-option-plans | `disability-options` with `plans` |
| excess-options, voluntary-plan-types | `supplements` (per rule set) with `excessOptions`, `voluntaryPlanTypes` |

- **One read per screen.** `GET /v1/{group}` returns the parent rows with their parts and the form metadata, so the
  catalog endpoint and the per-table reads are gone. One query per table; no N+1.
- **No current / new plan-year split.** The setup scope returns every row of the setup's cohort, on every date, with
  `status` ACTIVE, FUTURE or EXPIRED. The live (read-only) scope keeps the plan year's first-day view.
- **Writes under the parent.** `/v1/{group}/{id}/{part}/{partId}`; the service checks that the row belongs to the
  parent (404 otherwise). The change rule, validation and audit are unchanged and still run per table.
- **No data model change.** The tables, keys and migrations stay as they are.
- **Rule hints.** COH-02, RUL-03 and BUN-03 now name the grouped screens; the running database takes them through
  the four-eyes rule flow (`tools/apply-rule-changes.sh`).

## 14. v1.3: going-away and BPL carriers merged (decision D-32, 30-Nov-2026)

A review of every remaining endpoint for the same pattern as D-31 (one business thing spread over several APIs).

**Merged (5 operations and 3 paths removed):**

| Before | After | Why |
|---|---|---|
| `POST /setups/{id}/going-away` (end plans manually) | `PATCH /v1/plans` with `goingAway: { action: END, reason }` | Going-away plans are plans: they are already rows of `GET /v1/plans` (classification Going away) and the screen selects them in the same plan table. |
| `PATCH /setups/{id}/going-away` (bulk decide) | `PATCH /v1/plans` with `goingAway: { action: CONFIRM, KEEP or RESET, reason }` | Same bulk endpoint as carrier and base plan changes; all or nothing. |
| `PATCH /setups/{id}/going-away/{code}` | `PATCH /v1/plans/{code}` with `goingAway` | One plan, one endpoint. |
| `DELETE /setups/{id}/going-away/{code}` | `goingAway: { action: REMOVE }` on either plan endpoint | Also removes the N calls the screen made to remove several manual entries: now one request, all or nothing. |
| `GET /v1/setup-requests/{id}/bpl-carriers` | `GET /v1/setups/{id}?include=carrierMapping` | Data of the setup's own BPL snapshot, like `loadSummary` and `goingAway`, which are already includes. |

`goingAway` is sent on its own (with carrier or base plan changes it is a 400). The going-away list is still read with
`include=goingAway` and stored as before; rules, audit and the 409/400/404 answers are unchanged.

**Kept, with the reason:**

| Endpoints | Reason |
|---|---|
| Configuration groups (D-31) | Already merged. |
| `/offering-carriers/{id}/availability` (add, remove) | A sub-collection under its parent, the same shape as the D-31 parts; a carrier can have thousands of ZIP rows, so they are not sent with the carrier. |
| `/setups/{id}/validation-runs` and `/validation-runs/{runId}` | A stored resource with its own life (created by a run, read later, linked from reports). |
| `/setups/{id}/reports/{kind}` | Already one endpoint for five reports. |
| `/setups/{id}/transitions` | Already one endpoint for every workflow event. |
| `/validation-rules` (list, add, one, change) and `/validation-rules/test-runs` | Standard collection and item; a test run stores nothing and takes an unsaved draft, so it is not a rule change. |
| Renewal windows, setups, plans, offering carriers, benefit types, uploads, offerings, audit log | One resource each, already one list and one item endpoint. |

## 15. v1.4: names (decision D-33, 30-Nov-2026)

Names that a reader can understand, applied to the current contract:

| Before | After | Why |
|---|---|---|
| `/v1/setup-requests` (and everything under it) | `/v1/setups` | A setup is what the user works on; "setup request" is internal wording. |
| `include=bplCarriers` on the setup | `include=carrierMapping` | It is the mapping of BPL carriers to offering carriers, the data of the Carriers table. |
| `bplCarriers` (the list in the setup) | `carrierMappings` | One entry per BPL carrier. |
| `BplCarrier` (type) | `CarrierMapping` | Same as above. |
| `newPlans` | `newPlanCount` | Says it is a count. |
| `unresolvedPlans` | `newPlansWithoutCarrier` | Says what the number means. |
| `offeringCarriers` | `mappedOfferingCarriers` | Says which carriers are mapped. |

Sections 1 to 14 keep the names of the version they describe, except where the text was updated to the current names.
Database table names (`setup_request`) and Java class names (`SetupRequestController`) are unchanged; only the contract changed.
