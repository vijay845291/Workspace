# BSS Data Setup — API endpoints v2

Complete reference of all endpoints. The authoritative contract is `openapi-current.yaml`, auto-generated from the Spring Boot application. This document describes the logical structure and usage; use the OpenAPI spec for the exact schema and status codes.

| Field | Value |
|---|---|
| Status | **Built and running.** |
| Base path | `/api-bs-hw-bss-datasetup/v1/setup` |
| Operations | 109 on 69 paths, grouped by category |
| Examples | Taken from the running local database (setup #2, TN-III Q1 2026) unless marked otherwise |

| Category | Base path | Operations | Screens served |
|---|---|---|---|
| [A · Setup workflow](#a--setup-workflow) | `/v1/setup` | 10 | Setups list, Setup, Workflow, Load summary, Phase history |
| [B · Windows & Validation](#b--windows--validation) | `/v1/setup/windows`, `/v1/setup/validation` | 6 | Renewal windows, Validation checks, Reports |
| [C · Phase 02 — Benefit types](#c--phase-02--benefit-types) | `/v1/setup/benefit-types` | 2 | Benefit types mapping |
| [D · Phase 02 — Carriers](#d--phase-02--carriers) | `/v1/setup/carrier`, `/v1/setup/carrier-mapping` | 13 | Carriers, Availability, Carrier mapping |
| [E · Phase 03 — Plans](#e--phase-03--plans) | `/v1/setup/plan-mapping` | 10 | Plan mapping, New plans, Continuing, Going away |
| [F · Phase 04 — Configuration](#f--phase-04--configuration) | `/v1/setup/cohort`, `/v1/setup/rules`, `/v1/setup/bundle`, `/v1/setup/life-disability` | 57 | Cohorts, Rules, Bundles, Disability options, Supplements |
| [G · Live offering](#g--live-offering-read-only) | `/v1/setup/offering` | 3 | Live plans, Offerings, Active plans |
| [H · Library & admin](#h--library--admin) | `/v1/setup/validation-rules`, `/v1/setup/audit` | 8 | Validation rules, Audit log |

---

## Authoritative Reference

All endpoints are now organized under `/v1/setup` with category-specific sub-paths:
- **Setup workflow**: `/v1/setup` — creation, transitions, load summary
- **Windows & validation**: `/v1/setup/windows`, `/v1/setup/validation`
- **Benefit types**: `/v1/setup/benefit-types`
- **Carriers**: `/v1/setup/carrier`, `/v1/setup/carrier-mapping`
- **Plan mapping**: `/v1/setup/plan-mapping` — new, continue, going-away
- **Phase 04 config**: `/v1/setup/cohort`, `/v1/setup/rules`, `/v1/setup/bundle`, `/v1/setup/life-disability`, `/v1/setup/offering` (live)
- **Validation & audit**: `/v1/setup/validation-rules`, `/v1/setup/audit`

**For the complete, generated specification**, see [`openapi-current.yaml`](openapi-current.yaml), which is auto-generated from the Spring Boot application and always reflects the current API exactly.

---

## 0 · Conventions

Everything in this section applies to every endpoint. It is not repeated below.

### 0.1 Scope

Configuration and plan data exist on a timeline. Every read says which point of that timeline it wants,
with exactly one of these three groups. Two groups together, or an incomplete group, is `400`.

| Scope | Parameters | Means | Used by |
|---|---|---|---|
| Setup | `setupId` | The data of that setup's cohort, dated by its plan-year start date | Phase 02–05 screens |
| Quarter | `exchange` + `quarter` + `planYear` | The live quarter, as in effect on its plan-year start date. `404` unless the quarter is LIVE | Read-only screens |
| Consumer | `quarter` + `asOf` | Active rows on a date | Downstream services |

On **writes**, `setupId` is required and is not a filter: it supplies the effective date for the change,
the edit lock and the audit context.

### 0.2 Paging

Every collection takes `page` (0-based), `size` (default 50, max 1000) and `sort` (`field,asc|desc`).

```json
{
  "content": [],
  "page": { "number": 0, "size": 50, "totalElements": 1163, "totalPages": 24 }
}
```

### 0.3 Dated rows

Every configuration row carries these four fields. `effectiveTo: null` means open-ended.

```json
{
  "id": 42,
  "effectiveFrom": "2027-01-01",
  "effectiveTo": null,
  "status": "FUTURE"
}
```

`status`: `ACTIVE` in effect today · `FUTURE` starts later · `EXPIRED` already ended.

### 0.4 References

A reference to another object is always an object with the fields needed to display it.

```json
{
  "carrier": { "id": 8, "name": "Aetna Illinois" },
  "benefitType": { "code": "MED", "name": "Medical" },
  "cohort": { "id": 1, "quarter": "Q1" },
  "ruleSet": { "id": 1, "name": "Exchange rules" }
}
```

### 0.5 Concurrency

Single-item `GET` returns an `ETag`. `PATCH`, `PUT` and `DELETE` on an item require `If-Match` with that
value, and answer `412 Precondition Failed` if the row changed meanwhile.

### 0.6 Errors

RFC 7807. `type` is `urn:bss-setup:error:{code}`.

```json
{
  "type": "urn:bss-setup:error:validation-failed",
  "title": "Some fields are not valid",
  "status": 400,
  "detail": "Base plan B-AEIL-XX-1 is not in the base plan mapping",
  "instance": "/v1/bundles/1/plans",
  "errors": {
    "basePlanCode": "Base plan B-AEIL-XX-1 is not in the base plan mapping"
  }
}
```

| Status | Codes |
|---|---|
| 400 | `validation-failed`, `reason-required`, `carrier-not-allowed`, `upload-rejected` |
| 401 | no identity |
| 403 | `forbidden`, `approver-is-creator` |
| 404 | `not-found` |
| 409 | `window-not-open`, `scope-already-open`, `duplicate`, `carrier-in-use`, `invalid-transition`, `phase-out-of-order`, `bpl-changed` |
| 412 | `stale-update` (If-Match) |
| 422 | `exit-checks-failed` — body carries the failed `checks` |
| 423 | `edits-locked` — the setup is awaiting approval or activating |
| 503 | `bpl-unavailable` |

Every endpoint below can return `401`, `403` and `500`; these are not repeated per endpoint.

### 0.7 Permissions

| Short | Permission | Roles |
|---|---|---|
| `R` | `bss-setup:read` | Admin, CDM, Business, Viewer |
| `E` | `bss-setup:phase:edit` | Admin, CDM, Business |
| `W` | `bss-setup:window:write` | Admin |
| `C` | `bss-setup:request:create` | Admin, CDM |
| `V` | `bss-setup:validation:run` | Admin, CDM, Business |
| `RW` | `bss-setup:rule:write` | Admin |
| `RA` | `bss-setup:rule:approve` | Admin, not the author |
| `S` | `bss-setup:active-plans:read` | service accounts |

Writes in Phase 02–04 additionally require the setup to be editable: `423` while AWAITING_APPROVAL,
ACTIVATING, COMPLETED or CANCELLED.

---

## A · Setups and workflow

A setup is one exchange, one open-enrollment quarter and one plan year, moving through six phases.

### Setup object

```json
{
  "id": 2,
  "exchange": "TN-III",
  "quarter": "Q1",
  "planYear": 2027,
  "planYearStart": "2027-01-01",
  "planYearEnd": "2027-12-31",
  "status": "MAPPING",
  "currentPhase": "P03",
  "attemptNo": 1,
  "createdBy": "jdoe",
  "createdAt": "2026-11-30T06:24:41Z",
  "bplPulledAt": "2026-11-30T06:24:51Z",
  "approvedBy": null,
  "approvedAt": null,
  "activatedAt": null,
  "completedAt": null,
  "returnedToPhase": null,
  "returnReason": null,
  "failureCause": null
}
```

`status`: `PENDING`, `IN_PROGRESS`, `MAPPING`, `CONFIGURING`, `AWAITING_APPROVAL`, `ACTIVATING`,
`COMPLETED`, `RETURNED`, `FAILED`, `CANCELLED`.
`currentPhase`: `P01` to `P06`.

---

#### A1 · `GET /v1/setup` — list setups · `R`

| Parameter | In | Type | Notes |
|---|---|---|---|
| `exchange` | query | string | optional |
| `quarter` | query | string | optional |
| `planYear` | query | integer | optional |
| `status` | query | enum | optional |
| `page`, `size`, `sort` | query | | default sort `createdAt,desc` |

`200` — page of Setup.

```json
{
  "content": [
    {
      "id": 2,
      "exchange": "TN-III",
      "quarter": "Q1",
      "planYear": 2027,
      "planYearStart": "2027-01-01",
      "planYearEnd": "2027-12-31",
      "status": "MAPPING",
      "currentPhase": "P03",
      "attemptNo": 1,
      "createdBy": "jdoe",
      "createdAt": "2026-11-30T06:24:41Z",
      "bplPulledAt": "2026-11-30T06:24:51Z"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 2, "totalPages": 1 }
}
```

---

#### A2 · `POST /v1/setup` — create a setup · `C`

Needs an open renewal window for the scope (FR-02, BR-01).

```json
{ "exchange": "TN-III", "quarter": "Q1", "planYear": 2027 }
```

`201 Created` — the Setup object.
`409 window-not-open` · `409 scope-already-open`.

---

#### A3 · `GET /v1/setups/{id}` — one setup · `R`

`200` — the Setup object, with `ETag`. No `include` parameter: related data is A5, A6 and C1.

---

#### A4 · `POST /v1/setups/{id}/transitions` — apply a workflow event · permission by event

One endpoint for the whole state machine (FR-21 to FR-34).

| Event | Extra fields | Permission | From → to |
|---|---|---|---|
| `COMPLETE_PHASE` | `phase` | `bss-setup:phase:complete` | current phase → next |
| `APPROVE` | — | `bss-setup:request:approve` | AWAITING_APPROVAL → ACTIVATING |
| `RETURN` | `targetPhase`, `reason` | `bss-setup:request:approve` | AWAITING_APPROVAL → RETURNED |
| `RETRY` | — | `bss-setup:request:admin` | FAILED → PENDING or ACTIVATING |
| `CANCEL` | `reason` | `bss-setup:request:admin` | any except ACTIVATING, COMPLETED |
| `RE_PULL` | — | `bss-setup:request:admin` | MAPPING, CONFIGURING |
| `RESOLVE_ISSUE` | `issueId`, `reason` | `bss-setup:request:admin` | — |

```json
{ "event": "COMPLETE_PHASE", "phase": "P03" }
```

`200` — the updated Setup. `202 Accepted` for `APPROVE` and `RETRY`, which continue in the background.
`409 invalid-transition` · `409 phase-out-of-order` · `409 bpl-changed` ·
`422 exit-checks-failed` with the failed checks · `403 approver-is-creator`.

---

#### A5 · `GET /v1/setups/{id}/load-summary` — what the BPL load produced · `R`

Replaces `include=loadSummary` (FR-05).

```json
{
  "pulledAt": "2026-11-30T06:24:51Z",
  "counts": { "NEW": 124, "CONTINUING": 949, "CONTINUING_RENAMED": 40, "GOING_AWAY": 50 },
  "newBenefitTypes": [],
  "unmappedBplCarriers": [],
  "plansWithoutCarrierCount": 0,
  "issues": [
    {
      "id": 7,
      "code": "ATTRIBUTE_CHANGED",
      "planCode": "AE-1095",
      "detail": "category HMO to POS",
      "resolvedBy": null,
      "resolvedAt": null
    }
  ]
}
```

Shortened: 19 more issues.

---

#### A6 · `GET /v1/setups/{id}/phase-history` — phase and status changes · `R`

Replaces `include=phaseHistory`. Paged, oldest first.

```json
{
  "content": [
    {
      "phase": "P02",
      "fromStatus": "IN_PROGRESS",
      "toStatus": "MAPPING",
      "actor": "jdoe",
      "actedAt": "2026-11-30T06:26:29Z",
      "reason": null
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 3, "totalPages": 1 }
}
```

---

#### A7 · `GET /v1/setups/{id}/checks?phase=` — run the phase checks now · `R`

Not stored. `phase` is required. P03 includes the P02 rules (FR-21).
Full example in `API specification v2.md` section 6.3.

```json
{
  "phase": "P02",
  "runAt": "2026-11-30T09:02:11Z",
  "blockingCount": 0,
  "warningCount": 1,
  "checks": [
    {
      "ruleId": "FND-07",
      "severity": "WARNING",
      "result": "WARN",
      "title": "A carrier that uses availability is available in the situs state of its new plans",
      "fix": "Add availability for the plan's state to the carrier named below, or assign the plan another carrier",
      "rowCount": 4,
      "rows": [
        { "carrier": { "id": 1, "name": "Kaiser California" }, "planCode": "KP-1153", "situs": "GA" }
      ],
      "link": { "screen": "benefit-types-carriers", "filter": { "carrierIds": [1, 2] } }
    }
  ]
}
```

`severity`: `BLOCKING`, `WARNING`, `INFO`. `result`: `PASS`, `FAIL`, `WARN`, `INFO`, `NOT_RUN`, `ERROR`.

---

#### A8 · `GET /v1/setups/{id}/preview` — what activation will do · `R`

FR-24. Paged lists inside, `size` applies to each.

```json
{
  "counts": { "NEW": 124, "CONTINUING": 949, "CONTINUING_RENAMED": 40, "GOING_AWAY": 50 },
  "newPlans": [
    {
      "code": "AE-1102",
      "name": "Aetna TX Open Access EPO Gold 1250",
      "benefitType": { "code": "MED", "name": "Medical" },
      "carrier": { "id": 8, "name": "Aetna Illinois" },
      "situs": "TX",
      "effectiveFrom": "2027-01-01"
    }
  ],
  "renamedPlans": [
    { "code": "KP-1012", "currentName": "Kaiser HMO Silver", "newName": "Kaiser HMO Silver 2027" }
  ],
  "goingAwayPlans": [
    { "code": "KP-1043", "endsOn": "2026-12-31", "reason": null }
  ]
}
```

---

#### A9 · `GET /v1/setups/{id}/validation-report` — the stored full validation · `R`

Same shape as A7 without `phase`, plus `runId`. `404` until a full validation has run.

---

#### A10 · `GET /v1/setups/{id}/reconciliation-report` — live vs approved · `R`

FR-31. Available after activation.

```json
{
  "runAt": "2026-11-30T10:14:02Z",
  "outcome": "PASS",
  "lines": [
    {
      "entity": "offering_benefit_plan",
      "key": "AE-1102|Q1",
      "change": "ADDED",
      "explained": true,
      "explanation": "Created by this setup"
    }
  ]
}
```

`change`: `ADDED`, `CHANGED`, `REMOVED`. `outcome`: `PASS` when every line is explained.

---

#### A11 · `GET /v1/setups/{id}/cancellation-report` — what a cancel removed · `R`

FR-33. Same line shape as A10. `404` unless the setup is CANCELLED.

---

#### A12 · `GET /v1/setups/{id}/validation-runs` — stored runs · `R`

Paged, newest first.

```json
{
  "content": [
    {
      "id": 12,
      "trigger": "PHASE",
      "stage": "P02",
      "startedBy": "jdoe",
      "startedAt": "2026-11-30T06:26:28Z",
      "outcome": "PASS",
      "blockingFailures": 0,
      "warnings": 0,
      "passed": 7
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 2, "totalPages": 1 }
}
```

`trigger`: `LOAD`, `PHASE`, `MANUAL`, `FULL`. `outcome`: `PASS`, `WARN`, `FAIL`.

---

#### A13 · `POST /v1/setups/{id}/validation-runs` — run validation now · `V`

Read-only against the data; stores the run (FR-41).

```json
{ "stage": "P03", "area": "PLANS" }
```

`area` is optional — omit to run every rule of the stage.
`201 Created`, `Location: /v1/validation-runs/13` — the run summary.
`409 invalid-transition` while loading or activating.

---

#### A14 · `GET /v1/validation-runs/{runId}` — one run with its results · `R`

```json
{
  "run": {
    "id": 11,
    "setupId": 2,
    "trigger": "LOAD",
    "stage": "LOAD",
    "startedBy": "SYSTEM",
    "startedAt": "2026-11-30T06:24:51Z",
    "outcome": "WARN",
    "blockingFailures": 0,
    "warnings": 1,
    "passed": 7
  },
  "checks": [
    {
      "ruleId": "BPL-01",
      "severity": "BLOCKING",
      "result": "PASS",
      "title": "The BPL response is for the requested exchange and quarter and has plans",
      "fix": "Ask the BPL team to correct the response, then retry the load",
      "rowCount": 0,
      "rows": []
    }
  ]
}
```

Shortened: 7 more checks.

---

## B · Phase 03 — plans and going-away

The setup's work list. Separate from `/v1/plans` (category E), which is read-only.

### Setup plan object

```json
{
  "code": "KP-2201",
  "name": "Kaiser HMO Gold 2027",
  "classification": "NEW",
  "benefitType": { "code": "MED", "name": "Medical" },
  "bplCarrier": "Kaiser Permanente",
  "previousBplCarrier": null,
  "carrier": null,
  "carrierSuggestion": { "source": "UNRESOLVED", "carrier": null },
  "situs": "CA",
  "planCategory": "HMO",
  "isWidelyAvailable": true,
  "isBundleExclusive": false,
  "associatedPlanCode": null,
  "newName": null,
  "effectiveFrom": "2027-01-01",
  "effectiveTo": null,
  "regions": [{ "code": "CA-N", "isMandatory": true }],
  "baseMapping": {
    "basePlanCode": "B-KPCA-HMO-G2000",
    "description": "Kaiser CA HMO Gold $2,000",
    "carrier": { "id": 1, "name": "Kaiser California" }
  }
}
```

`classification`: `NEW`, `CONTINUING`, `CONTINUING_RENAMED`, `GOING_AWAY`.
`carrierSuggestion.source`: `OTHER_QUARTER`, `SINGLE_MAPPING`, `AVAILABILITY_STATE`, `UNRESOLVED`, `MANUAL`.

---

#### B1 · `GET /v1/setups/{id}/plans` — the work list · `R`

| Parameter | In | Type | Notes |
|---|---|---|---|
| `classification` | query | enum | optional |
| `withoutCarrier` | query | boolean | new plans with no offering carrier |
| `carrierId` | query | integer | optional |
| `bplCarrier` | query | string | optional |
| `search` | query | string | code or name contains, ignoring case |
| `ruleId` | query | string | only the plans a failed check names |
| `include` | query | list | `regions`, `baseMapping`, `nameHistory` |
| `page`, `size`, `sort` | query | | |

`200` — page of Setup plan. 1,163 plans in setup #2; the screen pages instead of pulling all.

---

#### B2 · `GET /v1/setups/{id}/plans/{code}` — one plan · `R`

`200` — Setup plan with regions, base mapping and name history. `ETag`.

---

#### B3 · `PATCH /v1/setups/{id}/plans/{code}` — change one plan · `E`

`If-Match` required. Only the fields sent change (FR-10 to FR-13).

```json
{
  "carrierId": 8,
  "name": "Kaiser HMO Gold 2027",
  "planCategory": "HMO",
  "isWidelyAvailable": true,
  "isBundleExclusive": false,
  "associatedPlanCode": null,
  "regions": [{ "code": "CA-N", "isMandatory": true }],
  "baseMapping": { "basePlanCode": "B-KPCA-HMO-G2000", "description": "Kaiser CA HMO Gold $2,000" }
}
```

For a continuing plan, only `newName` is accepted (FR-12, DD-6):

```json
{ "newName": "Kaiser HMO Silver 2027" }
```

`200` — the updated plan. `400 carrier-not-allowed` if the carrier is not mapped to the plan's BPL
carrier · `400` if a field is not allowed for that classification · `412` · `423`.

---

#### B4 · `PATCH /v1/setups/{id}/plans` — the same change for many · `E`

All change or none. New plans only.

```json
{
  "planCodes": ["KP-2201", "KP-2202"],
  "changes": {
    "carrierId": 8,
    "baseMapping": { "basePlanCode": "B-KPCA-HMO-G2000", "description": "Kaiser CA HMO Gold $2,000" }
  }
}
```

`200` — the changed plans. `404` lists codes not in the setup · `400` lists codes that are not new plans.

---

#### B5 · `POST /v1/setups/{id}/plans/base-mappings/import` — base plans from CSV · `E`

`multipart/form-data`, field `file`. Columns: `plan_code`, `base_plan_code`, `base_plan_description`
(DD-10). Accepted lines are saved even when others are rejected.

```json
{
  "fileName": "base-plans.csv",
  "accepted": 38,
  "skipped": 2,
  "rejected": 1,
  "rows": [
    { "line": 4, "outcome": "REJECTED", "reason": "Plan KP-9999 is not a new plan of this setup" }
  ]
}
```

---

#### B6 · `GET /v1/setups/{id}/going-away` — the going-away list · `R`

Paged. `source` tells apart what BPL stopped sending from what a user ended by hand.

```json
{
  "content": [
    {
      "planCode": "KP-1043",
      "planName": "Kaiser HMO Bronze",
      "source": "MISSING_FROM_BPL",
      "decision": "PENDING",
      "reason": null,
      "decidedBy": null,
      "decidedAt": null,
      "endsOn": "2026-12-31"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 50, "totalPages": 1 }
}
```

`source`: `MISSING_FROM_BPL`, `MANUAL`. `decision`: `PENDING`, `CONFIRMED`, `KEPT`.
`endsOn` is computed from BR-02 so the screen does not have to know the rule.

---

#### B7 · `POST /v1/setups/{id}/going-away` — end continuing plans by hand · `E`

FR-12, BR-07. All added or none; each entry is `CONFIRMED` with source `MANUAL`.

```json
{ "planCodes": ["KP-1050", "KP-1051"], "reason": "Carrier withdrew the plan" }
```

`201` — the added entries. `400` if a code is a new plan of this setup or not an active open-ended plan
of the quarter · `409 duplicate` if already listed.

---

#### B8 · `PATCH /v1/setups/{id}/going-away` — one decision for many · `E`

All change or none. `KEPT` needs a reason; `PENDING` resets the decision.

```json
{ "planCodes": ["KP-1043", "BS-1018"], "decision": "CONFIRMED", "reason": null }
```

`200` — the changed entries. `400 reason-required` for `KEPT` without one.

---

#### B9 · `PUT /v1/setups/{id}/plans/{code}/going-away` — decide one plan · `E`

`If-Match` required.

```json
{ "decision": "KEPT", "reason": "Renewing under the same ID next year" }
```

`200` — the going-away entry.

---

#### B10 · `DELETE /v1/setups/{id}/plans/{code}/going-away` — remove a manual entry · `E`

The plan goes back to continuing. `409 invalid-transition` for a `MISSING_FROM_BPL` entry — decide it
with B9 instead. `204`.

---

## C · Phase 02 — benefit types and carriers

#### C1 · `GET /v1/setups/{id}/carrier-mapping` — the Phase 02 table · `R`

Replaces `include=carrierMapping`. One row per BPL carrier in the setup's snapshot (FR-08).

```json
{
  "content": [
    {
      "bplCarrier": "Aetna",
      "newPlanCount": 3,
      "newPlansWithoutCarrierCount": 0,
      "mappedCarriers": [
        { "id": 8, "name": "Aetna Illinois" },
        { "id": 7, "name": "Aetna Texas" }
      ]
    },
    {
      "bplCarrier": "Oscar Health",
      "newPlanCount": 12,
      "newPlansWithoutCarrierCount": 12,
      "mappedCarriers": []
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 11, "totalPages": 1 }
}
```

A carrier with `mappedCarriers: []` and `newPlanCount > 0` is what rule FND-02 blocks on.

---

#### C2 · `GET /v1/benefit-types` — benefit types · `R`

| Parameter | In | Notes |
|---|---|---|
| `setupId` | query | adds `isNewInSetup` and `setupPlanCount` |

```json
{
  "content": [
    {
      "code": "MED",
      "name": "Medical",
      "displaySequence": 1,
      "mappedTo": null,
      "isNewInSetup": false,
      "setupPlanCount": 88
    },
    {
      "code": "VIS2",
      "name": "Vision Plus",
      "displaySequence": null,
      "mappedTo": { "code": "VIS", "name": "Vision" },
      "isNewInSetup": true,
      "setupPlanCount": 4
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 10, "totalPages": 1 }
}
```

---

#### C3 · `POST /v1/benefit-types` — create a BSS benefit type · `E`

A mapping target for a type BPL sends that BSS does not have (DD-2 b). `?setupId=` required.

```json
{ "code": "VIS2", "name": "Vision Plus", "displaySequence": 10 }
```

`201 Created`. `409 duplicate` if the code exists.

---

#### C4 · `PATCH /v1/benefit-types/{code}` — map or unmap · `E`

BR-08. `?setupId=` required, `If-Match` required.

```json
{ "mappedToCode": "VIS" }
```

`null` clears the mapping. `200`. `400` if the target is itself mapped (rule FND-03).

---

#### C5 · `GET /v1/offering-carriers` — carriers · `R`

| Parameter | In | Notes |
|---|---|---|
| scope | query | setup or quarter (0.1) |
| `bplCarrier` | query | optional filter |
| `search` | query | name contains, ignoring case |
| `include` | query | `nameHistory`, `planCount` |
| `page`, `size`, `sort` | query | |

```json
{
  "content": [
    {
      "id": 8,
      "name": "Aetna Illinois",
      "bplCarrier": "Aetna",
      "exclMedPlan": null,
      "planCount": 21,
      "nameHistory": [
        { "name": "Aetna Illinois", "effectiveFrom": "2020-01-01", "effectiveTo": null }
      ]
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 17, "totalPages": 1 }
}
```

`planCount` and `nameHistory` appear only when asked for.

---

#### C6 · `POST /v1/offering-carriers` — create a carrier · `E`

FR-08. `?setupId=` required. The name must be unique, ignoring case (rule FND-04).

```json
{ "name": "Oscar New York", "bplCarrier": "Oscar Health", "exclMedPlan": null }
```

`201 Created`, `Location: /v1/offering-carriers/18`. `409 duplicate`.

---

#### C7 · `GET /v1/offering-carriers/{id}` — one carrier · `R`

`200` with `ETag`. `include=nameHistory` for its names; availability is C9, which is paged.

---

#### C8 · `PATCH /v1/offering-carriers/{id}` — rename or remap · `E`

`?setupId=` and `If-Match` required. A rename adds a name row from the plan-year start date and keeps the
history (FR-08, BR-15).

```json
{ "name": "Oscar NY", "bplCarrier": "Oscar Health" }
```

`200`. `409 duplicate` on a clashing name.

---

#### C9 · `DELETE /v1/offering-carriers/{id}` — remove an unused carrier · `E`

DD-9 b. `?setupId=` and `If-Match` required. `204`.
`409 carrier-in-use` when plans, carrier rules or bundle plans point to it.

---

#### C10 · `GET /v1/offering-carriers/{id}/availability` — ZIP and county rows · `R`

Paged — a carrier can hold thousands of rows (FR-08).

```json
{
  "content": [
    {
      "id": 904,
      "stateCode": "IL",
      "postalCode": "60601",
      "county": null,
      "effectiveFrom": "2025-01-01",
      "effectiveTo": null,
      "status": "ACTIVE"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 1240, "totalPages": 25 }
}
```

`postalCode` and `county` may both be null, meaning the whole state.

---

#### C11 · `POST /v1/offering-carriers/{id}/availability` — add one row · `E`

`?setupId=` required. Effective from the setup's plan-year start date.

```json
{ "stateCode": "IL", "postalCode": "60601", "county": null }
```

`201 Created`. `409 duplicate` for the same state, ZIP and county already in effect.

---

#### C12 · `DELETE /v1/offering-carriers/{id}/availability/{rowId}` — remove a row · `E`

`?setupId=` required. BR-03: a row already in effect ends the day before the new plan year; a row that
starts with it is deleted. `204`.

---

#### C13 · `POST /v1/offering-carriers/{id}/availability/import` — ZIP list from CSV · `E`

`multipart/form-data`, field `file`. Columns: `state_code`, `postal_code`, `county`.
Same result shape as B5.

---

## D · Phase 04 — plan-year configuration

Six resources replacing the generic `/v1/{group}` operations. Every one takes the scope of 0.1 on reads
and `?setupId=` on writes, and follows the dated-row shape of 0.3.

**Delete semantics** (decision C-4): `DELETE` means "remove this from the new plan year". The server
applies BR-03 — a row already in effect is ended the day before the new plan year, a row that starts with
it is deleted outright. Only rule sets keep a separate `POST …/end`, because ending one cascades.

### D.1 Cohorts — 7 operations

A cohort is the open-enrollment quarter. Its plan years are the periods it has been set up for (FR-16).

```json
{
  "id": 1,
  "quarter": "Q1",
  "planYears": [
    { "id": 3, "startDate": "2027-01-01", "endDate": "2027-12-31", "status": "FUTURE" },
    { "id": 2, "startDate": "2026-01-01", "endDate": "2026-12-31", "status": "ACTIVE" }
  ],
  "ruleSetCount": 1,
  "bundleCount": 5
}
```

| # | Operation | Body | Notes |
|---|---|---|---|
| D1 | `GET /v1/cohorts` | — | Page of Cohort. Each carries its plan years. |
| D2 | `POST /v1/cohorts` | `{ "quarter": "Q1" }` | `409 duplicate` — one cohort per quarter (rule COH-01) |
| D3 | `GET /v1/cohorts/{id}` | — | `ETag` |
| D4 | `PATCH /v1/cohorts/{id}` | `{ "quarter": "Q1" }` | `If-Match` |
| D5 | `POST /v1/cohorts/{id}/plan-years` | `{ "startDate": "2027-01-01", "endDate": "2027-12-31" }` | The COH-02 fix. `409 duplicate` for the same start date |
| D6 | `PATCH /v1/cohorts/{id}/plan-years/{planYearId}` | same | `400` if `endDate` is before `startDate` |
| D7 | `DELETE /v1/cohorts/{id}/plan-years/{planYearId}` | — | `204` |

### D.2 Rule sets — 12 operations

A quarter can hold several rule sets, for example exchange rules and custom-bundle rules (FR-17).
Flags and configs are embedded in the read — about 10 and 9 rows — and written individually.

```json
{
  "id": 1,
  "name": "Exchange rules",
  "cohort": { "id": 1, "quarter": "Q1" },
  "effectiveFrom": "2025-01-01",
  "effectiveTo": null,
  "status": "ACTIVE",
  "usedByBundleCount": 5,
  "flags": [
    {
      "id": 1,
      "key": "ALLOW_DEPENDENT_PLANS",
      "value": true,
      "description": "Dependent plans can be offered",
      "effectiveFrom": "2025-01-01",
      "effectiveTo": null,
      "status": "ACTIVE"
    }
  ],
  "configs": [
    {
      "id": 1,
      "key": "MAX_EMPLOYEES",
      "value": "100",
      "description": "Largest group size",
      "effectiveFrom": "2025-01-01",
      "effectiveTo": null,
      "status": "ACTIVE"
    }
  ]
}
```

Shortened: 9 more flags, 8 more configs.

| # | Operation | Body | Notes |
|---|---|---|---|
| D8 | `GET /v1/rule-sets` | — | Page of Rule set, flags and configs embedded |
| D9 | `POST /v1/rule-sets` | `{ "name": "Custom bundle rules", "cohortId": 1 }` | |
| D10 | `GET /v1/rule-sets/{id}` | — | `ETag` |
| D11 | `PATCH /v1/rule-sets/{id}` | `{ "name": "Exchange rules 2027" }` | `If-Match` |
| D12 | `DELETE /v1/rule-sets/{id}` | — | Only when it starts with the new plan year |
| D13 | `POST /v1/rule-sets/{id}/end` | — | Ends it and cascades to its flags, configs, carrier rules, supplements and cohort bundles |
| D14 | `POST /v1/rule-sets/{id}/flags` | `{ "key": "REQUIRE_LTD", "value": false, "description": "Long-term disability is required" }` | `409 duplicate` for the same key in effect (rule RUL-02) |
| D15 | `PATCH /v1/rule-sets/{id}/flags/{flagId}` | same | `If-Match`. A row in effect is ended and a new version starts (BR-03) |
| D16 | `DELETE /v1/rule-sets/{id}/flags/{flagId}` | — | |
| D17 | `POST /v1/rule-sets/{id}/configs` | `{ "key": "ACA_FPL_AMOUNT", "value": "15650", "description": "ACA federal poverty level" }` | |
| D18 | `PATCH /v1/rule-sets/{id}/configs/{configId}` | same | `If-Match` |
| D19 | `DELETE /v1/rule-sets/{id}/configs/{configId}` | — | |

### D.3 Carrier rules — 6 operations

Where a carrier may be offered, per benefit type (FR-17). Primary carriers are links within one rule set.

```json
{
  "id": 1,
  "carrier": { "id": 1, "name": "Kaiser California" },
  "benefitType": { "code": "MED", "name": "Medical" },
  "ruleSet": { "id": 1, "name": "Exchange rules" },
  "rule": "Kaiser California MED plans offered only for employees in CA",
  "restriction": "CA_ONLY",
  "hqState": "CA",
  "isPrimaryCarrier": false,
  "isPlanDeselectionAvailable": false,
  "primaryCarriers": [
    {
      "id": 9,
      "carrier": { "id": 9, "name": "Blue Shield of California" },
      "benefitType": { "code": "MED", "name": "Medical" }
    }
  ],
  "effectiveFrom": "2025-01-01",
  "effectiveTo": null,
  "status": "ACTIVE"
}
```

| # | Operation | Body | Notes |
|---|---|---|---|
| D20 | `GET /v1/carrier-rules` | — | Page. Filters `carrierId`, `benefitTypeCode`, `ruleSetId` |
| D21 | `POST /v1/carrier-rules` | `{ "ruleSetId": 1, "carrierId": 17, "benefitTypeCode": "MED", "rule": "Oscar NY MED plans offered only for employees in NY", "restriction": "NY_ONLY", "hqState": "NY", "isPrimaryCarrier": true, "isPlanDeselectionAvailable": true }` | `409 duplicate` for the same rule set, carrier and type (rule RUL-04) |
| D22 | `GET /v1/carrier-rules/{id}` | — | `ETag` |
| D23 | `PATCH /v1/carrier-rules/{id}` | same fields, all optional | `If-Match` |
| D24 | `DELETE /v1/carrier-rules/{id}` | — | |
| D25 | `PUT /v1/carrier-rules/{id}/primary-carriers` | `{ "carrierRuleIds": [9, 10] }` | The whole set. `400` if a rule is in another rule set or is not itself primary (rule RUL-05) |

### D.4 Bundles — 16 operations

Everything a bundle offers in a quarter (FR-18). Full read example in `API specification v2.md` §1.

| # | Operation | Body | Notes |
|---|---|---|---|
| D26 | `GET /v1/bundles` | — | Page. Small children embedded, plans **not** |
| D27 | `POST /v1/bundles` | `{ "name": "Q1 Custom - Retail", "type": "CUSTOM" }` | `409 duplicate` on the name (rule BUN-01) |
| D28 | `GET /v1/bundles/{id}` | — | `ETag` |
| D29 | `PATCH /v1/bundles/{id}` | `{ "name": "Q1 Low 2027" }` | `If-Match` |
| D30 | `DELETE /v1/bundles/{id}` | — | Cascades to its plans, NAICS codes, options and defaults |
| D31 | `GET /v1/bundles/{id}/plans` | — | **Paged** — 512 rows for TN-III Full Exchange |
| D32 | `POST /v1/bundles/{id}/plans` | `{ "basePlanCode": "B-AEIL-HSA-S2000", "carrierId": 8, "benefitTypeCode": "MED" }` | `400` if the base plan is not in the base mapping (rule BUN-03) |
| D33 | `PATCH /v1/bundles/{id}/plans/{planId}` | same | `If-Match` |
| D34 | `DELETE /v1/bundles/{id}/plans/{planId}` | — | |
| D35 | `POST /v1/bundles/{id}/plans/import` | CSV | Columns `base_plan_code`, `carrier_id`, `benefit_type_code`. Result shape as B5 |
| D36 | `POST /v1/bundles/{id}/quarters` | `{ "cohortId": 1, "ruleSetId": 1 }` | The rule set must belong to the cohort |
| D37 | `PATCH /v1/bundles/{id}/quarters/{quarterId}` | same | `If-Match` |
| D38 | `DELETE /v1/bundles/{id}/quarters/{quarterId}` | — | |
| D39 | `PUT /v1/bundles/{id}/naics-codes` | `{ "codes": ["541611", "541330"] }` | Whole set. Returns `{ "codes": ["541611", "541330"], "added": 0, "ended": 1 }` |
| D40 | `PUT /v1/bundles/{id}/disability-options` | `{ "optionIds": [2, 7] }` | Whole set |
| D41 | `PUT /v1/bundles/{id}/default-plans` | `{ "plans": [{ "benefitTypeCode": "LIFE", "planCode": "ML-1053" }] }` | Whole set, one per benefit type (rule DIS-04) |

### D.5 Disability options — 8 operations

An option is a combination the client chooses from; its plans are what it is made of (FR-19).

```json
{
  "id": 1,
  "description": "STD 60% and LTD 60%",
  "region": "ALL",
  "isStandalone": false,
  "displaySequence": 1,
  "offeredGroupTypeCode": null,
  "effectiveFrom": "2025-01-01",
  "effectiveTo": null,
  "status": "ACTIVE",
  "offeredByBundles": [
    { "id": 2, "name": "Q1 Medium" }
  ],
  "plans": [
    {
      "id": 1,
      "benefitType": { "code": "STD", "name": "Short-Term Disability" },
      "planCode": "ML-1054",
      "description": "MetLife Short-Term Disability 60%",
      "shortDescription": "STD 60%",
      "isPrimaryPlan": true,
      "isEmployeePaid": false,
      "isTaxFree": false
    }
  ]
}
```

| # | Operation | Body | Notes |
|---|---|---|---|
| D42 | `GET /v1/disability-options` | — | Page, plans embedded |
| D43 | `POST /v1/disability-options` | `{ "description": "LTD 70%", "region": "ALL", "isStandalone": false, "displaySequence": 9 }` | |
| D44 | `GET /v1/disability-options/{id}` | — | `ETag` |
| D45 | `PATCH /v1/disability-options/{id}` | same | `If-Match` |
| D46 | `DELETE /v1/disability-options/{id}` | — | `409` while a bundle offers it |
| D47 | `POST /v1/disability-options/{id}/plans` | `{ "benefitTypeCode": "LTD", "planCode": "ML-1057", "description": "MetLife Long-Term Disability 60%", "shortDescription": "LTD 60%", "isPrimaryPlan": true, "isEmployeePaid": false, "isTaxFree": false }` | `400` if the plan is not in the setup's quarter |
| D48 | `PATCH /v1/disability-options/{id}/plans/{planId}` | same | `If-Match` |
| D49 | `DELETE /v1/disability-options/{id}/plans/{planId}` | — | |

### D.6 Supplements — 8 operations

Excess options and voluntary plan types belong to a rule set (FR-19). Both take `?ruleSetId=`.

```json
{
  "id": 1,
  "code": "XS-LIFE-1X",
  "description": "Excess life, 1x salary",
  "ruleSet": { "id": 1, "name": "Exchange rules" },
  "effectiveFrom": "2025-01-01",
  "effectiveTo": null,
  "status": "ACTIVE"
}
```

```json
{
  "id": 1,
  "benefitType": { "code": "ACC", "name": "Accident" },
  "description": "Voluntary accident",
  "displayOrder": 1,
  "ruleSet": { "id": 1, "name": "Exchange rules" },
  "effectiveFrom": "2025-01-01",
  "effectiveTo": null,
  "status": "ACTIVE"
}
```

| # | Operation | Body |
|---|---|---|
| D50 | `GET /v1/excess-options` | — |
| D51 | `POST /v1/excess-options` | `{ "ruleSetId": 1, "code": "XS-ADD-2X", "description": "Excess AD&D, 2x salary" }` |
| D52 | `PATCH /v1/excess-options/{id}` | same, `If-Match` |
| D53 | `DELETE /v1/excess-options/{id}` | — |
| D54 | `GET /v1/voluntary-plan-types` | — |
| D55 | `POST /v1/voluntary-plan-types` | `{ "ruleSetId": 1, "benefitTypeCode": "CI", "description": "Voluntary critical illness", "displayOrder": 2 }` |
| D56 | `PATCH /v1/voluntary-plan-types/{id}` | same, `If-Match` |
| D57 | `DELETE /v1/voluntary-plan-types/{id}` | — |

---

## E · Live offering (read-only)

No writes. Plans become live through activation (A4), never by editing here.

#### E1 · `GET /v1/plans` — live or active plans · `R` or `S`

| Parameter | In | Notes |
|---|---|---|
| `exchange` + `quarter` + `planYear` | query | the live quarter; `404` unless LIVE |
| `quarter` + `asOf` | query | consumer scope; service accounts may use only this |
| `state` | query | consumer scope: plans offered in this state (D-30, planned) |
| `region` | query | consumer scope: BPL region or sub-region, e.g. `CA-N` (D-30, planned) |
| `bundle` | query | consumer scope: the regional plans of a bundle's base plans (D-30, planned) |
| `benefitTypeCode`, `carrierId`, `search` | query | optional filters |
| `include` | query | `regions`, `baseMapping`, `nameHistory` |
| `page`, `size`, `sort` | query | |

```json
{
  "content": [
    {
      "code": "AE-1001",
      "name": "Aetna TX Choice POS II HSA Bronze 4500",
      "quarter": "Q1",
      "benefitType": { "code": "MED", "name": "Medical" },
      "carrier": { "id": 7, "name": "Aetna Texas" },
      "situs": "TX",
      "planCategory": "HSA",
      "isWidelyAvailable": true,
      "isBundleExclusive": false,
      "effectiveFrom": "2025-01-01",
      "effectiveTo": null
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 1039, "totalPages": 21 }
}
```

A service account using any scope other than consumer gets `403`.

---

#### E2 · `GET /v1/plans/{code}` — one live plan · `R` or `S`

`?quarter=` required, `asOf` optional. `200` with regions, base mapping and name history.

---

#### E3 · `GET /v1/offerings` — the plan-year tiles · `R`

FR-46. One tile per exchange and quarter.

```json
{
  "planYear": 2026,
  "availableYears": [2025, 2026, 2027],
  "defaultYear": 2026,
  "tiles": [
    {
      "exchange": "TN-III",
      "quarter": "Q1",
      "planYear": 2026,
      "status": "LIVE",
      "planYearStart": "2026-01-01",
      "planYearEnd": "2026-12-31",
      "counts": { "plans": 1039, "carriers": 15, "bundles": 5, "rules": 35 },
      "activatingSetupId": null
    },
    {
      "exchange": "TN-III",
      "quarter": "Q2",
      "planYear": 2026,
      "status": "NOT_SET_UP"
    }
  ]
}
```

Shortened: 7 more tiles. `status`: `LIVE`, `IN_SETUP`, `NOT_SET_UP`.
A quarter in setup shows nothing of that setup (BR-06).

---

## F · Library and admin

#### F1 · `GET /v1/renewal-windows` — windows · `R`

Paged. Filters `exchange`, `quarter`, `planYear`, `state`.

```json
{
  "content": [
    {
      "id": 1,
      "exchange": "TN-III",
      "quarter": "Q1",
      "planYear": 2027,
      "openDate": "2026-11-26",
      "closeDate": "2026-12-01",
      "state": "OPEN"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 1, "totalPages": 1 }
}
```

`state`: `OPENS_LATER`, `OPEN`, `CLOSED` — computed from the dates against today.

---

#### F2 · `POST /v1/renewal-windows` — open a window · `W`

FR-01. At most three months from open to close.

```json
{
  "exchange": "TN-III",
  "quarter": "Q2",
  "planYear": 2027,
  "openDate": "2027-02-01",
  "closeDate": "2027-04-15"
}
```

`201 Created`. `400` if the period is longer than three months · `409 duplicate` for the same scope.

---

#### F3 · `PATCH /v1/renewal-windows/{id}` — change its dates · `W`

`If-Match` required.

```json
{ "openDate": "2027-02-01", "closeDate": "2027-04-01" }
```

---

#### F4 · `GET /v1/validation-rules` — the rule library · `R`

Paged. Filters `area`, `severity`, `status`, `stage`, `search`. Latest version of each rule.

```json
{
  "content": [
    {
      "ruleId": "BAS-01",
      "version": 1,
      "area": "PLANS",
      "title": "Every new plan has a base plan mapping in effect with a carrier",
      "fix": "Correct the base plan mapping in Plan mapping › Base plans",
      "severity": "BLOCKING",
      "stages": ["P03"],
      "kind": "SQL",
      "status": "APPROVED",
      "owner": "BSS Data Setup",
      "createdBy": "SYSTEM",
      "createdAt": "2026-11-28T18:13:30Z",
      "approvedBy": "SYSTEM",
      "approvedAt": "2026-11-28T18:13:30Z"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 69, "totalPages": 2 }
}
```

`severity`: `BLOCKING`, `WARNING`, `INFO`. `kind`: `SQL`, `BUILT_IN`.
`status`: `DRAFT`, `APPROVED`, `RETIRED`. The `sql` body is returned by F6 only.

---

#### F5 · `POST /v1/validation-rules` — add a rule · `RW`

Saved as `DRAFT` version 1. It does not run until approved (FR-42).

```json
{
  "ruleId": "BUN-09",
  "area": "BUNDLES",
  "title": "Every bundle offers at least one medical plan",
  "fix": "Add a medical bundle plan in Plan-year setup › Bundles",
  "severity": "BLOCKING",
  "stages": ["P04"],
  "sql": "SELECT b.id AS bundle_id, b.name AS bundle_name FROM bundle b WHERE NOT EXISTS (SELECT 1 FROM bundle_plan p WHERE p.bundle_id = b.id AND p.benefit_type_code = 'MED')",
  "owner": "BSS Data Setup"
}
```

`201 Created`. `400` if the SQL fails the guard (writes, unknown tables, missing `:id` or `:s`).

---

#### F6 · `GET /v1/validation-rules/{ruleId}` — one rule · `R`

`include=versions` adds every version, newest first. `200` with `ETag` and the `sql` body.

---

#### F7 · `PATCH /v1/validation-rules/{ruleId}` — change, approve or retire · `RW` / `RA`

`If-Match` required. Three uses, and they cannot be combined.

Change the definition — saves a new `DRAFT` version:

```json
{
  "title": "Every bundle offers at least one medical plan",
  "fix": "Add a medical bundle plan in Plan-year setup › Bundles",
  "severity": "WARNING",
  "stages": ["P04"],
  "sql": "SELECT b.id AS bundle_id, b.name AS bundle_name FROM bundle b WHERE NOT EXISTS (SELECT 1 FROM bundle_plan p WHERE p.bundle_id = b.id AND p.benefit_type_code = 'MED')"
}
```

Approve a draft — needs `RA`, and the approver must not be the author (four eyes, FR-42):

```json
{ "status": "APPROVED" }
```

Retire a rule:

```json
{ "status": "RETIRED" }
```

`200` — the rule. `403 forbidden` when the approver wrote the draft.

---

#### F8 · `POST /v1/validation-rules/test-runs` — try a rule · `RW`

Runs a saved rule or an unsaved draft against one setup. Stores nothing. Send exactly one of `ruleId`
and `draft`.

```json
{ "setupId": 2, "ruleId": "FND-07" }
```

```json
{
  "setupId": 2,
  "draft": {
    "ruleId": "FND-07",
    "area": "FOUNDATION",
    "title": "A carrier that uses availability is available in the situs state of its new plans",
    "fix": "Add availability for the plan's state to the carrier named below",
    "severity": "WARNING",
    "stages": ["P02", "P03"],
    "sql": "SELECT c.name AS carrier_name, p.offering_benefit_plan_code AS plan_code, p.situs FROM offering_benefit_plan p JOIN offering_carrier c ON c.id = p.offering_carrier_id WHERE p.setup_request_id = :id"
  }
}
```

`200` — one check result, same shape as a check in A7.

---

#### F9 · `GET /v1/audit-entries` — the audit log · `R`

Renamed from `/v1/audit-log`. Paged, newest first. FR-36, BR-12.

| Parameter | In | Notes |
|---|---|---|
| `setupId` | query | one setup's history |
| `entity` | query | table name, e.g. `offering_benefit_plan` |
| `key` | query | business key of one record |
| `actor` | query | who |
| `from`, `to` | query | date range |
| `action` | query | `CREATE`, `UPDATE`, `DELETE` |

```json
{
  "content": [
    {
      "id": 510,
      "setupId": 2,
      "entity": "offering_benefit_plan",
      "key": "AE-1104|Q1",
      "action": "UPDATE",
      "oldValue": { "offeringCarrierId": 8 },
      "newValue": { "offeringCarrierId": 7 },
      "actor": "jdoe",
      "actorRole": "ADMIN",
      "actedAt": "2026-11-30T06:58:49Z"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 510, "totalPages": 11 }
}
```

`entity` and `key` are the one place storage names are still exposed, on purpose: the audit log records
what changed in the database, and support needs to match it to a row.

---

## Appendix · Every operation at a glance

| # | Method | Path | Perm |
|---|---|---|---|
| A1 | GET | `/v1/setups` | R |
| A2 | POST | `/v1/setups` | C |
| A3 | GET | `/v1/setups/{id}` | R |
| A4 | POST | `/v1/setups/{id}/transitions` | by event |
| A5 | GET | `/v1/setups/{id}/load-summary` | R |
| A6 | GET | `/v1/setups/{id}/phase-history` | R |
| A7 | GET | `/v1/setups/{id}/checks` | R |
| A8 | GET | `/v1/setups/{id}/preview` | R |
| A9 | GET | `/v1/setups/{id}/validation-report` | R |
| A10 | GET | `/v1/setups/{id}/reconciliation-report` | R |
| A11 | GET | `/v1/setups/{id}/cancellation-report` | R |
| A12 | GET | `/v1/setups/{id}/validation-runs` | R |
| A13 | POST | `/v1/setups/{id}/validation-runs` | V |
| A14 | GET | `/v1/validation-runs/{runId}` | R |
| B1 | GET | `/v1/setups/{id}/plans` | R |
| B2 | GET | `/v1/setups/{id}/plans/{code}` | R |
| B3 | PATCH | `/v1/setups/{id}/plans/{code}` | E |
| B4 | PATCH | `/v1/setups/{id}/plans` | E |
| B5 | POST | `/v1/setups/{id}/plans/base-mappings/import` | E |
| B6 | GET | `/v1/setups/{id}/going-away` | R |
| B7 | POST | `/v1/setups/{id}/going-away` | E |
| B8 | PATCH | `/v1/setups/{id}/going-away` | E |
| B9 | PUT | `/v1/setups/{id}/plans/{code}/going-away` | E |
| B10 | DELETE | `/v1/setups/{id}/plans/{code}/going-away` | E |
| C1 | GET | `/v1/setups/{id}/carrier-mapping` | R |
| C2 | GET | `/v1/benefit-types` | R |
| C3 | POST | `/v1/benefit-types` | E |
| C4 | PATCH | `/v1/benefit-types/{code}` | E |
| C5 | GET | `/v1/offering-carriers` | R |
| C6 | POST | `/v1/offering-carriers` | E |
| C7 | GET | `/v1/offering-carriers/{id}` | R |
| C8 | PATCH | `/v1/offering-carriers/{id}` | E |
| C9 | DELETE | `/v1/offering-carriers/{id}` | E |
| C10 | GET | `/v1/offering-carriers/{id}/availability` | R |
| C11 | POST | `/v1/offering-carriers/{id}/availability` | E |
| C12 | DELETE | `/v1/offering-carriers/{id}/availability/{rowId}` | E |
| C13 | POST | `/v1/offering-carriers/{id}/availability/import` | E |
| D1 | GET | `/v1/cohorts` | R |
| D2 | POST | `/v1/cohorts` | E |
| D3 | GET | `/v1/cohorts/{id}` | R |
| D4 | PATCH | `/v1/cohorts/{id}` | E |
| D5 | POST | `/v1/cohorts/{id}/plan-years` | E |
| D6 | PATCH | `/v1/cohorts/{id}/plan-years/{planYearId}` | E |
| D7 | DELETE | `/v1/cohorts/{id}/plan-years/{planYearId}` | E |
| D8 | GET | `/v1/rule-sets` | R |
| D9 | POST | `/v1/rule-sets` | E |
| D10 | GET | `/v1/rule-sets/{id}` | R |
| D11 | PATCH | `/v1/rule-sets/{id}` | E |
| D12 | DELETE | `/v1/rule-sets/{id}` | E |
| D13 | POST | `/v1/rule-sets/{id}/end` | E |
| D14 | POST | `/v1/rule-sets/{id}/flags` | E |
| D15 | PATCH | `/v1/rule-sets/{id}/flags/{flagId}` | E |
| D16 | DELETE | `/v1/rule-sets/{id}/flags/{flagId}` | E |
| D17 | POST | `/v1/rule-sets/{id}/configs` | E |
| D18 | PATCH | `/v1/rule-sets/{id}/configs/{configId}` | E |
| D19 | DELETE | `/v1/rule-sets/{id}/configs/{configId}` | E |
| D20 | GET | `/v1/carrier-rules` | R |
| D21 | POST | `/v1/carrier-rules` | E |
| D22 | GET | `/v1/carrier-rules/{id}` | R |
| D23 | PATCH | `/v1/carrier-rules/{id}` | E |
| D24 | DELETE | `/v1/carrier-rules/{id}` | E |
| D25 | PUT | `/v1/carrier-rules/{id}/primary-carriers` | E |
| D26 | GET | `/v1/bundles` | R |
| D27 | POST | `/v1/bundles` | E |
| D28 | GET | `/v1/bundles/{id}` | R |
| D29 | PATCH | `/v1/bundles/{id}` | E |
| D30 | DELETE | `/v1/bundles/{id}` | E |
| D31 | GET | `/v1/bundles/{id}/plans` | R |
| D32 | POST | `/v1/bundles/{id}/plans` | E |
| D33 | PATCH | `/v1/bundles/{id}/plans/{planId}` | E |
| D34 | DELETE | `/v1/bundles/{id}/plans/{planId}` | E |
| D35 | POST | `/v1/bundles/{id}/plans/import` | E |
| D36 | POST | `/v1/bundles/{id}/quarters` | E |
| D37 | PATCH | `/v1/bundles/{id}/quarters/{quarterId}` | E |
| D38 | DELETE | `/v1/bundles/{id}/quarters/{quarterId}` | E |
| D39 | PUT | `/v1/bundles/{id}/naics-codes` | E |
| D40 | PUT | `/v1/bundles/{id}/disability-options` | E |
| D41 | PUT | `/v1/bundles/{id}/default-plans` | E |
| D42 | GET | `/v1/disability-options` | R |
| D43 | POST | `/v1/disability-options` | E |
| D44 | GET | `/v1/disability-options/{id}` | R |
| D45 | PATCH | `/v1/disability-options/{id}` | E |
| D46 | DELETE | `/v1/disability-options/{id}` | E |
| D47 | POST | `/v1/disability-options/{id}/plans` | E |
| D48 | PATCH | `/v1/disability-options/{id}/plans/{planId}` | E |
| D49 | DELETE | `/v1/disability-options/{id}/plans/{planId}` | E |
| D50 | GET | `/v1/excess-options` | R |
| D51 | POST | `/v1/excess-options` | E |
| D52 | PATCH | `/v1/excess-options/{id}` | E |
| D53 | DELETE | `/v1/excess-options/{id}` | E |
| D54 | GET | `/v1/voluntary-plan-types` | R |
| D55 | POST | `/v1/voluntary-plan-types` | E |
| D56 | PATCH | `/v1/voluntary-plan-types/{id}` | E |
| D57 | DELETE | `/v1/voluntary-plan-types/{id}` | E |
| E1 | GET | `/v1/plans` | R or S |
| E2 | GET | `/v1/plans/{code}` | R or S |
| E3 | GET | `/v1/offerings` | R |
| F1 | GET | `/v1/renewal-windows` | R |
| F2 | POST | `/v1/renewal-windows` | W |
| F3 | PATCH | `/v1/renewal-windows/{id}` | W |
| F4 | GET | `/v1/validation-rules` | R |
| F5 | POST | `/v1/validation-rules` | RW |
| F6 | GET | `/v1/validation-rules/{ruleId}` | R |
| F7 | PATCH | `/v1/validation-rules/{ruleId}` | RW / RA |
| F8 | POST | `/v1/validation-rules/test-runs` | RW |
| F9 | GET | `/v1/audit-entries` | R |

**106 operations.** A 14 · B 10 · C 13 · D 57 · E 3 · F 9.
