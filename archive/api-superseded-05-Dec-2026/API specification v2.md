# BSS Data Setup — API specification v2 (for review)

| Field | Value |
|---|---|
| Status | **Proposal. Nothing is built.** Review and confirm before any code changes. |
| Replaces | `docs/api/openapi.yaml` v1.4 — 41 operations, 27 paths |
| Sources | Every screen in `apps/ui-hw-bss-datasetup`, the current OpenAPI, PRD FR-01 to FR-46, TDD 8.2 |
| Written | 30-Nov-2026 |

> **How to read the JSON in this document.** Every block is labelled either
> **CURRENT — the problem** (what the running API returns today) or
> **PROPOSED** (what I want to build). Every block is valid JSON. Where an array is
> shortened, the note is outside the block, never inside it.

---

## 1. The answer first — bundles, before and after

### CURRENT — the problem

`GET /v1/bundles?exchange=TN-III&quarter=Q1&planYear=2026`

```json
{
  "group": "bundles",
  "rootEditable": true,
  "root": {
    "key": "root",
    "path": "bundles",
    "mode": "IDENTITY",
    "dated": true,
    "columns": [
      { "name": "name",        "json": "name",       "type": "STRING", "required": true,  "maxLength": 255 },
      { "name": "bundle_type", "json": "bundleType", "type": "STRING", "required": false, "maxLength": 255 }
    ]
  },
  "parts": [
    {
      "key": "plans",
      "path": "plans",
      "mode": "VERSIONED",
      "dated": true,
      "linkJson": "bundleId",
      "uploadTarget": "bundle-plans",
      "columns": [
        { "name": "bundle_id",              "json": "bundleId",            "type": "LONG",   "required": true, "maxLength": 0,  "refTable": "bundle" },
        { "name": "offering_carrier_id",    "json": "offeringCarrierId",   "type": "LONG",   "required": true, "maxLength": 0,  "refTable": "offering_carrier" },
        { "name": "base_benefit_plan_code", "json": "baseBenefitPlanCode", "type": "STRING", "required": true, "maxLength": 32 },
        { "name": "benefit_type_code",      "json": "benefitTypeCode",     "type": "STRING", "required": true, "maxLength": 10, "refTable": "benefit_type" }
      ]
    }
  ],
  "items": [
    {
      "id": 1,
      "effectiveDate": "2025-01-01",
      "endDate": "9999-12-31",
      "name": "Q1 Low",
      "bundleType": "STATIC",
      "createdBy": "migration",
      "createdAt": "2026-11-28T23:43:23.175152",
      "status": "ACTIVE",
      "plans": [
        {
          "id": 1,
          "bundleId": 1,
          "offeringCarrierId": 8,
          "baseBenefitPlanCode": "B-AEIL-HSA-S2000",
          "effectiveDate": "2026-01-01",
          "endDate": "9999-12-31",
          "benefitTypeCode": "MED",
          "createdBy": "migration",
          "createdAt": "2026-11-28T23:43:23.17918",
          "status": "ACTIVE"
        }
      ]
    }
  ]
}
```

Shortened for this document: 4 more entries in `parts`, 139 more plans in that bundle, 4 more bundles.
The real response is **237,894 bytes**.

What is wrong with it:

| In the response | Why it should not be there |
|---|---|
| `group`, `root`, `parts`, `key`, `path`, `mode`, `dated` | Describes how the UI should build a form. Not data. |
| `columns` with `type`, `required`, `maxLength`, `refTable` | That is the OpenAPI schema, sent again at run time on every call. |
| `linkJson`, `uploadTarget`, `rootEditable` | UI wiring leaking into the contract. |
| `bundleId` on every child row | The child is already inside its bundle. |
| `createdBy`, `createdAt` | Storage bookkeeping. That is what the audit log is for. |
| `endDate: "9999-12-31"` | A database sentinel. "No end date" is `null`. |
| `offeringCarrierId: 8` with no name | The screen has to fetch carriers separately just to print "Aetna Illinois". |
| 907 plans in one response | No paging. One bundle alone is 139,240 bytes. |

### PROPOSED

`GET /v1/bundles?exchange=TN-III&quarter=Q1&planYear=2026&page=0&size=20`

```json
{
  "content": [
    {
      "id": 1,
      "name": "Q1 Low",
      "type": "STATIC",
      "effectiveFrom": "2025-01-01",
      "effectiveTo": null,
      "status": "ACTIVE",
      "planCount": 140,
      "quarters": [
        {
          "id": 1,
          "cohort": { "id": 1, "quarter": "Q1" },
          "ruleSet": { "id": 1, "name": "Exchange rules" },
          "effectiveFrom": "2025-01-01",
          "effectiveTo": null,
          "status": "ACTIVE"
        }
      ],
      "naicsCodes": ["541611", "541330", "236220", "561320"],
      "disabilityOptions": [
        { "id": 2, "description": "LTD 60% only" },
        { "id": 7, "description": "Standalone LTD 50%" }
      ],
      "defaultPlans": [
        { "benefitType": { "code": "LIFE", "name": "Basic Life" }, "planCode": "ML-1053" },
        { "benefitType": { "code": "LTD", "name": "Long-Term Disability" }, "planCode": "ML-1058" }
      ]
    }
  ],
  "page": { "number": 0, "size": 20, "totalElements": 5, "totalPages": 1 }
}
```

Shortened for this document: 4 more bundles in `content`. The real response is **4,066 bytes**.

Bundle plans are not embedded — 512 rows for one bundle. They have their own paged endpoint.

`GET /v1/bundles/1/plans?page=0&size=50`

```json
{
  "content": [
    {
      "id": 1,
      "basePlan": { "code": "B-AEIL-HSA-S2000", "description": "Aetna IL HSA $2,000" },
      "carrier": { "id": 8, "name": "Aetna Illinois" },
      "benefitType": { "code": "MED", "name": "Medical" },
      "effectiveFrom": "2026-01-01",
      "effectiveTo": null,
      "status": "ACTIVE"
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 140, "totalPages": 3 }
}
```

Shortened for this document: 49 more plans on this page. The real page is **13,166 bytes**.

### Measured on your running data (setup #2, TN-III Q1 2026, 907 bundle plans)

| | Current | Proposed |
|---|---|---|
| Opening the Bundles screen | 237,894 bytes | **4,066 bytes** |
| of which schema metadata | 2,716 bytes | **0** |
| Largest bundle (512 plans) | 139,240 bytes, unavoidable | **13,166 bytes** per page of 50, on demand |

### Writing to it

```
POST /v1/bundles/1/plans?setupId=2
```
```json
{ "basePlanCode": "B-AEIL-HSA-S2000", "carrierId": 8, "benefitTypeCode": "MED" }
```
→ `201 Created`, `Location: /v1/bundles/1/plans/873`

```
PUT /v1/bundles/1/naics-codes?setupId=2
```
```json
{ "codes": ["541611", "541330", "236220"] }
```
→ `200 OK`
```json
{ "codes": ["541611", "541330", "236220"], "added": 0, "ended": 1 }
```

The NAICS codes are a set the user ticks, so the whole set is replaced in one call. The server applies
BR-03: a code added starts on the plan-year start date, a code removed ends the day before it.

---

## 2. Review of the current API

Severity: **A** = must fix before this is published · **B** = fix now while it is cheap · **C** = worth doing.

### A-1 · The configuration API returns table metadata, not data

Section 1 above. Nine generic operations (`/v1/{group}`, `/v1/{group}/{id}/{part}/{partId}`) stand in for
17 database tables and describe none of them. In the contract every response is
`additionalProperties: true`; in Java every row is `Map<String, Object>`. No client can generate a model,
and there is no type check anywhere between the database and the screen.

This is the area you flagged. It was my design, and it was wrong.

### A-2 · `/v1/plans` serves three audiences through one operation

| Scope | Who | Needs |
|---|---|---|
| `setupRequestId` | CDM / Business, Phase 03 | editable work list, classification, suggestions, bulk changes |
| `exchange` + `quarter` + `planYear` | everyone, read-only screen | live plans of a quarter |
| `quarter` + `asOf` + `status=ACTIVE` | service accounts, downstream | active plans only, different permission |

One response schema carries the union of all three, each field commented with when it is populated.
A service account calling the wrong scope gets a 403 from an endpoint it is allowed to call.

### A-3 · `include=` hides whole screens

`GET /v1/setups/{id}?include=loadSummary,goingAway,phaseHistory,carrierMapping` — four unrelated datasets
behind one operation. `carrierMapping` alone is the main table of the Phase 02 screen. The response type
has four optional fields that are `null` on nearly every call, and nothing can be cached or permissioned
per dataset.

### A-4 · `goingAway` is a command inside a PATCH field — decision D-32, my error

```
PATCH /v1/plans/KP-1043?setupRequestId=2
```
```json
{ "goingAway": { "action": "END", "reason": "Carrier withdrew the plan" } }
```

`action` is a verb, not a value, and it cannot be combined with any other field in the body — enforced at
run time with a 400 ("goingAway is sent on its own"). When a field in a PATCH body is mutually exclusive
with every other field, it is not a field. **I recommend reverting that part of D-32.**

### B-1 · Collections that grow are not paged

`/v1/offering-carriers`, `/v1/validation-rules`, carrier availability (thousands of ZIP rows, readable
only through `include=availability`), and every configuration collection. `/v1/plans` is paged, but the UI
calls `allPages()` and pulls 1,163 plans in two calls of 1,000 — the page size exists to be worked around.

### B-2 · `GET /v1/setups/{id}/reports/{kind}` returns five different schemas

Typed as `Object` in the contract. `kind=checks` also requires a `phase` parameter that the other four
reject. One path, five response types, one conditional parameter.

### B-3 · `POST /v1/uploads?target=` is three different imports

Bundle plans, carrier availability and base mappings have different CSV columns, different validation and
different per-row outcomes, behind one multipart endpoint with a string discriminator.

### B-4 · Optimistic locking is ad hoc

Configuration changes send `updatedAt` in the request body and get `409 stale-update`. Nothing else has
concurrency control. Two users on the Phase 03 plan list overwrite each other silently.

### C-1 · `setupRequestId` as a query parameter on writes

`POST /v1/offering-carriers?setupRequestId=42`. The setup is not a filter: it supplies the effective date,
the lock and the audit context, and the call fails without it. Defensible, but it must be documented as a
context parameter rather than looking optional.

### C-2 · Naming is inconsistent

`/audit-log` (not a collection noun) beside `/offering-carriers`; `newPlans` meaning a count in one place
and a list in another; `situs` never explained in the contract.

### What is already right and stays

RFC 7807 problem responses with a `type` URN per error code. `POST /setups/{id}/transitions` as one
endpoint for the workflow state machine — that really is one business thing. The `status` field
(`ACTIVE`, `FUTURE`, `EXPIRED`) on dated rows. `include=` for genuinely optional detail on one object.

---

## 3. Design rules

The catalogue follows from these. If a rule is wrong, everything built on it is wrong — argue here first.

**R1 · A resource is a business object.** No `root`, `parts`, `columns`, `mode`, `linkJson`,
`uploadTarget`, `rootEditable` in any data response, ever.

**R2 · Types live in the contract, not in the payload.** Field names, types, lengths and required flags
are in OpenAPI. The UI generates its models from it.

**R3 · A reference is an object, never a bare id.**
`"carrier": { "id": 8, "name": "Aetna Illinois" }` — never `"offeringCarrierId": 8` alone. A caller must
be able to render a row without a second call.

**R4 · No storage detail.** No `createdBy`, `createdAt`, `updatedBy`, `updatedAt` in read models, no
surrogate ids of link rows, no `9999-12-31`. An open end date is `"effectiveTo": null`.

**R5 · One audience per operation.** Different fields, permissions or page sizes mean different operations.

**R6 · Every collection is paged,** same envelope, same `page` / `size` / `sort` parameters. A collection
that is always small (≤ 50 rows) may be embedded in its parent instead — but then it is never paged.

**R7 · Sub-resources for owned things, query scope for shared things.** A bundle plan belongs to a bundle
→ `/v1/bundles/{id}/plans`. A carrier is shared → `/v1/offering-carriers`, with `setupId` as write context.

**R8 · Commands are endpoints, not fields.** `POST …/end`, `POST …/transitions`, `PUT …/going-away`.
Never an `action` field inside a PATCH body.

**R9 · A set the user ticks is replaced whole.** `PUT /v1/bundles/{id}/naics-codes` with the full list.
Three endpoints fewer per set, and it matches how the screen works.

**R10 · Concurrency with ETag.** Item GET returns `ETag`; item PATCH / PUT / DELETE requires `If-Match`;
`412` on mismatch. Replaces the `updatedAt` field.

**R11 · Names.** Paths plural and kebab-case. Fields camelCase, no abbreviations, no internal jargon.
Dates `effectiveFrom` / `effectiveTo`. Counts end in `Count`. Booleans read as statements.

**R12 · Scope parameters are the same everywhere.** `setupId` **or** `exchange` + `quarter` + `planYear`
**or** `quarter` + `asOf`. Never two together; a mixed scope is `400`.

### Shapes every endpoint shares

Page envelope:

```json
{
  "content": [],
  "page": { "number": 0, "size": 50, "totalElements": 1163, "totalPages": 24 }
}
```

Problem response (RFC 7807, unchanged from today):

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

Dated row — every configuration row carries these four fields:

```json
{
  "id": 42,
  "effectiveFrom": "2027-01-01",
  "effectiveTo": null,
  "status": "FUTURE"
}
```

`status` is `ACTIVE` (in effect today), `FUTURE` (starts later) or `EXPIRED` (already ended).

Status codes: `400` validation · `401` no identity · `403` wrong role · `404` not found ·
`409` business rule · `412` stale (`If-Match`) · `422` phase checks failed · `423` setup locked ·
`503` BPL unavailable.

---

## 4. The resource model

| Resource | Path | Scope |
|---|---|---|
| Setup | `/v1/setups` | own |
| Setup plan | `/v1/setups/{id}/plans` | — |
| Going-away decision | `/v1/setups/{id}/going-away` | — |
| Carrier mapping | `/v1/setups/{id}/carrier-mapping` | — |
| Validation run | `/v1/setups/{id}/validation-runs`, `/v1/validation-runs/{runId}` | — |
| Renewal window | `/v1/renewal-windows` | own |
| Offering carrier | `/v1/offering-carriers` | setup \| quarter |
| Carrier availability | `/v1/offering-carriers/{id}/availability` | setup \| quarter |
| Benefit type | `/v1/benefit-types` | setup |
| Cohort | `/v1/cohorts` | setup \| quarter |
| Rule set | `/v1/rule-sets` | setup \| quarter |
| Carrier rule | `/v1/carrier-rules` | setup \| quarter |
| Bundle | `/v1/bundles` | setup \| quarter |
| Disability option | `/v1/disability-options` | setup \| quarter |
| Excess option | `/v1/excess-options` | setup \| quarter |
| Voluntary plan type | `/v1/voluntary-plan-types` | setup \| quarter |
| Live plan | `/v1/plans` | quarter \| consumer |
| Offering overview | `/v1/offerings` | plan year |
| Validation rule | `/v1/validation-rules` | own |
| Audit entry | `/v1/audit-entries` | own |

---

## 5. Endpoint catalogue

`R` read · `E` phase edit · `W` window write · `C` request create · `V` validation run ·
`RW` / `RA` rule write / approve · `S` service account (`bss-setup:active-plans:read`)

### 5.1 Setups and workflow — 14

| # | Method and path | Purpose | Perm |
|---|---|---|---|
| 1 | `GET /v1/setups` | List, paged; filter exchange, quarter, planYear, status | R |
| 2 | `POST /v1/setups` | Create for an open window (FR-02) | C |
| 3 | `GET /v1/setups/{id}` | One setup — no includes | R |
| 4 | `POST /v1/setups/{id}/transitions` | Every workflow event (FR-21–34) | by event |
| 5 | `GET /v1/setups/{id}/load-summary` | What the BPL load produced (FR-05) | R |
| 6 | `GET /v1/setups/{id}/phase-history` | Phase and status changes, paged | R |
| 7 | `GET /v1/setups/{id}/checks?phase=` | Checks run now, not stored (FR-21) | R |
| 8 | `GET /v1/setups/{id}/preview` | What activation will do (FR-24) | R |
| 9 | `GET /v1/setups/{id}/validation-report` | Stored full-validation report | R |
| 10 | `GET /v1/setups/{id}/reconciliation-report` | Live vs approved (FR-31) | R |
| 11 | `GET /v1/setups/{id}/cancellation-report` | What a cancel removed (FR-33) | R |
| 12 | `GET /v1/setups/{id}/validation-runs` | Stored runs, newest first, paged | R |
| 13 | `POST /v1/setups/{id}/validation-runs` | Run validation now (FR-41) | V |
| 14 | `GET /v1/validation-runs/{runId}` | One run with results and offending rows | R |

Fixes A-3 and B-2.

### 5.2 Phase 03 — the setup's plans — 10

| # | Method and path | Purpose | Perm |
|---|---|---|---|
| 15 | `GET /v1/setups/{id}/plans` | Work list, paged; filter classification, carrier, search, `withoutCarrier` | R |
| 16 | `GET /v1/setups/{id}/plans/{code}` | One plan with regions and base mapping; `ETag` | R |
| 17 | `PATCH /v1/setups/{id}/plans/{code}` | Change one plan (FR-10–13); `If-Match` | E |
| 18 | `PATCH /v1/setups/{id}/plans` | Same change for many, all or none | E |
| 19 | `POST /v1/setups/{id}/plans/base-mappings/import` | Base plan corrections, CSV (DD-10) | E |
| 20 | `GET /v1/setups/{id}/going-away` | The going-away list, paged | R |
| 21 | `POST /v1/setups/{id}/going-away` | End continuing plans manually (FR-12) | E |
| 22 | `PATCH /v1/setups/{id}/going-away` | One decision for many plans | E |
| 23 | `PUT /v1/setups/{id}/plans/{code}/going-away` | Decide one plan | E |
| 24 | `DELETE /v1/setups/{id}/plans/{code}/going-away` | Remove a manual entry | E |

Fixes A-2 and A-4.

### 5.3 Phase 02 — benefit types and carriers — 13

| # | Method and path | Purpose | Perm |
|---|---|---|---|
| 25 | `GET /v1/setups/{id}/carrier-mapping` | The screen's table, paged | R |
| 26 | `GET /v1/benefit-types` | With `setupId`, marked new / mapped with counts | R |
| 27 | `POST /v1/benefit-types` | Create a BSS type as a mapping target (DD-2) | E |
| 28 | `PATCH /v1/benefit-types/{code}` | Map or clear the mapping (BR-08) | E |
| 29 | `GET /v1/offering-carriers` | Paged; scope + `include=nameHistory,planCount` | R |
| 30 | `POST /v1/offering-carriers` | Create with a unique name (FR-08) | E |
| 31 | `GET /v1/offering-carriers/{id}` | One carrier; `ETag` | R |
| 32 | `PATCH /v1/offering-carriers/{id}` | Rename or remap; `If-Match` | E |
| 33 | `DELETE /v1/offering-carriers/{id}` | Remove one nothing uses (DD-9) | E |
| 34 | `GET /v1/offering-carriers/{id}/availability` | ZIP / county / state rows, paged | R |
| 35 | `POST /v1/offering-carriers/{id}/availability` | Add one row | E |
| 36 | `DELETE /v1/offering-carriers/{id}/availability/{rowId}` | Remove one row | E |
| 37 | `POST /v1/offering-carriers/{id}/availability/import` | ZIP list, CSV | E |

Fixes A-3, B-1, B-3.

### 5.4 Phase 04 — plan-year configuration — 57

Replaces the nine generic operations. Six resources, each typed.

**Cohorts — 7**

| # | Method and path |
|---|---|
| 38 | `GET /v1/cohorts` — each with its plan years |
| 39 | `POST /v1/cohorts` |
| 40 | `GET /v1/cohorts/{id}` |
| 41 | `PATCH /v1/cohorts/{id}` |
| 42 | `POST /v1/cohorts/{id}/plan-years` — add the new plan year (FR-16) |
| 43 | `PATCH /v1/cohorts/{id}/plan-years/{planYearId}` |
| 44 | `DELETE /v1/cohorts/{id}/plan-years/{planYearId}` |

**Rule sets — 12**

| # | Method and path |
|---|---|
| 45–46 | `GET`, `POST` `/v1/rule-sets` |
| 47–49 | `GET`, `PATCH`, `DELETE` `/v1/rule-sets/{id}` |
| 50 | `POST /v1/rule-sets/{id}/end` — cascades to flags, configs, carrier rules, supplements |
| 51–53 | `POST` `…/{id}/flags`; `PATCH`, `DELETE` `…/flags/{flagId}` |
| 54–56 | `POST` `…/{id}/configs`; `PATCH`, `DELETE` `…/configs/{configId}` |

Flags and configs are embedded in the rule set read (≤ ~20 rows each, R6).

**Carrier rules — 6**

| # | Method and path |
|---|---|
| 57–58 | `GET`, `POST` `/v1/carrier-rules` |
| 59–61 | `GET`, `PATCH`, `DELETE` `/v1/carrier-rules/{id}` |
| 62 | `PUT /v1/carrier-rules/{id}/primary-carriers` — whole set (R9) |

**Bundles — 16**

| # | Method and path | Note |
|---|---|---|
| 63–64 | `GET`, `POST` `/v1/bundles` | read embeds the small children |
| 65–67 | `GET`, `PATCH`, `DELETE` `/v1/bundles/{id}` | |
| 68 | `GET /v1/bundles/{id}/plans` | **paged** — 512 rows for TN-III |
| 69–71 | `POST` `…/plans`; `PATCH`, `DELETE` `…/plans/{planId}` | |
| 72 | `POST /v1/bundles/{id}/plans/import` | CSV |
| 73–75 | `POST` `…/quarters`; `PATCH`, `DELETE` `…/quarters/{quarterId}` | bundle in a quarter under a rule set |
| 76 | `PUT /v1/bundles/{id}/naics-codes` | whole set (R9) |
| 77 | `PUT /v1/bundles/{id}/disability-options` | whole set (R9) |
| 78 | `PUT /v1/bundles/{id}/default-plans` | whole set, one per benefit type (R9) |

**Disability options — 8**

| # | Method and path |
|---|---|
| 79–80 | `GET`, `POST` `/v1/disability-options` |
| 81–83 | `GET`, `PATCH`, `DELETE` `/v1/disability-options/{id}` |
| 84–86 | `POST` `…/{id}/plans`; `PATCH`, `DELETE` `…/plans/{planId}` |

**Supplements — 8**

| # | Method and path |
|---|---|
| 87–88 | `GET`, `POST` `/v1/excess-options` |
| 89–90 | `PATCH`, `DELETE` `/v1/excess-options/{id}` |
| 91–92 | `GET`, `POST` `/v1/voluntary-plan-types` |
| 93–94 | `PATCH`, `DELETE` `/v1/voluntary-plan-types/{id}` |

Both scoped by `?ruleSetId=` plus the standard scope.

**`DELETE` and `end`** — see decision C-4. The tables above fold them: `DELETE` means "remove this from
the new plan year", and the server applies BR-03 — a row already in effect is ended the day before the new
plan year; a row that starts with it is deleted. Only rule sets keep a separate `POST …/end`, because
ending one cascades and should be deliberate.

### 5.5 Live offering, read-only — 3

| # | Method and path | Purpose | Perm |
|---|---|---|---|
| 95 | `GET /v1/plans` | Live plans of a quarter, **or** active plans for consumers (`state` / `region` / `bundle`, D-30) | R or S |
| 96 | `GET /v1/plans/{code}` | One live plan | R or S |
| 97 | `GET /v1/offerings` | Home and overview tiles (FR-46) | R |

The read-only configuration screens reuse 38–94 with the `exchange` + `quarter` + `planYear` scope.

### 5.6 Library and admin — 9

| # | Method and path | Purpose | Perm |
|---|---|---|---|
| 98 | `GET /v1/renewal-windows` | Paged | R |
| 99 | `POST /v1/renewal-windows` | Open one (FR-01) | W |
| 100 | `PATCH /v1/renewal-windows/{id}` | Change its dates | W |
| 101 | `GET /v1/validation-rules` | Paged; filter area, severity, status | R |
| 102 | `POST /v1/validation-rules` | Add as DRAFT v1 | RW |
| 103 | `GET /v1/validation-rules/{ruleId}` | `include=versions` | R |
| 104 | `PATCH /v1/validation-rules/{ruleId}` | New draft, approve or retire (four eyes, FR-42) | RW / RA |
| 105 | `POST /v1/validation-rules/test-runs` | Test a rule or a draft; stores nothing | RW |
| 106 | `GET /v1/audit-entries` | Paged; filter setup, table, key, user, dates | R |

**Total: 106 operations on 66 paths.** Today: 41 on 27. Section 7 explains the increase.

---

## 6. More worked examples

### 6.1 Phase 02 carrier mapping

`GET /v1/setups/2/carrier-mapping`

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
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 11, "totalPages": 1 }
}
```

Shortened: 10 more BPL carriers. Its own endpoint, not `include=carrierMapping` on the setup.

### 6.2 A going-away decision

```
PUT /v1/setups/2/plans/KP-1043/going-away
If-Match: "7"
```
```json
{ "decision": "CONFIRMED" }
```
→ `200 OK`
```json
{
  "planCode": "KP-1043",
  "source": "MISSING_FROM_BPL",
  "decision": "CONFIRMED",
  "reason": null,
  "decidedBy": "jdoe",
  "decidedAt": "2026-11-30T09:12:04Z",
  "endsOn": "2026-12-31"
}
```

`endsOn` is computed and returned, so the screen does not have to know BR-02.
For many plans at once: `PATCH /v1/setups/2/going-away`

```json
{ "planCodes": ["KP-1043", "BS-1018"], "decision": "CONFIRMED" }
```

### 6.3 A check that names its records

`GET /v1/setups/2/checks?phase=P02`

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
        {
          "carrier": { "id": 1, "name": "Kaiser California" },
          "planCode": "KP-1153",
          "situs": "GA"
        },
        {
          "carrier": { "id": 2, "name": "Kaiser Colorado" },
          "planCode": "KP-1154",
          "situs": "GA"
        }
      ],
      "link": {
        "screen": "benefit-types-carriers",
        "filter": { "carrierIds": [1, 2] }
      }
    }
  ]
}
```

Shortened: 2 more rows. `rows` carry named references (R3) and `link` tells the screen where to send the
user, instead of the UI guessing from field names as `blocker-panel.ts` does today.

### 6.4 The setup's plan list

`GET /v1/setups/2/plans?classification=NEW&withoutCarrier=true&page=0&size=50`

```json
{
  "content": [
    {
      "code": "KP-2201",
      "name": "Kaiser HMO Gold 2027",
      "classification": "NEW",
      "benefitType": { "code": "MED", "name": "Medical" },
      "bplCarrier": "Kaiser Permanente",
      "carrier": null,
      "carrierSuggestion": { "source": "UNRESOLVED", "carrier": null },
      "situs": "CA",
      "planCategory": "HMO",
      "effectiveFrom": "2027-01-01",
      "effectiveTo": null,
      "regions": [
        { "code": "CA-N", "isMandatory": true }
      ],
      "baseMapping": {
        "basePlanCode": "B-KPCA-HMO-G2000",
        "description": "Kaiser CA HMO Gold $2,000",
        "carrier": { "id": 1, "name": "Kaiser California" }
      }
    }
  ],
  "page": { "number": 0, "size": 50, "totalElements": 12, "totalPages": 1 }
}
```

`carrier` is `null` because this plan has none yet — that is the point of the filter. No
`offeringCarrierId`, no `suggestionSource` string to decode, no `setupRequestId` echoed on every row.

---

## 7. What this costs, and what I need you to decide

### Every screen still loads in one call per panel

| Screen | Calls |
|---|---|
| Home | 97, 1, 98 |
| Setups | 1, 98, 97 |
| Setup overview | 3, 6, plus one report by status |
| Benefit types and carriers (02) | 25, 26, 29, 7 |
| Plan mapping (03) | 15, 20, 29, 26, 7 |
| Plan-year setup (04) | one of 38 / 45 / 57 / 63 / 79 / 87 + 91, plus 7 |
| Validation | 12, 14 |
| Review and approve (05) | 8, 29 |
| History | 6 |
| Renewal windows | 98, 97 |
| Plans, read only | 95, 29, 26, 68 |
| Carriers, read only | 29, 34 |
| Rules and configs, read only | 38 / 45 / 57 / 63 / 79 / 87 + 91 |
| Offering overview | 97 |
| Active plans | 95 |
| Validation rule library | 101, 103, 105, 1 |
| Audit log | 106 |

No screen needs a lookup call purely to turn an id into a name.

### Counts

| | Today | Proposed |
|---|---|---|
| Operations | 41 | 106 |
| Paths | 27 | 66 |
| Untyped operations | 9 | 0 |
| Operations returning `Object` or `additionalProperties: true` | 10 | 0 |

**The increase is the point.** Today's 41 includes nine operations standing in for 17 tables without
describing any of them. Typed REST costs endpoints and buys a contract clients can generate code from,
plus error messages that name the field that is wrong.

If 106 is more than you want, the lever is R9: more whole-set `PUT` collections. Applying it to rule-set
flags and configs and to disability-option plans takes it to about 92, at the cost of partial updates.

### Work

| Area | Scope |
|---|---|
| OpenAPI | Rewrite; about 60 new schemas |
| Backend | Replace `ConfigGroup*` and `ConfigResource*` with six typed services, DAOs and controllers; split plan reads; going-away back to its own resource; typed reports; ETag |
| UI | Generated models; rewrite `configuration.api.ts`, `config-group.ts`, `config-refs.ts`, the Phase 02 / 03 / 04 facades |
| Database | **No change.** Same tables, same migrations, same data. |
| Documents | TDD 8.2 and 10, API design; decisions D-26, D-31, D-32 superseded |

About one working week, resource by resource, each checked in the browser before the next.

### Decisions

| # | Question | My recommendation |
|---|---|---|
| **C-1** | Four typed report endpoints (8–11) instead of `reports/{kind}`? | **Yes.** One path returning five schemas cannot be typed. |
| **C-2** | Replace `include=` on the setup with sub-resources (5, 6, 25)? | **Yes** for the four current includes. Keep `include=` only for optional detail on one object. |
| **C-3** | Revert D-32's going-away merge — back to its own sub-resource (20–24)? | **Yes.** The one change where I made the contract worse to make the count smaller. |
| **C-4** | Fold `end` into `DELETE`, server applies BR-03? | **Yes**, except rule sets, where ending cascades. |
| **C-5** | Move setup plan editing to `/v1/setups/{id}/plans`? | **Yes.** Leaves `/v1/plans` read-only for live screens and consumers. |
| **C-6** | ETag / `If-Match` on every item write? | **Yes.** Replaces the ad-hoc `updatedAt`. |
| **C-7** | Build it, or patch only A-1? | **Build it.** A-1 alone is most of the work, and A-2 to A-4 live in the same files. |
| **C-8** | Break `/v1`, or publish `/v2` beside it? | **Break `/v1`.** Nothing outside this repository consumes it; the transactional service (D-30) is not built. |

Nothing is built until you confirm. If you disagree with a rule in section 3, say which one — the
catalogue follows from the rules, so changing a rule changes the catalogue.
