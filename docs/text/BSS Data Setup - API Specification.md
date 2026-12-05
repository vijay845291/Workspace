<!-- Generated from BSS Data Setup - API Specification.docx by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->

# BSS Data Setup – API Specification

| Field | Value |
|---|---|
| Page Version | 2026.12.06 v1.8. Changes are listed in the change history (section 21). |
| Primary Author | Vijay Kudikala |
| Document Contributors | To be added |
| Related documents | BSS Data Setup – PRD (requirements) · BSS Data Setup – Complex E2E Solution (architecture) · BSS Data Setup – Technical Design Document (TDD, build design) |
| Contract | OpenAPI 3.1, served by the application at /api-bs-hw-bss-datasetup/v3/api-docs; a copy is kept in docs/api/openapi-current.yaml |

This document is complete on its own: every business rule it relies on is written out where it applies. The IDs in square brackets, for example [BR-03], only trace a statement back to the PRD, E2E or TDD; you do not need those documents to read this one.

Contents

(In Word, right-click the contents and choose Update Field to refresh page numbers.)

# 1. Overview

BSS Data Setup is the yearly setup of benefit plans for the BSS exchanges. Each year, for each exchange and open-enrollment (OE) quarter, a team loads the plans that the Benefit Plan Library (BPL) sends, maps them to carriers, decides which plans go away, adjusts the plan-year configuration (rules, bundles, disability options and supplements), has the result approved by a second person, and activates it on the first day of the new plan year.

This API, api-bs-hw-bss-datasetup, serves every step: the BSS Data Setup screens (ui-hw-bss-datasetup), downstream services that read the active plans (above all the BSS transactional service), and support staff reading reports and the audit log. BPL itself is only read and never changed [BR-11].

It has 89 operations on 56 paths, grouped by screen category under one base path. Chapter 3 lists all of them; chapters 4 to 18 describe each one with its parameters, request, response, errors and an example taken from the running service; chapter 19 defines every data type.

## 1.1 Terms used in this document

| Term | Meaning |
|---|---|
| Setup | One yearly setup of one exchange, one OE quarter and one plan year. |
| Exchange | A BSS exchange, for example TN-III. |
| OE quarter | The open-enrollment quarter a client renews in, for example Q1. Each quarter has its own plan codes [BR-13]. |
| Plan-year start date | The first day of the new plan year. Everything a setup adds or changes starts on this date [BR-02]. |
| Last day of the current plan year | The day before the plan-year start date. Anything a setup stops ends on this date [BR-02]. |
| BPL | Benefit Plan Library, the source of plans, carriers, benefit types, regions and base plans. |
| BPL carrier / offering carrier | A BPL carrier is a company (Kaiser Permanente); an offering carrier is the regional carrier BSS offers plans through (Kaiser California). |
| Base plan / regional plan | A base plan groups regional plans that are the same product in different regions; bundles list base plans. |
| Live quarter | An exchange, quarter and plan year whose setup has been activated. |
| Effective-dated row | A row with a first day (effectiveFrom) and a last day (effectiveTo, absent when open-ended). |

# 2. Conventions

## 2.1 Base URL and paths

Every path in this document starts with /v1/setup and is relative to the service context path /api-bs-hw-bss-datasetup. Locally the full base URL is http://localhost:8080/api-bs-hw-bss-datasetup/v1/setup; in Stage, Support and Prod the host is the DCP API gateway of that environment.

Paths are grouped by screen category, for example /v1/setup/carrier, /v1/setup/plan-mapping or /v1/setup/bundle. The version is in the path (v1); a change that breaks clients gets a new version.

## 2.2 Authentication and permissions

In DCP the caller is identified by DCP AuthN and its permissions come from DCP AuthZ. The local build reads the caller from two headers instead: X-User-Id (the user ID) and X-User-Role (ADMIN, CDM, BUSINESS, VIEWER or SERVICE). A call without an identity gets 401; a call without the permission an operation needs gets 403.

Each operation names the one permission it needs. The roles hold these permissions:

| Permission | Allows | Roles |
|---|---|---|
| bss-setup:read | Read every screen and report | Admin, CDM, Business, Viewer |
| bss-setup:window:write | Open and change renewal windows | Admin |
| bss-setup:request:create | Create a setup | Admin, CDM |
| bss-setup:phase:edit | Change data in Phases 02 to 04, including CSV imports | Admin, CDM, Business |
| bss-setup:phase:complete | Complete a phase | Admin, CDM, Business |
| bss-setup:request:approve | Approve or return a setup they did not create | CDM, Business |
| bss-setup:request:admin | Retry, cancel, re-pull and resolve load issues | Admin |
| bss-setup:validation:run | Start a validation run | Admin, CDM, Business |
| bss-setup:rule:write | Add, change, retire and test-run validation rules | Admin |
| bss-setup:rule:approve | Approve a rule version written by someone else | Admin |
| bss-setup:active-plans:read | Read active plans (service accounts) | Service account |

The approver of a setup must not be the person who created it [BR-10], and a validation rule version must be approved by an Admin other than its author [FR-42]. The service checks both, in addition to the permission.

## 2.3 Scope: which data a read returns

Configuration and plan data exist on a timeline. Every read of setup data says which point of that timeline it wants:

| Scope | Parameters | Returns | Used by |
|---|---|---|---|
| Setup | setupId | The data of that setup: its plans, and configuration rows of its cohort on every date, each with a status (ACTIVE, FUTURE or EXPIRED). | Phase 02 to 05 screens |
| Live quarter | exchange, quarter, planYear | What is in effect on that plan year’s first day. 404 unless the quarter is live. | Read-only screens |
| Active plans | quarter, asOf | Plans active on a date (default today). | Downstream services |

Plans created by a setup are offered to no one until the setup is activated; then all of them become active together [BR-06]. The live-quarter and active-plans scopes therefore never show the data of a setup in progress.

The service sends no events or messages [D-38]. A downstream service reads the active plans with asOf when it needs them; the answer changes the moment a setup is activated, so no notification is needed. Setup activated, completed and failed are written to the service log for monitoring only.

## 2.4 Dates and the change rule

- Dates are sent and returned as yyyy-MM-dd; times as ISO date-times in the service’s time zone.

- New plans, names and configuration start on the plan-year start date, and anything that stops ends on the last day of the current plan year. An open-ended row has no effectiveTo [BR-02].

- Configuration from earlier years that has not ended continues automatically; nothing is copied. A change to a row already in effect ends that row on the last day of the current plan year and adds the changed copy from the plan-year start date. A change to a row the setup itself added (starting on the plan-year start date) is made in place [BR-03].

- A DELETE in Phases 02 to 04 means “remove from the new plan year”: a row this setup added is deleted; a row already in effect is ended on the last day of the current plan year, so earlier plan years keep it [BR-03].

- The status of a dated row is computed against today: ACTIVE (in effect today), FUTURE (starts later) or EXPIRED (already ended).

## 2.5 Writes and the edit lock

- Every write in Phases 02 to 04 takes the query parameter setupId. It is not a filter: it gives the date the change starts (the setup’s plan-year start date), the edit lock and the history the change is recorded in.

- While a setup is awaiting approval or being activated, its plans, going-away decisions and configuration cannot be changed; such writes get 423 edits-locked [FR-23].

- Every change, decision, upload and status change is recorded with who made it, when, and the old and new values [BR-12]; see the audit log.

- PATCH changes only the fields sent. PUT replaces a whole set (for example a bundle’s NAICS codes). Requests for many rows at once are all or nothing.

## 2.6 Paging and sorting

Lists that can be long are paged. They take page (from 0), size (default 50; at most 1,000 where stated, otherwise the service’s limit) and sort (field,asc or field,desc). The response is a page:

{

"content": [],

"page": {

"number": 0,

"size": 50,

"totalElements": 1163,

"totalPages": 24

}

}

Lists that are always short (for example the carriers of a setup) return a plain array.

## 2.7 JSON

Requests and responses are JSON (application/json), except CSV imports (2.9). Fields with no value are left out of responses. References to other objects are small objects with what is needed to display them, for example "carrier": { "id": 8, "name": "Aetna Illinois" }.

## 2.8 Errors

Errors follow RFC 7807 (application/problem+json). type names the error code; title is a sentence for the user; detail says what exactly is wrong; field errors are listed under errors. Example from the running service:

{

"type": "urn:bss-setup:error:window-not-open",

"title": "The renewal window is not open",

"status": 409,

"detail": "The renewal window closed on 2026-12-01",

"instance": "/api-bs-hw-bss-datasetup/v1/setup"

}

Every error code the service returns:

| Status | Code | Title | When |
|---|---|---|---|
| 400 | validation-failed | Some fields are not valid | A field is missing, too long, in the wrong format, or breaks a field rule; errors lists each field. |
| 400 | reason-required | A reason is required | Keeping a going-away plan, ending plans by hand, returning or cancelling a setup without a reason. |
| 400 | carrier-not-allowed | This carrier is not mapped to the plan’s BPL carrier | A new plan gets an offering carrier that is not mapped to its BPL carrier. |
| 400 | upload-rejected | The file cannot be processed | Not a CSV file, larger than 10 MB, or a required column is missing. |
| 401 | — | — | No caller identity. |
| 403 | forbidden | You do not have permission for this action | The caller lacks the operation’s permission (2.2). |
| 403 | approver-is-creator | The creator of a setup cannot approve it | The creator tries to approve [BR-10]. |
| 404 | not-found | Not found | Unknown setup, plan or row; a quarter that is not live; a report that does not exist yet. |
| 405 | method-not-allowed | This method is not allowed on this path | The path exists but not with this HTTP method. |
| 409 | window-not-open | The renewal window is not open | Creating a setup outside its renewal window. |
| 409 | scope-already-open | A setup already exists for this scope | A setup that is not cancelled exists for the exchange, quarter and plan year [BR-01]. |
| 409 | duplicate | This record already exists | The same row already exists (for example a carrier name or a window for the scope), or the database refuses a duplicate key. |
| 409 | carrier-in-use | This carrier is in use and cannot be removed | Removing an offering carrier that something refers to. |
| 409 | invalid-transition | This action is not allowed in the current status | A workflow event or action that the current status does not allow, or a row that cannot be changed because it already ended or other rows in effect point to it. |
| 409 | phase-out-of-order | Complete the current phase first | A later phase is completed before the current one. |
| 409 | bpl-changed | BPL data changed since the pull | Approving a setup whose BPL data changed; an Admin re-pulls first. |
| 409 | stale-update | This record was changed by someone else — reload | The row changed since it was read. |
| 422 | exit-checks-failed | The phase cannot be completed | A blocking check fails; checks lists each failure with the records to fix. |
| 423 | edits-locked | This setup is locked for review | A write to a setup that is awaiting approval or activating [FR-23]. |
| 503 | bpl-unavailable | BPL could not be read | BPL did not answer during a load, retry or re-pull. |

Each operation below lists only the errors specific to it. Any operation can also return 401, 403 and 500; any operation with parameters 400 validation-failed; any operation that names a row 404 not-found; and any write in Phases 02 to 04 423 edits-locked.

## 2.9 CSV imports

Imports take multipart/form-data with the file in the field file (CSV, at most 10 MB, first line the column names; a larger file is refused with upload-rejected before any line is read). The whole file is checked for type and columns before any line is processed. Every line then gets a result; accepted lines are saved even when others are rejected [FR-35]:

{

"fileName": "base-plans.csv",

"accepted": 38,

"skipped": 2,

"rejected": 1,

"rows": [

{

"line": 4,

"result": "REJECTED",

"reason": "Plan KP-9999 is not a new plan of this setup",

"values": {

"plan_code": "KP-9999"

}

}

]

}

Imports are refused while the setup is awaiting approval, activating or loading.

# 3. Endpoints at a glance

All 89 operations, by category. The section number leads to the full description.

| Section | Method | Path | What it does | Permission |
|---|---|---|---|---|
| 4.2 | GET | /v1/setup | List setups | read |
| 4.3 | POST | /v1/setup | Create a setup | request:create |
| 4.4 | GET | /v1/setup/{setupId} | Get one setup | read |
| 4.5 | GET | /v1/setup/{setupId}/load-summary | Get the load summary | read |
| 4.6 | GET | /v1/setup/{setupId}/phase-history | Get the phase history | read |
| 4.7 | POST | /v1/setup/{setupId}/transitions | Apply a workflow event | phase:complete or request:approve or request:admin |
| 5.2 | GET | /v1/setup/windows | List renewal windows | read |
| 5.3 | POST | /v1/setup/windows | Open a renewal window | window:write |
| 5.4 | PATCH | /v1/setup/windows/{windowId} | Change a window’s dates | window:write |
| 6.2 | GET | /v1/setup/validation/checks | Run a phase’s checks now | read |
| 6.3 | GET | /v1/setup/validation/runs | List stored runs | read |
| 6.4 | POST | /v1/setup/validation/runs | Start a validation run | validation:run |
| 6.5 | GET | /v1/setup/validation/runs/{runId} | Get one run | read |
| 7.2 | GET | /v1/setup/reports/{type} | Get a report | read |
| 8.2 | GET | /v1/setup/benefit-types | List benefit types | read |
| 8.3 | POST | /v1/setup/benefit-types | Create a BSS benefit type | phase:edit |
| 8.4 | PUT | /v1/setup/benefit-types/{code}/mapping | Map a benefit type | phase:edit |
| 9.2 | GET | /v1/setup/carrier | List offering carriers | read |
| 9.3 | POST | /v1/setup/carrier | Create an offering carrier | phase:edit |
| 9.4 | GET | /v1/setup/carrier-mapping | Get the carrier mapping | read |
| 9.5 | GET | /v1/setup/carrier/{carrierId} | Get one offering carrier | read |
| 9.6 | PATCH | /v1/setup/carrier/{carrierId} | Rename or remap a carrier | phase:edit |
| 9.7 | DELETE | /v1/setup/carrier/{carrierId} | Remove an unused carrier | phase:edit |
| 9.8 | GET | /v1/setup/carrier/{carrierId}/availability | List a carrier’s ZIP availability | read |
| 9.9 | POST | /v1/setup/carrier/{carrierId}/availability | Add an availability row | phase:edit |
| 9.10 | POST | /v1/setup/carrier/availability/import | Import ZIP availability from CSV | phase:edit |
| 9.11 | DELETE | /v1/setup/carrier/{carrierId}/availability/{rowId} | Remove an availability row | phase:edit |
| 10.2 | GET | /v1/setup/plan-mapping | List the setup’s plans | read |
| 10.3 | PATCH | /v1/setup/plan-mapping | Change many plans at once | phase:edit |
| 10.4 | GET | /v1/setup/plan-mapping/{planCode} | Get one plan | read |
| 10.5 | PATCH | /v1/setup/plan-mapping/{planCode} | Change one plan | phase:edit |
| 10.6 | POST | /v1/setup/plan-mapping/base-plans/import | Import base plans from CSV | phase:edit |
| 11.2 | GET | /v1/setup/cohort | List cohorts | read |
| 11.3 | POST | /v1/setup/cohort | Create a cohort | phase:edit |
| 11.4 | PATCH | /v1/setup/cohort/{cohortId} | Change a cohort | phase:edit |
| 11.5 | DELETE | /v1/setup/cohort/{cohortId} | Remove a cohort | phase:edit |
| 11.6 | POST | /v1/setup/cohort/{cohortId}/plan-years | Add a plan year | phase:edit |
| 11.7 | PATCH | /v1/setup/cohort/{cohortId}/plan-years/{planYearId} | Change a plan year | phase:edit |
| 11.8 | DELETE | /v1/setup/cohort/{cohortId}/plan-years/{planYearId} | Remove a plan year | phase:edit |
| 12.2 | GET | /v1/setup/rules/carrier-rules | List carrier rules | read |
| 12.3 | POST | /v1/setup/rules/carrier-rules | Create a carrier rule | phase:edit |
| 12.4 | GET | /v1/setup/rules/rule-sets | List rule sets | read |
| 12.5 | POST | /v1/setup/rules/rule-sets | Create a rule set | phase:edit |
| 12.6 | GET | /v1/setup/rules/carrier-rules/{carrierRuleId} | Get one carrier rule | read |
| 12.7 | PATCH | /v1/setup/rules/carrier-rules/{carrierRuleId} | Change a carrier rule | phase:edit |
| 12.8 | DELETE | /v1/setup/rules/carrier-rules/{carrierRuleId} | Remove a carrier rule | phase:edit |
| 12.9 | GET | /v1/setup/rules/rule-sets/{ruleSetId} | Get one rule set | read |
| 12.10 | DELETE | /v1/setup/rules/rule-sets/{ruleSetId} | Remove a rule set | phase:edit |
| 12.11 | PUT | /v1/setup/rules/carrier-rules/{carrierRuleId}/primary-carriers | Set a rule’s primary carriers | phase:edit |
| 12.12 | POST | /v1/setup/rules/rule-sets/{ruleSetId}/entries | Add a flag or config | phase:edit |
| 12.13 | PATCH | /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId} | Change a flag or config | phase:edit |
| 12.14 | DELETE | /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId} | Remove a flag or config | phase:edit |
| 13.2 | GET | /v1/setup/bundle | List bundles | read |
| 13.3 | POST | /v1/setup/bundle | Create a bundle | phase:edit |
| 13.4 | GET | /v1/setup/bundle/{bundleId} | Get one bundle | read |
| 13.5 | PATCH | /v1/setup/bundle/{bundleId} | Change a bundle | phase:edit |
| 13.6 | DELETE | /v1/setup/bundle/{bundleId} | Remove a bundle | phase:edit |
| 13.7 | PUT | /v1/setup/bundle/{bundleId}/default-plans | Set the bundle’s default plans | phase:edit |
| 13.8 | PUT | /v1/setup/bundle/{bundleId}/disability-options | Set the bundle’s disability options | phase:edit |
| 13.9 | GET | /v1/setup/bundle/{bundleId}/plans | List a bundle’s plans | read |
| 13.10 | POST | /v1/setup/bundle/{bundleId}/plans | Add a plan to a bundle | phase:edit |
| 13.11 | POST | /v1/setup/bundle/{bundleId}/quarters | Link a bundle to a quarter | phase:edit |
| 13.12 | POST | /v1/setup/bundle/plans/import | Import bundle plans from CSV | phase:edit |
| 13.13 | PATCH | /v1/setup/bundle/{bundleId}/plans/{planId} | Change a bundle plan | phase:edit |
| 13.14 | DELETE | /v1/setup/bundle/{bundleId}/plans/{planId} | Remove a bundle plan | phase:edit |
| 13.15 | PATCH | /v1/setup/bundle/{bundleId}/quarters/{quarterId} | Change a bundle’s quarter link | phase:edit |
| 13.16 | DELETE | /v1/setup/bundle/{bundleId}/quarters/{quarterId} | Remove a bundle’s quarter link | phase:edit |
| 13.17 | PUT | /v1/setup/bundle/{bundleId}/quarters/{quarterId}/naics-codes | Set the bundle’s NAICS codes | phase:edit |
| 14.2 | GET | /v1/setup/life-disability/options | List disability options | read |
| 14.3 | POST | /v1/setup/life-disability/options | Create a disability option | phase:edit |
| 14.4 | GET | /v1/setup/life-disability/options/{optionId} | Get one disability option | read |
| 14.5 | PATCH | /v1/setup/life-disability/options/{optionId} | Change a disability option | phase:edit |
| 14.6 | DELETE | /v1/setup/life-disability/options/{optionId} | Remove a disability option | phase:edit |
| 14.7 | POST | /v1/setup/life-disability/options/{optionId}/plans | Add a plan to an option | phase:edit |
| 14.8 | PATCH | /v1/setup/life-disability/options/{optionId}/plans/{planId} | Change an option plan | phase:edit |
| 14.9 | DELETE | /v1/setup/life-disability/options/{optionId}/plans/{planId} | Remove an option plan | phase:edit |
| 15.2 | GET | /v1/setup/supplements | List supplements | read |
| 15.3 | POST | /v1/setup/supplements | Create a supplement | phase:edit |
| 15.4 | PATCH | /v1/setup/supplements/{supplementId} | Change a supplement | phase:edit |
| 15.5 | DELETE | /v1/setup/supplements/{supplementId} | Remove a supplement | phase:edit |
| 16.2 | GET | /v1/setup/offering | Get the offering overview | read |
| 16.3 | GET | /v1/setup/plans | List the plans of a quarter | read or active-plans:read |
| 16.4 | GET | /v1/setup/plans/{planCode} | Get one plan of a quarter | read or active-plans:read |
| 17.2 | GET | /v1/setup/validation-rules | List validation rules | read |
| 17.3 | POST | /v1/setup/validation-rules | Add a validation rule | rule:write |
| 17.4 | GET | /v1/setup/validation-rules/{ruleId} | Get one validation rule | read |
| 17.5 | PATCH | /v1/setup/validation-rules/{ruleId} | Change, approve or retire a rule | rule:write or rule:approve |
| 17.6 | POST | /v1/setup/validation-rules/test-runs | Test-run a rule | rule:write |
| 18.2 | GET | /v1/setup/audit | Search the audit log | read |

# 4. Setups and workflow

## 4.1 About this category

Base path: /v1/setup

A setup covers one exchange, one open-enrollment (OE) quarter and one plan year. It moves through six phases: 01 pull and load from BPL, 02 benefit types and carriers, 03 plan mapping, 04 plan-year setup, 05 review and approve, 06 activate and reconcile.

Only one setup can exist for an exchange, quarter and plan year; a new one can be created only after the previous one is cancelled [BR-01]. A setup can be created only while an Admin-opened renewal window for that scope is open [FR-01, FR-02].

Every state change goes through one endpoint, POST /v1/setup/{setupId}/transitions, which names the event. The table in that operation lists the events, who may send them and the status they lead to.

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup | List setups |
| POST | /v1/setup | Create a setup |
| GET | /v1/setup/{setupId} | Get one setup |
| GET | /v1/setup/{setupId}/load-summary | Get the load summary |
| GET | /v1/setup/{setupId}/phase-history | Get the phase history |
| POST | /v1/setup/{setupId}/transitions | Apply a workflow event |

## 4.2 List setups

GET  /v1/setup

Lists setups, newest first by default, with optional filters on exchange, quarter, plan year and status. Paged.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| status | query | string (one of the values listed) | no | Only setups in this status. Values: PENDING, IN_PROGRESS, MAPPING, CONFIGURING, AWAITING_APPROVAL, ACTIVATING, COMPLETED, RETURNED, FAILED, CANCELLED |
| page | query | integer | no | Page number, starting at 0. |
| size | query | integer | no | Rows per page; default 50. |
| sort | query | string | no | field,asc or field,desc. |

### Response

200 OK, type Page of SetupView.

### Example from the running service

GET /v1/setup?page=0&size=2 → 200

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

"createdBy": "jdoe",

"createdAt": "2026-11-30T06:24:41.436708",

"bplPulledAt": "2026-11-30T06:24:51.692263"

},

{

"id": 1,

"exchange": "TN-III",

"quarter": "Q1",

"planYear": 2027,

"planYearStart": "2027-01-01",

"planYearEnd": "2027-12-31",

"status": "CANCELLED",

"currentPhase": "P04",

"createdBy": "jdoe",

"createdAt": "2026-11-28T18:24:48.306498",

"bplPulledAt": "2026-11-28T18:25:02.666803"

}

],

"page": {

"number": 0,

"size": 2,

"totalElements": 2,

"totalPages": 1

}

}

## 4.3 Create a setup

POST  /v1/setup

Creates a setup for an exchange, OE quarter and plan year, with the plan-year start date. The setup starts as PENDING in Phase 01; the scheduler picks it up and loads BPL data [FR-02, FR-04].

Allowed only while the renewal window for that scope is open, and only when no other setup (other than a cancelled one) exists for the scope [FR-01, BR-01].

Permission: bss-setup:request:create (Admin, CDM)

### Request body

application/json, type CreateRequest (chapter 19).

Example:

{

"exchange": "TN-III",

"quarter": "Q2",

"planYear": 2027,

"planYearStart": "2027-04-01"

}

### Response

201 Created, type SetupView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 window-not-open | There is no open renewal window for the scope; the detail says when it closed or opens. |
| 409 scope-already-open | A setup that is not cancelled already exists for the exchange, quarter and plan year. |

## 4.4 Get one setup

GET  /v1/setup/{setupId}

Returns one setup with its scope, dates, status, current phase and the approval, activation and failure details that apply.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | path | integer | yes | The setup’s numeric ID. |

### Response

200 OK, type SetupView.

### Example from the running service

GET /v1/setup/2 → 200

{

"id": 2,

"exchange": "TN-III",

"quarter": "Q1",

"planYear": 2027,

"planYearStart": "2027-01-01",

"planYearEnd": "2027-12-31",

"status": "MAPPING",

"currentPhase": "P03",

"createdBy": "jdoe",

"createdAt": "2026-11-30T06:24:41.436708",

"bplPulledAt": "2026-11-30T06:24:51.692263"

}

## 4.5 Get the load summary

GET  /v1/setup/{setupId}/load-summary

What the BPL load produced: when BPL was read, how many plans are new, continuing, renamed and going away, the benefit types the load added, BPL carriers without an offering carrier, new plans without a carrier, and the issues found (for example a plan returning under an ID that went away, or a continuing plan whose BPL attributes differ from BSS) [FR-05].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | path | integer | yes | The setup’s numeric ID. |

### Response

200 OK, type LoadSummaryView.

### Example from the running service

GET /v1/setup/2/load-summary → 200

{

"pulledAt": "2026-11-30T06:24:51.692263",

"counts": {

"NEW": 124,

"CONTINUING": 949,

"CONTINUING_RENAMED": 40,

"GOING_AWAY": 50

},

"newBenefitTypes": [],

"unmappedBplCarriers": [],

"plansWithoutCarrier": 0,

"issues": [

{

"id": "ATTRIBUTE_CHANGED:AE-1095",

"code": "ATTRIBUTE_CHANGED",

"planCode": "AE-1095",

"message": "BPL changed attributes other than the name (OI-19): category HMO→POS"

},

{

"id": "ATTRIBUTE_CHANGED:BS-1030",

"code": "ATTRIBUTE_CHANGED",

"planCode": "BS-1030",

"message": "BPL changed attributes other than the name (OI-19): category PPO→EPO"

},

… 18 more

]

}

## 4.6 Get the phase history

GET  /v1/setup/{setupId}/phase-history

Every phase completion and status change of the setup, oldest first, with who made it, when and the reason where one was given.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | path | integer | yes | The setup’s numeric ID. |

### Response

200 OK, type array of PhaseChange.

### Example from the running service

GET /v1/setup/2/phase-history → 200

[

{

"type": "STATUS",

"from": "PENDING",

"to": "IN_PROGRESS",

"actor": "SYSTEM",

"actorRole": "SYSTEM",

"actedAt": "2026-11-30T06:24:50.731777"

},

{

"type": "STATUS",

"from": "IN_PROGRESS",

"to": "MAPPING",

"actor": "SYSTEM",

"actorRole": "SYSTEM",

"actedAt": "2026-11-30T06:24:51.692263"

},

… 2 more

]

## 4.7 Apply a workflow event

POST  /v1/setup/{setupId}/transitions

One endpoint for every state change of a setup. The body names the event; the permission needed depends on the event. Any transition not listed below for the current status is refused with 409 [FR-21 to FR-34].

| Event | Extra fields | Who | Effect |
|---|---|---|---|
| COMPLETE_PHASE | phase | Admin, CDM, Business (phase:complete) | Completes the current phase; the next phase starts. Completing Phase 04 runs full validation and, with no blocking failure, the setup becomes AWAITING_APPROVAL [FR-21, FR-24]. |
| APPROVE | — | CDM, Business who did not create the setup (request:approve) | Approves a setup that is AWAITING_APPROVAL; the setup becomes ACTIVATING and is activated in the background. Refused if BPL changed since the pull [FR-26, FR-28]. |
| RETURN | targetPhase (P02, P03 or P04), reason | CDM, Business (request:approve) | Sends a setup back for changes; completed work is kept [FR-27]. |
| RETRY | — | Admin (request:admin) | After a load failure the setup is reloaded without creating duplicate plans; after an activation failure, activation runs again [FR-32]. |
| CANCEL | reason | Admin (request:admin) | Before activation: removes the setup’s plans and their names, regions and base plans; the setup becomes CANCELLED [FR-33]. |
| RE_PULL | — | Admin (request:admin) | Reads BPL again when it changed after the pull: new plans are added, dropped new plans removed, dropped continuing plans become going-away proposals, renames applied; work on unchanged plans is kept and the setup returns to Phase 03 [FR-34]. |
| RESOLVE_ISSUE | issueId, reason | Admin (request:admin) | Marks an issue of the load summary as resolved. |

APPROVE and RETRY answer 202 Accepted, because activation and the reload continue in the background; the setup’s status shows the progress.

Permission: Depends on the event (table above): bss-setup:phase:complete, bss-setup:request:approve or bss-setup:request:admin.

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | path | integer | yes | The setup’s numeric ID. |

### Request body

application/json, type TransitionRequest (chapter 19).

Example:

{

"event": "COMPLETE_PHASE",

"phase": "P03"

}

### Response

200 OK (202 Accepted for APPROVE and RETRY), type SetupView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 reason-required | RETURN or CANCEL without a reason. |
| 403 approver-is-creator | The user who created the setup tries to approve it [BR-10]. |
| 409 invalid-transition | The event is not allowed in the setup’s current status. |
| 409 phase-out-of-order | A phase is completed before the current one. |
| 409 bpl-changed | At approval, BPL data has changed since the pull; an Admin must run a re-pull first [FR-26]. |
| 422 exit-checks-failed | A blocking check of the phase fails; the body lists the failed checks and the records to fix [FR-21]. |

# 5. Renewal windows

## 5.1 About this category

Base path: /v1/setup/windows

An Admin opens a renewal window (open and close dates) for an exchange, OE quarter and plan year, and can change its dates later. No window exists until an Admin creates it. A window is at most three months long: the close date is no later than three months after the open date. Changing a window does not affect setups already created [FR-01].

The state of a window is computed from its dates against today: OPENS_LATER, OPEN or CLOSED.

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/windows | List renewal windows |
| POST | /v1/setup/windows | Open a renewal window |
| PATCH | /v1/setup/windows/{windowId} | Change a window’s dates |

## 5.2 List renewal windows

GET  /v1/setup/windows

Every renewal window with its state, computed from its dates against today.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Response

200 OK, type array of WindowView.

### Example from the running service

GET /v1/setup/windows → 200

[

{

"id": 1,

"exchange": "TN-III",

"quarter": "Q1",

"planYear": 2027,

"openDate": "2026-11-26",

"closeDate": "2026-12-01",

"state": "CLOSED"

}

]

## 5.3 Open a renewal window

POST  /v1/setup/windows

Creates the window for an exchange, OE quarter and plan year. The close date must not be before the open date and must be no later than three months after it [FR-01].

Permission: bss-setup:window:write (Admin)

### Request body

application/json, type WindowRequest (chapter 19).

Example:

{

"exchange": "TN-III",

"quarter": "Q2",

"planYear": 2027,

"openDate": "2027-01-15",

"closeDate": "2027-03-31"

}

### Response

201 Created, type WindowView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | Missing dates, close date before open date, or a window longer than three months. |
| 409 duplicate | A window already exists for the exchange, quarter and plan year. |

## 5.4 Change a window’s dates

PATCH  /v1/setup/windows/{windowId}

Changes the open and close dates; the three-month limit applies. Setups already created are not affected [FR-01].

Permission: bss-setup:window:write (Admin)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| windowId | path | integer | yes | The renewal window. |

### Request body

application/json, type DatesRequest (chapter 19).

Example:

{

"openDate": "2027-01-15",

"closeDate": "2027-04-10"

}

### Response

200 OK, type WindowView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | Close date before open date, or a window longer than three months. |

# 6. Validation checks and runs

## 6.1 About this category

Base path: /v1/setup/validation

Validation rules are kept in a rule library (section on the validation rule library). Each rule reads data and returns the records that break it; no rows means the rule passes. Severity is BLOCKING (keeps a phase open), WARNING or INFO.

A phase’s checks can be run at any time without storing anything; the Benefit types and carriers and Plan mapping screens use this to keep “Complete” unavailable while a blocking check fails [FR-21]. Completing Phase 03 also runs the Phase 02 rules, and completing Phase 04 the Phase 02 and 03 rules [FR-22].

Validation also runs automatically after every load and re-pull, when a phase is completed (completing Phase 04 runs the full validation that the reviewer sees before approving), after activation and every night; every run is stored with the rule versions used and each result [FR-40]. A user can start a run for all rules or one area at any time, without changing data [FR-41].

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/validation/checks | Run a phase’s checks now |
| GET | /v1/setup/validation/runs | List stored runs |
| POST | /v1/setup/validation/runs | Start a validation run |
| GET | /v1/setup/validation/runs/{runId} | Get one run |

## 6.2 Run a phase’s checks now

GET  /v1/setup/validation/checks

Runs every rule of the given phase against the setup and returns the results without storing them. Phase P03 includes the Phase 02 rules, and P04 the Phase 02 and 03 rules [FR-21, FR-22].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| phase | query | string (one of the values listed) | yes | The phase whose checks run: P02, P03 or P04. Values: P01, P02, P03, P04, P05, P06 |

### Response

200 OK, type Report.

### Example from the running service

GET /v1/setup/validation/checks?setupId=2&phase=P02 → 200

{

"stage": "P02",

"runAt": "2026-12-05T05:50:03.1521412",

"checks": [

{

"checkId": "FND-01",

"severity": "BLOCKING",

"result": "PASS",

"description": "Every new plan’s benefit type exists in BSS and uses the mapped type when one is set",

"fix": "Map the benefit type in Foundation › Benefit types",

"rowCount": 0,

"rows": []

},

{

"checkId": "FND-02",

"severity": "BLOCKING",

"result": "PASS",

"description": "Every BPL carrier used by a new plan has an offering carrier",

"fix": "Create an offering carrier for the BPL carrier in Foundation › Carriers",

"rowCount": 0,

"rows": []

},

… 5 more

],

"blockingFailures": []

}

## 6.3 List stored runs

GET  /v1/setup/validation/runs

The most recent validation runs stored for the setup (limit, default 50), newest first, with what triggered it, the stage, who started it, the outcome and the counts of blocking failures, warnings and passes [FR-40].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| limit | query | integer | no | Most recent runs to return. 1 to 200; default 50 |

### Response

200 OK, type array of RunSummary.

### Example from the running service

GET /v1/setup/validation/runs?setupId=2 → 200

[

{

"id": 75,

"setupId": 2,

"trigger": "NIGHTLY",

"stage": "NIGHTLY",

"startedBy": "SYSTEM",

"startedAt": "2026-12-05T05:24:45.698045",

"outcome": "PASS",

"blockingFailures": 0,

"warnings": 0,

"passed": 6

},

{

"id": 44,

"setupId": 2,

"trigger": "NIGHTLY",

"stage": "NIGHTLY",

"startedBy": "SYSTEM",

"startedAt": "2026-12-04T15:42:03.423339",

"outcome": "PASS",

"blockingFailures": 0,

"warnings": 0,

"passed": 6

},

… 3 more

]

## 6.4 Start a validation run

POST  /v1/setup/validation/runs

Runs the rules of a stage, optionally only one area (for example PLANS or BUNDLES), against the setup. The data is only read; the run is stored [FR-41].

Permission: bss-setup:validation:run (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type RunRequest (chapter 19).

Example:

{

"stage": "P03",

"area": "PLANS"

}

### Response

201 Created, type Report.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 invalid-transition | The setup is loading or activating. |

## 6.5 Get one run

GET  /v1/setup/validation/runs/{runId}

One stored run with every check result and the records behind each failure (at most 500 rows per rule, with the full count).

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| runId | path | integer | yes | The stored validation run. |

### Response

200 OK, type RunDetail.

### Example from the running service

GET /v1/setup/validation/runs/75 → 200

{

"run": {

"id": 75,

"setupId": 2,

"trigger": "NIGHTLY",

"stage": "NIGHTLY",

"startedBy": "SYSTEM",

"startedAt": "2026-12-05T05:24:45.698045",

"outcome": "PASS",

"blockingFailures": 0,

"warnings": 0,

"passed": 6

},

"report": {

"stage": "NIGHTLY",

"runAt": "2026-12-05T05:24:45.698045",

"checks": [

{

"checkId": "BAS-03",

"severity": "BLOCKING",

"result": "PASS",

"description": "Every active plan has exactly one base plan mapping in effect",

"fix": "Remove the extra mapping or add the missing one",

"rowCount": 0,

"rows": []

},

… 5 more

],

"runId": 75,

"blockingFailures": []

}

}

# 7. Reports

## 7.1 About this category

Base path: /v1/setup/reports

The reports of one setup. The preview shows what activation will do before a reviewer approves it: counts and lists of new, continuing, renamed and going-away plans, configuration changes from the plan-year start date, comparisons and warnings [FR-25].

The stored validation report exists once full validation has run; the reconciliation report once activation has run [FR-31]; the cancellation report only for a cancelled setup, and lists the configuration changed during the setup for manual review [FR-33].

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/reports/{type} | Get a report |

## 7.2 Get a report

GET  /v1/setup/reports/{type}

One path for the four reports of a setup; the type in the path picks the report and its response type:

| Type | Response type | What it holds |
|---|---|---|
| preview | Preview | What activation will do: plan counts and lists, configuration changes, comparisons, warnings and the latest validation report [FR-25]. Built on request. |
| validation | Report | The stored full validation, which runs when Phase 04 is completed [FR-24]. |
| reconciliation | Report | The checks after activation, confirming the live data matches what was approved [FR-31, FR-45]. |
| cancellation | CancelReport | For a cancelled setup: who, when, why, and the configuration left in place for review [FR-33]. |

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| type | path | string | yes | preview, validation, reconciliation or cancellation. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

200 Preview for preview, Report for validation and reconciliation, CancelReport for cancellation, type string.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 404 not-found | An unknown type; validation before full validation has run; reconciliation before activation. |
| 409 invalid-transition | cancellation for a setup that is not cancelled. |

### Example from the running service

GET /v1/setup/reports/preview?setupId=2 → 200

{

"counts": {

"NEW": 124,

"CONTINUING": 949,

"CONTINUING_RENAMED": 40,

"GOING_AWAY": 50

},

"newPlans": [

{

"code": "AE-1102",

"openEnrollmentQuarter": "Q1",

"name": "Aetna TX Open Access EPO Gold 1250",

"benefitTypeCode": "MED",

"offeringCarrierId": 8,

"situs": "TX",

"planCategoryCode": "EPO",

"widelyAvailable": true,

"bundleExclusive": false,

"effectiveDate": "2027-01-01",

"endDate": "9999-12-31",

"setupRequestId": 2,

"status": "PENDING"

},

{

"code": "AE-1103",

"openEnrollmentQuarter": "Q1",

"name": "Aetna TX Select HMO Silver 2250",

"benefitTypeCode": "MED",

"offeringCarrierId": 8,

"situs": "TX",

"planCategoryCode": "HMO",

"widelyAvailable": true,

"bundleExclusive": false,

"effectiveDate": "2027-01-01",

"endDate": "9999-12-31",

"setupRequestId": 2,

"status": "PENDING"

},

… 122 more

… (shortened)

# 8. Benefit types (Phase 02)

## 8.1 About this category

Base path: /v1/setup/benefit-types

BPL may send benefit types BSS does not have. They are added to BSS as they are; if BSS should use a different type, a user maps the new type to an existing BSS type, and the setup’s plans use the mapped type [BR-08]. A user can also create a BSS benefit type as the mapping target [FR-07].

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/benefit-types | List benefit types |
| POST | /v1/setup/benefit-types | Create a BSS benefit type |
| PUT | /v1/setup/benefit-types/{code}/mapping | Map a benefit type |

## 8.2 List benefit types

GET  /v1/setup/benefit-types

Every benefit type with its mapping. With setupId, each type also says whether the setup’s load added it and how many of the setup’s plans use it.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

200 OK, type array of BenefitTypeView.

### Example from the running service

GET /v1/setup/benefit-types?setupId=2 → 200

[

{

"code": "ACC",

"name": "Accident",

"displaySequence": 7,

"newInSetup": false,

"setupPlans": 0

},

{

"code": "CI",

"name": "Critical Illness",

"displaySequence": 8,

"newInSetup": false,

"setupPlans": 0

},

… 8 more

]

## 8.3 Create a BSS benefit type

POST  /v1/setup/benefit-types

Creates a benefit type to serve as the mapping target for a type BPL sends that BSS does not have. The code is 2 to 10 capital letters or digits [FR-07].

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type NewBenefitType (chapter 19).

Example:

{

"code": "VIS2",

"name": "Vision Plus",

"displaySequence": 10

}

### Response

201 Created, type BenefitTypeView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | A benefit type with this code exists. |

## 8.4 Map a benefit type

PUT  /v1/setup/benefit-types/{code}/mapping

Maps a type the setup’s load added to an existing BSS type (other types cannot be mapped); the setup’s plans then use the mapped type. Sending mappedBenefitTypeCode as null clears the mapping. The target must exist and must not itself be mapped [BR-08, FND-03].

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| code | path | string | yes | Benefit type code. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type MappingRequest (chapter 19).

Example:

{

"mappedBenefitTypeCode": "VIS"

}

### Response

200 OK, type BenefitTypeView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | The target does not exist or is itself mapped. |

# 9. Offering carriers and carrier mapping (Phase 02)

## 9.1 About this category

Base path: /v1/setup/carrier, /v1/setup/carrier-mapping

A BPL carrier is a company (for example Kaiser Permanente); BSS offers plans through offering carriers, which are regional (for example Kaiser California). One BPL carrier maps to one or more offering carriers [BR-09].

Users create offering carriers with unique names for new or unmapped BPL carriers, rename them (the old name stays in the history from the plan-year start date), remove a carrier that nothing uses, and manage optional ZIP availability one row at a time or by CSV upload [FR-08].

The carrier mapping shows, for each BPL carrier of the setup, how many new plans it sends, how many still have no offering carrier and which offering carriers are mapped to it. A BPL carrier with new plans but no offering carrier blocks Phase 02 [FND-02].

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/carrier | List offering carriers |
| POST | /v1/setup/carrier | Create an offering carrier |
| GET | /v1/setup/carrier-mapping | Get the carrier mapping |
| GET | /v1/setup/carrier/{carrierId} | Get one offering carrier |
| PATCH | /v1/setup/carrier/{carrierId} | Rename or remap a carrier |
| DELETE | /v1/setup/carrier/{carrierId} | Remove an unused carrier |
| GET | /v1/setup/carrier/{carrierId}/availability | List a carrier’s ZIP availability |
| POST | /v1/setup/carrier/{carrierId}/availability | Add an availability row |
| POST | /v1/setup/carrier/availability/import | Import ZIP availability from CSV |
| DELETE | /v1/setup/carrier/{carrierId}/availability/{rowId} | Remove an availability row |

## 9.2 List offering carriers

GET  /v1/setup/carrier

Every offering carrier with its BPL carrier and name history. With a scope (setupId, or exchange, quarter and planYear), each carrier also carries its plan count in that scope. Optional filter by BPL carrier.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| bplCarrier | query | string | no | Only offering carriers mapped to this BPL carrier. |

### Response

200 OK, type array of CarrierView.

### Example from the running service

GET /v1/setup/carrier?setupId=2 → 200

[

{

"id": 8,

"name": "Aetna Illinois",

"bplCarrier": "Aetna",

"nameHistory": [

{

"name": "Aetna Illinois",

"effectiveDate": "2020-01-01",

"endDate": "2026-12-31"

},

… 1 more

],

"planCount": 50

},

{

"id": 7,

"name": "Aetna Texas",

"bplCarrier": "Aetna",

"nameHistory": [

{

"name": "Aetna Texas",

"effectiveDate": "2020-01-01",

"endDate": "9999-12-31"

}

],

"planCount": 51

},

… 15 more

]

## 9.3 Create an offering carrier

POST  /v1/setup/carrier

Creates an offering carrier for a BPL carrier. Names are unique, ignoring case [FND-04]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CarrierRequest (chapter 19).

Example:

{

"name": "Oscar New York",

"bplCarrier": "Oscar Health",

"exclMedPlan": null

}

### Response

201 Created, type CarrierView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | Another carrier has this name. |

## 9.4 Get the carrier mapping

GET  /v1/setup/carrier-mapping

One row per BPL carrier in the setup’s BPL data: the number of new plans it sends, how many of those still have no offering carrier, and the offering carriers mapped to it [FR-08]. A row with new plans and no mapped carrier blocks Phase 02 [FND-02].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

200 OK, type array of CarrierMappingView.

### Example from the running service

GET /v1/setup/carrier-mapping?setupId=2 → 200

[

{

"bplCarrier": "Aetna",

"newPlanCount": 3,

"newPlansWithoutCarrier": 0,

"mappedOfferingCarriers": [

{

"id": 8,

"name": "Aetna Illinois"

},

… 2 more

]

},

{

"bplCarrier": "Blue Shield of California",

"newPlanCount": 8,

"newPlansWithoutCarrier": 0,

"mappedOfferingCarriers": [

{

"id": 9,

"name": "Blue Shield of California"

}

]

},

… 9 more

]

## 9.5 Get one offering carrier

GET  /v1/setup/carrier/{carrierId}

One offering carrier with its BPL carrier and every name it has had.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

200 OK, type CarrierView.

### Example from the running service

GET /v1/setup/carrier/7?setupId=2 → 200

{

"id": 7,

"name": "Aetna Texas",

"bplCarrier": "Aetna",

"nameHistory": [

{

"name": "Aetna Texas",

"effectiveDate": "2020-01-01",

"endDate": "9999-12-31"

}

]

}

## 9.6 Rename or remap a carrier

PATCH  /v1/setup/carrier/{carrierId}

A new name starts on the plan-year start date; the old name stays in the history. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CarrierRequest (chapter 19).

Example:

{

"name": "Oscar NY"

}

### Response

200 OK, type CarrierView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | Another carrier has the new name. |

## 9.7 Remove an unused carrier

DELETE  /v1/setup/carrier/{carrierId}

Removes an offering carrier that no plan, base plan mapping, availability row, carrier rule or bundle plan refers to on any date. The removal is recorded [FR-08]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 carrier-in-use | Something still refers to the carrier; the detail lists the references per table. |

## 9.8 List a carrier’s ZIP availability

GET  /v1/setup/carrier/{carrierId}/availability

The state, ZIP and county rows where the carrier is available. With setupId: the rows in effect on its plan-year start date; without: on asOf (default today). Availability is optional; a carrier without rows is available everywhere.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| asOf | query | date (yyyy-MM-dd) | no | Date to read on (yyyy-MM-dd); default today. |

### Response

200 OK, type array of AvailabilityView.

### Example from the running service

GET /v1/setup/carrier/7/availability?asOf=2026-06-01 → 200

[]

## 9.9 Add an availability row

POST  /v1/setup/carrier/{carrierId}/availability

Adds one state, ZIP and county row from the plan-year start date. ZIP is 5 or 9 digits [FND-06]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type AvailabilityRequest (chapter 19).

Example:

{

"stateCode": "IL",

"postalCode": "60601",

"county": "Cook"

}

### Response

201 Created, type AvailabilityView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | The same state, ZIP and county is already in effect. |

## 9.10 Import ZIP availability from CSV

POST  /v1/setup/carrier/availability/import

Adds availability rows for many carriers from a CSV file (multipart field file). Every line gets a result: accepted, skipped (no change) or rejected with the reason; accepted lines are saved even when others are rejected [FR-35]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

multipart/form-data with the CSV file in the field file (see 2.9).

### Response

200 OK, type UploadResult.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 upload-rejected | Not a CSV file, larger than 10 MB, or a required column is missing. |

## 9.11 Remove an availability row

DELETE  /v1/setup/carrier/{carrierId}/availability/{rowId}

A row this setup added is deleted; a row already in effect ends on the day before the plan year starts [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierId | path | integer | yes | The offering carrier. |
| rowId | path | integer | yes | The availability row. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

# 10. Plan mapping (Phase 03)

## 10.1 About this category

Base path: /v1/setup/plan-mapping

When BPL data is loaded, each plan is classified once: new (not in BSS), continuing (same plan ID and name), continuing with a new name (same ID, new name: the new name applies from the plan-year start date and the plan is not ended), or going away (in BSS but no longer sent by BPL) [BR-05]. Plans are matched by the plan ID BPL sends, within the setup’s quarter; each quarter has its own plan codes [BR-04, BR-13].

New plans get an offering carrier (only carriers mapped to the plan’s BPL carrier), may have their name, category, flags, associated plan and regions corrected, and get a base plan [FR-10, FR-11, FR-13]. Plan ID, quarter and dates cannot be changed.

Going-away plans are proposed automatically. A user confirms each one or keeps it with a reason, and can end other continuing plans by hand with a reason. Confirmed plans end on the last day of the current plan year at activation [BR-07, FR-12].

All plans are one resource: one list filtered by classification, one read and one change per plan, and one change for many plans. A plan code is unique in the setup, so the code alone identifies the plan and its classification. Every call names the setup with setupId; writes are refused with 423 while the setup is awaiting approval or activating.

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/plan-mapping | List the setup’s plans |
| PATCH | /v1/setup/plan-mapping | Change many plans at once |
| GET | /v1/setup/plan-mapping/{planCode} | Get one plan |
| PATCH | /v1/setup/plan-mapping/{planCode} | Change one plan |
| POST | /v1/setup/plan-mapping/base-plans/import | Import base plans from CSV |

## 10.2 List the setup’s plans

GET  /v1/setup/plan-mapping

Every plan of the setup in one paged list, whatever its classification, with the counts of every classification for the tiles (the counts are not narrowed by the filters).

Filter with classification (NEW, CONTINUING, RENAMED or GOING_AWAY; CONTINUING includes RENAMED), withoutCarrier (only new plans still without an offering carrier), decision (only going-away plans with that decision) and search (code or name). Sorted by code or name; up to 1,000 per page so the screen can select across pages [FR-10, FR-12].

Each row carries the fields every plan has, plus the section that fits its classification: newPlan (carrier source, category, flags, associated plan, regions, base plan), continuing (new name, previous BPL carrier) or goingAway (source, decision, reason, who decided, end date).

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| classification | query | string (one of the values listed) | no | Only plans of this classification; CONTINUING includes RENAMED. Values: NEW, CONTINUING, RENAMED, GOING_AWAY |
| withoutCarrier | query | boolean | no | true: only new plans without an offering carrier. default false |
| decision | query | string (one of the values listed) | no | Only entries with this decision. Values: PENDING, CONFIRMED, KEPT |
| search | query | string | no | Text the code or name contains, ignoring case. at most 100 characters |
| page | query | integer | no | Page number, starting at 0. |
| size | query | integer | no | Rows per page; default 50, at most 1,000. |
| sort | query | string | no | field,asc or field,desc. |

### Response

200 OK, type PlanMappingList.

### Example from the running service

GET /v1/setup/plan-mapping?setupId=2&classification=NEW&size=2 → 200

{

"content": [

{

"code": "AE-1102",

"name": "Aetna TX Open Access EPO Gold 1250",

"classification": "NEW",

"benefitType": {

"code": "MED",

"name": "Medical"

},

"situs": "TX",

"bplCarrier": "Aetna",

"carrier": {

"id": 8,

"name": "Aetna Illinois"

},

"status": "PENDING",

"effectiveFrom": "2027-01-01",

"newPlan": {

"category": "EPO",

"widelyAvailable": true,

"bundleExclusive": false,

"carrierSource": "MANUAL",

"regions": [

{

"region": "TX",

"mandatory": true

}

],

"basePlan": {

"code": "B-AETX-OA-G1250",

"description": "Aetna TX Open Access EPO Gold 1250",

"offeringPlanDescription": "Aetna TX Open Access EPO Gold 1250"

}

}

},

{

"code": "AE-1103",

"name": "Aetna TX Select HMO Silver 2250",

… (shortened)

## 10.3 Change many plans at once

PATCH  /v1/setup/plan-mapping

The same change for several plans, all or none. Two kinds of change are accepted, one per request: for new plans an offering carrier, a base plan (code and description) or both; for continuing and going-away plans one going-away action with one reason (END, CONFIRM, KEEP, RESET or REMOVE).

Other fields (name, category, flags, regions, new name, the regional description) change one plan at a time. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type PlanMappingBulkChange (chapter 19).

Example:

{

"planCodes": [

"KP-1043",

"BS-1018"

],

"changes": {

"goingAway": {

"action": "KEEP",

"reason": "Renewing under the same ID next year"

}

}

}

### Response

200 OK, type array of PlanMappingRow.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A plan the change does not fit, or both kinds of change in one request; the plans are listed. |
| 400 carrier-not-allowed | The carrier is not mapped to the BPL carrier of one of the plans. |
| 400 reason-required | END or KEEP without a reason. |
| 404 not-found | A code is not a plan of this setup; the codes are listed. |

## 10.4 Get one plan

GET  /v1/setup/plan-mapping/{planCode}

One plan of the setup, whatever its classification, with the same sections as the list plus the name history of a continuing plan.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| planCode | path | string | yes | The plan ID (BPL legacy plan ID within the quarter). at most 24 characters |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

200 OK, type PlanMappingRow.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 404 not-found | The code is not a plan of this setup. |

### Example from the running service

GET /v1/setup/plan-mapping/AE-1040?setupId=2 → 200

{

"code": "AE-1040",

"name": "Aetna TX Select HMO Silver 2000",

"classification": "RENAMED",

"benefitType": {

"code": "MED",

"name": "Medical"

},

"situs": "TX",

"bplCarrier": "Aetna",

"carrier": {

"id": 7,

"name": "Aetna Texas"

},

"status": "ACTIVE",

"effectiveFrom": "2026-01-01",

"continuing": {

"newName": "Aetna TX Select HMO Silver 2000 Advantage",

"nameHistory": [

{

"name": "Aetna TX Select HMO Silver 2000",

"effectiveDate": "2026-01-01",

"endDate": "2026-12-31"

},

… 1 more

]

}

}

## 10.5 Change one plan

PATCH  /v1/setup/plan-mapping/{planCode}

Only the fields sent change, and they must fit the plan’s classification:

| Plan classification | Fields it takes |
|---|---|
| NEW | offeringCarrierId, name, planCategoryCode, widelyAvailable, bundleExclusive, associatedPlanCode (empty clears it), regions, baseMapping |
| CONTINUING or RENAMED | newName (an empty name, or the current name, removes the rename); goingAway { action: END, reason } ends the plan by hand |
| GOING_AWAY | goingAway { action: CONFIRM, KEEP (with a reason), RESET or REMOVE (only a plan ended by hand) } |

The carrier of a new plan must be one of the offering carriers mapped to its BPL carrier. Plan ID, quarter and dates never change [FR-10, FR-11]. A plan ended by hand ends on the last day of the current plan year at activation [BR-07]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| planCode | path | string | yes | The plan ID (BPL legacy plan ID within the quarter). at most 24 characters |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type PlanMappingChange (chapter 19).

Example:

{

"offeringCarrierId": 8,

"regions": [

{

"region": "IL",

"mandatory": true

}

],

"baseMapping": {

"basePlanCode": "B-AEIL-HSA-S2000",

"basePlanDescription": "Aetna IL Choice POS II HSA Silver 2000"

}

}

### Response

200 OK, type PlanMappingRow.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A field does not fit the plan’s classification; the message names the classification and what it takes. |
| 400 carrier-not-allowed | The carrier is not mapped to the plan’s BPL carrier. |
| 400 reason-required | END or KEEP without a reason. |
| 404 not-found | The code is not a plan of this setup. |
| 409 invalid-transition | REMOVE on a plan BPL stopped sending (only plans ended by hand can be removed). |

## 10.6 Import base plans from CSV

POST  /v1/setup/plan-mapping/base-plans/import

Sets base plans of new plans from a CSV file (multipart field file) with the columns plan_code, base_plan_code and base_plan_description. Every line gets a result: accepted, skipped (no change) or rejected with the reason [FR-13]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

multipart/form-data with the CSV file in the field file (see 2.9).

### Response

200 OK, type UploadResult.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 upload-rejected | Not a CSV file, larger than 10 MB, or a required column is missing. |

# 11. Cohorts (Phase 04)

## 11.1 About this category

Base path: /v1/setup/cohort

A cohort is the configuration group of one OE quarter. Its plan years are the periods it has been set up for. Each setup reuses the cohort of its quarter and adds the new plan year, from the plan-year start date to the end of the plan year [FR-16].

Give either setupId (the setup’s data on every date, each row with its status) or exchange, quarter and planYear of a live quarter (what is in effect on that plan year’s first day; 404 unless the quarter is live).

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/cohort | List cohorts |
| POST | /v1/setup/cohort | Create a cohort |
| PATCH | /v1/setup/cohort/{cohortId} | Change a cohort |
| DELETE | /v1/setup/cohort/{cohortId} | Remove a cohort |
| POST | /v1/setup/cohort/{cohortId}/plan-years | Add a plan year |
| PATCH | /v1/setup/cohort/{cohortId}/plan-years/{planYearId} | Change a plan year |
| DELETE | /v1/setup/cohort/{cohortId}/plan-years/{planYearId} | Remove a plan year |

## 11.2 List cohorts

GET  /v1/setup/cohort

Every cohort with its plan years and their status.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type array of CohortView.

### Example from the running service

GET /v1/setup/cohort?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"quarter": "Q1",

"planYears": [

{

"id": 2,

"startDate": "2026-01-01",

"endDate": "2026-12-31",

"status": "ACTIVE"

}

]

}

]

## 11.3 Create a cohort

POST  /v1/setup/cohort

Creates the cohort of an OE quarter. There is exactly one cohort per quarter [COH-01]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CohortRequest (chapter 19).

Example:

{

"openEnrollmentQuarter": "Q1"

}

### Response

201 Created, type CohortView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | The database already holds a cohort for this quarter. A second cohort for a quarter is also caught by the Phase 04 checks [COH-01]. |

## 11.4 Change a cohort

PATCH  /v1/setup/cohort/{cohortId}

Changes the cohort’s quarter. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| cohortId | path | integer | yes | The cohort. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CohortRequest (chapter 19).

Example:

{

"openEnrollmentQuarter": "Q1"

}

### Response

200 OK, type CohortView.

## 11.5 Remove a cohort

DELETE  /v1/setup/cohort/{cohortId}

Removes a cohort the setup created. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| cohortId | path | integer | yes | The cohort. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 11.6 Add a plan year

POST  /v1/setup/cohort/{cohortId}/plan-years

Adds the new plan year to the cohort, from the plan-year start date to the end of the plan year; the prior plan year ends the day before [COH-02]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| cohortId | path | integer | yes | The cohort. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type PlanYearRequest (chapter 19).

Example:

{

"startDate": "2027-01-01",

"endDate": "2027-12-31"

}

### Response

201 Created, type PlanYear.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | The end date is before the start date. |
| 409 duplicate | A plan year with this start date exists. |

## 11.7 Change a plan year

PATCH  /v1/setup/cohort/{cohortId}/plan-years/{planYearId}

Changes the start and end dates of a plan year. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| cohortId | path | integer | yes | The cohort. |
| planYearId | path | integer | yes | The cohort’s plan year. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type PlanYearRequest (chapter 19).

Example:

{

"startDate": "2027-01-01",

"endDate": "2027-12-31"

}

### Response

200 OK, type PlanYear.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | The end date is before the start date. |

## 11.8 Remove a plan year

DELETE  /v1/setup/cohort/{cohortId}/plan-years/{planYearId}

Removes a plan year the setup added. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| cohortId | path | integer | yes | The cohort. |
| planYearId | path | integer | yes | The cohort’s plan year. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

# 12. Rule sets and carrier rules (Phase 04)

## 12.1 About this category

Base path: /v1/setup/rules

A rule set holds what clients of a quarter may offer: flags (yes-or-no rules such as “dental can be offered without medical”) and configs (values such as the largest group size). A quarter can hold several rule sets [FR-17].

Carrier rules say where a carrier’s plans of a benefit type may be offered (a restriction of up to 16 characters, for example CA_ONLY), whether the carrier is a primary carrier and whether clients can deselect its plans. A carrier that is not primary is offered only together with one of its primary carriers, which must belong to the same rule set [FR-17].

Everything here is effective-dated. Configuration from earlier years that has not ended continues; a change to a row already in effect ends it on the last day of the current plan year and adds the changed copy from the plan-year start date [BR-03]. Give either setupId (the setup’s data on every date, each row with its status) or exchange, quarter and planYear of a live quarter (what is in effect on that plan year’s first day; 404 unless the quarter is live).

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/rules/carrier-rules | List carrier rules |
| POST | /v1/setup/rules/carrier-rules | Create a carrier rule |
| GET | /v1/setup/rules/rule-sets | List rule sets |
| POST | /v1/setup/rules/rule-sets | Create a rule set |
| GET | /v1/setup/rules/carrier-rules/{carrierRuleId} | Get one carrier rule |
| PATCH | /v1/setup/rules/carrier-rules/{carrierRuleId} | Change a carrier rule |
| DELETE | /v1/setup/rules/carrier-rules/{carrierRuleId} | Remove a carrier rule |
| GET | /v1/setup/rules/rule-sets/{ruleSetId} | Get one rule set |
| DELETE | /v1/setup/rules/rule-sets/{ruleSetId} | Remove a rule set |
| PUT | /v1/setup/rules/carrier-rules/{carrierRuleId}/primary-carriers | Set a rule’s primary carriers |
| POST | /v1/setup/rules/rule-sets/{ruleSetId}/entries | Add a flag or config |
| PATCH | /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId} | Change a flag or config |
| DELETE | /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId} | Remove a flag or config |

## 12.2 List carrier rules

GET  /v1/setup/rules/carrier-rules

Every carrier rule with its carrier, benefit type, rule set and primary carriers.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| ruleSetId | query | integer | no | Only rows of this rule set. |
| carrierId | query | integer | no | The offering carrier. |
| benefitTypeCode | query | string | no | Only plans of this benefit type. |

### Response

200 OK, type array of CarrierRuleView.

### Example from the running service

GET /v1/setup/rules/carrier-rules?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"carrier": {

"id": 1,

"name": "Kaiser California"

},

"benefitType": {

"code": "MED",

"name": "Medical"

},

"rule": "Kaiser California MED plans offered only for employees in CA",

"restriction": "CA_ONLY",

"planDeselectionAvailable": false,

"primaryCarrier": false,

"hqStateCode": "CA",

"primaryCarriers": [

{

"carrierRuleId": 9,

"carrier": {

"id": 9,

"name": "Blue Shield of California"

}

}

],

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

{

"id": 2,

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"carrier": {

… (shortened)

## 12.3 Create a carrier rule

POST  /v1/setup/rules/carrier-rules

Creates a rule for a carrier and benefit type in a rule set. One rule per rule set, carrier and benefit type on any date [RUL-04]; restriction up to 16 characters. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CarrierRuleRequest (chapter 19).

Example:

{

"offeringRuleSetId": 1,

"offeringCarrierId": 17,

"benefitTypeCode": "MED",

"rule": "Oscar NY MED plans offered only for employees in NY",

"restriction": "NY_ONLY",

"isPlanDeselectionAvailable": true,

"isPrimaryCarrier": true,

"hqStateCode": "NY"

}

### Response

201 Created, type CarrierRuleView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | The database already holds this rule. A second rule for the same rule set, carrier and benefit type on the plan-year start date is also caught by the Phase 04 checks [RUL-04]. |

## 12.4 List rule sets

GET  /v1/setup/rules/rule-sets

Every rule set with its flags and configs embedded.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type array of RuleSetView.

### Example from the running service

GET /v1/setup/rules/rule-sets?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"cohort": {

"id": 1,

"quarter": "Q1"

},

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"flags": [

{

"id": 1,

"key": "ALLOW_DEPENDENT_PLANS",

"value": true,

"description": "Dependent plans can be offered",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

… 8 more

],

"configs": [

{

"id": 1,

"key": "MAX_EMPLOYEES",

"value": "100",

"description": "Largest group size",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

… 7 more

]

}

]

## 12.5 Create a rule set

POST  /v1/setup/rules/rule-sets

Creates a rule set in a cohort, from the plan-year start date. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type RuleSetRequest (chapter 19).

Example:

{

"cohortId": 1

}

### Response

201 Created, type RuleSetView.

## 12.6 Get one carrier rule

GET  /v1/setup/rules/carrier-rules/{carrierRuleId}

One carrier rule with its primary carriers.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierRuleId | path | integer | yes | The carrier rule. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type CarrierRuleView.

### Example from the running service

GET /v1/setup/rules/carrier-rules/1?exchange=TN-III&quarter=Q1&planYear=2026 → 200

{

"id": 1,

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"carrier": {

"id": 1,

"name": "Kaiser California"

},

"benefitType": {

"code": "MED",

"name": "Medical"

},

"rule": "Kaiser California MED plans offered only for employees in CA",

"restriction": "CA_ONLY",

"planDeselectionAvailable": false,

"primaryCarrier": false,

"hqStateCode": "CA",

"primaryCarriers": [

{

"carrierRuleId": 9,

"carrier": {

"id": 9,

"name": "Blue Shield of California"

}

}

],

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

}

## 12.7 Change a carrier rule

PATCH  /v1/setup/rules/carrier-rules/{carrierRuleId}

Changes the fields sent, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierRuleId | path | integer | yes | The carrier rule. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type CarrierRuleRequest (chapter 19).

Example:

{

"restriction": "NY_NJ_ONLY"

}

### Response

200 OK, type CarrierRuleView.

## 12.8 Remove a carrier rule

DELETE  /v1/setup/rules/carrier-rules/{carrierRuleId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierRuleId | path | integer | yes | The carrier rule. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 12.9 Get one rule set

GET  /v1/setup/rules/rule-sets/{ruleSetId}

One rule set with its flags and configs.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleSetId | path | integer | yes | The rule set. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type RuleSetView.

### Example from the running service

GET /v1/setup/rules/rule-sets/1?exchange=TN-III&quarter=Q1&planYear=2026 → 200

{

"id": 1,

"cohort": {

"id": 1,

"quarter": "Q1"

},

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"flags": [

{

"id": 1,

"key": "ALLOW_DEPENDENT_PLANS",

"value": true,

"description": "Dependent plans can be offered",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

{

"id": 2,

"key": "REQUIRE_MEDICAL",

"value": true,

"description": "A medical plan is required",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

… 7 more

],

"configs": [

{

"id": 1,

"key": "MAX_EMPLOYEES",

"value": "100",

"description": "Largest group size",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

{

"id": 2,

"key": "MIN_EMPLOYEES",

… (shortened)

## 12.10 Remove a rule set

DELETE  /v1/setup/rules/rule-sets/{ruleSetId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleSetId | path | integer | yes | The rule set. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 12.11 Set a rule’s primary carriers

PUT  /v1/setup/rules/carrier-rules/{carrierRuleId}/primary-carriers

The whole set of primary carrier rules this rule is offered with. Rules not listed stop being primary carriers of it from the new plan year. Each listed rule must be in the same rule set and must itself be a primary carrier. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| carrierRuleId | path | integer | yes | The carrier rule. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type PrimaryCarriersRequest (chapter 19).

Example:

{

"carrierRuleIds": [

9,

10

]

}

### Response

200 OK, type CarrierRuleView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A listed rule is in another rule set or is not a primary carrier. |

## 12.12 Add a flag or config

POST  /v1/setup/rules/rule-sets/{ruleSetId}/entries

Adds an entry to the rule set from the plan-year start date. kind FLAG is a yes-or-no rule (value "true" or "false"); kind CONFIG is a value (any text). A key appears once in a rule set on any date [RUL-02]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleSetId | path | integer | yes | The rule set. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type RuleEntryRequest (chapter 19).

Example:

{

"kind": "FLAG",

"key": "REQUIRE_LTD",

"value": "false",

"description": "Long-term disability is required"

}

### Response

201 Created, type RuleEntryView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | kind missing, or a FLAG value that is not true or false. |
| 409 duplicate | The database already holds this key. A key that appears twice on the plan-year start date is also caught by the Phase 04 checks [RUL-02]. |

## 12.13 Change a flag or config

PATCH  /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId}

Changes the fields sent. kind is required as a parameter because flags and configs keep their own ids. An entry already in effect is ended on the last day of the current plan year and the changed copy starts on the plan-year start date; an entry the setup added is changed in place [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleSetId | path | integer | yes | The rule set. |
| entryId | path | integer | yes | The flag or config. |
| kind | query | string (one of the values listed) | yes | FLAG or CONFIG: which table the entry id belongs to. Values: FLAG, CONFIG |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type RuleEntryRequest (chapter 19).

Example:

{

"value": "true"

}

### Response

200 OK, type RuleEntryView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A kind in the body that differs from the parameter, or a FLAG value that is not true or false. |

## 12.14 Remove a flag or config

DELETE  /v1/setup/rules/rule-sets/{ruleSetId}/entries/{entryId}

kind is required as a parameter. A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleSetId | path | integer | yes | The rule set. |
| entryId | path | integer | yes | The flag or config. |
| kind | query | string (one of the values listed) | yes | FLAG or CONFIG: which table the entry id belongs to. Values: FLAG, CONFIG |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

# 13. Bundles (Phase 04)

## 13.1 About this category

Base path: /v1/setup/bundle

A bundle is a set of base plans a client can be offered. New plans are offered only through bundle plans [FR-18]. Bundle names are unique among bundles in effect [BUN-01].

For each quarter, a bundle is linked to the quarter’s cohort and a rule set (a “quarter” of the bundle). In that quarter a bundle can be the default bundle for NAICS industry codes: a client whose industry code is listed gets this bundle by default. Each NAICS code has one default bundle per cohort, and codes are 2 to 6 digits [NAI-02].

A bundle also lists the disability options it offers and at most one default life or disability plan per benefit type [DIS-04]. Its plans are a separate paged list because a bundle can hold hundreds of them.

Give either setupId (the setup’s data on every date, each row with its status) or exchange, quarter and planYear of a live quarter (what is in effect on that plan year’s first day; 404 unless the quarter is live).

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/bundle | List bundles |
| POST | /v1/setup/bundle | Create a bundle |
| GET | /v1/setup/bundle/{bundleId} | Get one bundle |
| PATCH | /v1/setup/bundle/{bundleId} | Change a bundle |
| DELETE | /v1/setup/bundle/{bundleId} | Remove a bundle |
| PUT | /v1/setup/bundle/{bundleId}/default-plans | Set the bundle’s default plans |
| PUT | /v1/setup/bundle/{bundleId}/disability-options | Set the bundle’s disability options |
| GET | /v1/setup/bundle/{bundleId}/plans | List a bundle’s plans |
| POST | /v1/setup/bundle/{bundleId}/plans | Add a plan to a bundle |
| POST | /v1/setup/bundle/{bundleId}/quarters | Link a bundle to a quarter |
| POST | /v1/setup/bundle/plans/import | Import bundle plans from CSV |
| PATCH | /v1/setup/bundle/{bundleId}/plans/{planId} | Change a bundle plan |
| DELETE | /v1/setup/bundle/{bundleId}/plans/{planId} | Remove a bundle plan |
| PATCH | /v1/setup/bundle/{bundleId}/quarters/{quarterId} | Change a bundle’s quarter link |
| DELETE | /v1/setup/bundle/{bundleId}/quarters/{quarterId} | Remove a bundle’s quarter link |
| PUT | /v1/setup/bundle/{bundleId}/quarters/{quarterId}/naics-codes | Set the bundle’s NAICS codes |

## 13.2 List bundles

GET  /v1/setup/bundle

Every bundle with its quarters and NAICS codes, disability options, default plans and plan count. The plans themselves are a separate paged list.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type array of BundleView.

### Example from the running service

GET /v1/setup/bundle?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"name": "Q1 Low",

"type": "STATIC",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"planCount": 140,

"quarters": [

{

"id": 1,

"cohort": {

"id": 1,

"quarter": "Q1"

},

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"naicsCodes": [

"448140",

… 3 more

],

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

}

],

"disabilityOptions": [

{

"id": 2,

"description": "LTD 60% only"

},

… 1 more

],

"defaultPlans": [

{

"benefitType": {

"code": "LIFE",

"name": "Basic Life"

… (shortened)

## 13.3 Create a bundle

POST  /v1/setup/bundle

Creates a bundle from the plan-year start date. Names are unique among bundles in effect [BUN-01]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundleRequest (chapter 19).

Example:

{

"name": "Q1 Custom - Retail",

"bundleType": "CUSTOM"

}

### Response

201 Created, type BundleView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | The database already holds this name. Two bundles in effect with the same name are also caught by the Phase 04 checks [BUN-01]. |

## 13.4 Get one bundle

GET  /v1/setup/bundle/{bundleId}

One bundle with its quarters, NAICS codes, disability options, default plans and plan count.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type BundleView.

### Example from the running service

GET /v1/setup/bundle/1?exchange=TN-III&quarter=Q1&planYear=2026 → 200

{

"id": 1,

"name": "Q1 Low",

"type": "STATIC",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"planCount": 140,

"quarters": [

{

"id": 1,

"cohort": {

"id": 1,

"quarter": "Q1"

},

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"naicsCodes": [

"448140",

… 3 more

],

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

}

],

"disabilityOptions": [

{

"id": 2,

"description": "LTD 60% only"

},

{

"id": 7,

"description": "Standalone LTD 50%"

}

],

"defaultPlans": [

{

"benefitType": {

… (shortened)

## 13.5 Change a bundle

PATCH  /v1/setup/bundle/{bundleId}

Changes the name or type, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundleRequest (chapter 19).

Example:

{

"name": "Q1 Low 2027"

}

### Response

200 OK, type BundleView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 duplicate | The database already holds this name. Two bundles in effect with the same name are also caught by the Phase 04 checks [BUN-01]. |

## 13.6 Remove a bundle

DELETE  /v1/setup/bundle/{bundleId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. Its plans, quarters, NAICS codes, disability options and default plans go with it. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 13.7 Set the bundle’s default plans

PUT  /v1/setup/bundle/{bundleId}/default-plans

The whole set of default life and disability plans, at most one per benefit type [DIS-04]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DefaultPlansRequest (chapter 19).

Example:

{

"plans": [

{

"benefitTypeCode": "LIFE",

"offeringBenefitPlanCode": "ML-1053"

},

{

"benefitTypeCode": "LTD",

"offeringBenefitPlanCode": "ML-1058"

}

]

}

### Response

200 OK, type BundleView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A benefit type appears more than once. |

## 13.8 Set the bundle’s disability options

PUT  /v1/setup/bundle/{bundleId}/disability-options

The whole set of disability options the bundle offers. Options not in the set stop being offered from the new plan year. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DisabilityOptionsRequest (chapter 19).

Example:

{

"disabilityOptionIds": [

2,

7

]

}

### Response

200 OK, type BundleView.

## 13.9 List a bundle’s plans

GET  /v1/setup/bundle/{bundleId}/plans

The bundle’s base plans with their offering carrier and benefit type. Optional search on base plan code or carrier name and filter by benefit type. Paged.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| search | query | string | no | Text the code or name contains, ignoring case. at most 100 characters |
| benefitTypeCode | query | string | no | Only plans of this benefit type. |
| page | query | integer | no | Page number, starting at 0. |
| size | query | integer | no | Rows per page; default 50, at most 1,000. |
| sort | query | string | no | field,asc or field,desc. |

### Response

200 OK, type Page of BundlePlanView.

### Example from the running service

GET /v1/setup/bundle/1/plans?exchange=TN-III&quarter=Q1&planYear=2026&size=2 → 200

{

"content": [

{

"id": 1,

"basePlan": {

"code": "B-AEIL-HSA-S2000",

"description": "Aetna IL Choice POS II HSA Silver 2000"

},

"carrier": {

"id": 8,

"name": "Aetna Illinois"

},

"benefitType": {

"code": "MED",

"name": "Medical"

},

"effectiveFrom": "2026-01-01",

"status": "ACTIVE"

},

{

"id": 2,

"basePlan": {

"code": "B-AEIL-HSA-S2500",

"description": "Aetna IL Choice POS II HSA Silver 2500"

},

"carrier": {

"id": 8,

"name": "Aetna Illinois"

},

"benefitType": {

"code": "MED",

"name": "Medical"

},

"effectiveFrom": "2026-01-01",

"status": "ACTIVE"

}

],

"page": {

"number": 0,

… (shortened)

## 13.10 Add a plan to a bundle

POST  /v1/setup/bundle/{bundleId}/plans

Adds a base plan with its offering carrier and benefit type from the plan-year start date. The base plan, carrier and benefit type must exist [BUN-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundlePlanRequest (chapter 19).

Example:

{

"baseBenefitPlanCode": "B-AEIL-HSA-S2000",

"offeringCarrierId": 8,

"benefitTypeCode": "MED"

}

### Response

201 Created, type BundlePlanView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | The base plan, carrier or benefit type does not exist. |

## 13.11 Link a bundle to a quarter

POST  /v1/setup/bundle/{bundleId}/quarters

Links the bundle to a cohort and one of its rule sets from the plan-year start date. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundleQuarterRequest (chapter 19).

Example:

{

"cohortId": 1,

"offeringRuleSetId": 1

}

### Response

201 Created, type Quarter.

## 13.12 Import bundle plans from CSV

POST  /v1/setup/bundle/plans/import

Adds bundle plans from a CSV file (multipart field file) with the columns bundle_id, offering_carrier_id, base_benefit_plan_code and benefit_type_code. Every line gets a result: accepted, skipped or rejected with the reason [FR-18, FR-35]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

multipart/form-data with the CSV file in the field file (see 2.9).

### Response

200 OK, type UploadResult.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 upload-rejected | Not a CSV file, larger than 10 MB, or a required column is missing. |

## 13.13 Change a bundle plan

PATCH  /v1/setup/bundle/{bundleId}/plans/{planId}

Changes the fields sent, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| planId | path | integer | yes | The bundle plan row. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundlePlanRequest (chapter 19).

Example:

{

"offeringCarrierId": 7

}

### Response

200 OK, type BundlePlanView.

## 13.14 Remove a bundle plan

DELETE  /v1/setup/bundle/{bundleId}/plans/{planId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| planId | path | integer | yes | The bundle plan row. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 13.15 Change a bundle’s quarter link

PATCH  /v1/setup/bundle/{bundleId}/quarters/{quarterId}

Changes the cohort or rule set of the link, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| quarterId | path | integer | yes | The bundle’s quarter link. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type BundleQuarterRequest (chapter 19).

Example:

{

"offeringRuleSetId": 1

}

### Response

200 OK, type Quarter.

## 13.16 Remove a bundle’s quarter link

DELETE  /v1/setup/bundle/{bundleId}/quarters/{quarterId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| quarterId | path | integer | yes | The bundle’s quarter link. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

## 13.17 Set the bundle’s NAICS codes

PUT  /v1/setup/bundle/{bundleId}/quarters/{quarterId}/naics-codes

The whole set of NAICS codes that default to this bundle in the quarter. Codes not in the set stop defaulting to it from the new plan year; new codes start on the plan-year start date. Each code is 2 to 6 digits and has one default bundle per cohort [NAI-01, NAI-02]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| bundleId | path | integer | yes | The bundle. |
| quarterId | path | integer | yes | The bundle’s quarter link. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type NaicsCodesRequest (chapter 19).

Example:

{

"codes": [

"541611",

"541330",

… 1 more

]

}

### Response

200 OK, type Quarter.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A code is not 2 to 6 digits. |

# 14. Disability options (Phase 04)

## 14.1 About this category

Base path: /v1/setup/life-disability/options

A disability option is a combination a client chooses from, for example “STD 60% and LTD 60%”, shown in display order. Its plans are what it is made of; one plan of an option is its primary plan [FR-19].

Give either setupId (the setup’s data on every date, each row with its status) or exchange, quarter and planYear of a live quarter (what is in effect on that plan year’s first day; 404 unless the quarter is live).

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/life-disability/options | List disability options |
| POST | /v1/setup/life-disability/options | Create a disability option |
| GET | /v1/setup/life-disability/options/{optionId} | Get one disability option |
| PATCH | /v1/setup/life-disability/options/{optionId} | Change a disability option |
| DELETE | /v1/setup/life-disability/options/{optionId} | Remove a disability option |
| POST | /v1/setup/life-disability/options/{optionId}/plans | Add a plan to an option |
| PATCH | /v1/setup/life-disability/options/{optionId}/plans/{planId} | Change an option plan |
| DELETE | /v1/setup/life-disability/options/{optionId}/plans/{planId} | Remove an option plan |

## 14.2 List disability options

GET  /v1/setup/life-disability/options

Every disability option with its plans embedded.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type array of DisabilityOptionView.

### Example from the running service

GET /v1/setup/life-disability/options?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"description": "STD 60% and LTD 60%",

"region": "ALL",

"standalone": false,

"displaySequence": 1,

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"plans": [

{

"id": 1,

"benefitType": {

"code": "STD",

"name": "Short-Term Disability"

},

"plan": {

"code": "ML-1054",

"name": "MetLife Short-Term Disability 60%"

},

"description": "MetLife Short-Term Disability 60%",

"shortDescription": "STD 60%",

"employeePaid": false,

"primaryPlan": true,

"taxFree": false

},

… 1 more

]

},

{

"id": 2,

"description": "LTD 60% only",

"region": "ALL",

"standalone": false,

"displaySequence": 2,

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"plans": [

{

… (shortened)

## 14.3 Create a disability option

POST  /v1/setup/life-disability/options

Creates an option from the plan-year start date. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DisabilityOptionRequest (chapter 19).

Example:

{

"description": "LTD 70%",

"region": "ALL",

"isStandalone": false,

"displaySequence": 9

}

### Response

201 Created, type DisabilityOptionView.

## 14.4 Get one disability option

GET  /v1/setup/life-disability/options/{optionId}

One disability option with its plans.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type DisabilityOptionView.

### Example from the running service

GET /v1/setup/life-disability/options/1?exchange=TN-III&quarter=Q1&planYear=2026 → 200

{

"id": 1,

"description": "STD 60% and LTD 60%",

"region": "ALL",

"standalone": false,

"displaySequence": 1,

"effectiveFrom": "2025-01-01",

"status": "ACTIVE",

"plans": [

{

"id": 1,

"benefitType": {

"code": "STD",

"name": "Short-Term Disability"

},

"plan": {

"code": "ML-1054",

"name": "MetLife Short-Term Disability 60%"

},

"description": "MetLife Short-Term Disability 60%",

"shortDescription": "STD 60%",

"employeePaid": false,

"primaryPlan": true,

"taxFree": false

},

{

"id": 2,

"benefitType": {

"code": "LTD",

"name": "Long-Term Disability"

},

"plan": {

"code": "ML-1057",

"name": "MetLife Long-Term Disability 60%"

},

"description": "MetLife Long-Term Disability 60%",

"shortDescription": "LTD 60%",

"employeePaid": false,

"primaryPlan": false,

… (shortened)

## 14.5 Change a disability option

PATCH  /v1/setup/life-disability/options/{optionId}

Changes the fields sent, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DisabilityOptionRequest (chapter 19).

Example:

{

"displaySequence": 3

}

### Response

200 OK, type DisabilityOptionView.

## 14.6 Remove a disability option

DELETE  /v1/setup/life-disability/options/{optionId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 409 invalid-transition | A bundle offers the option in the new plan year. |

## 14.7 Add a plan to an option

POST  /v1/setup/life-disability/options/{optionId}/plans

Adds a plan to the option from the plan-year start date. One plan of an option is its primary plan [DIS-04]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DisabilityOptionPlanRequest (chapter 19).

Example:

{

"benefitTypeCode": "LTD",

"offeringBenefitPlanCode": "ML-1057",

"description": "MetLife Long-Term Disability 60%",

"shortDescription": "LTD 60%",

"isPrimaryPlan": true,

"isEmployeePaid": false,

"isTaxFree": false

}

### Response

201 Created, type OptionPlan.

## 14.8 Change an option plan

PATCH  /v1/setup/life-disability/options/{optionId}/plans/{planId}

Changes the fields sent, following the change rule [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| planId | path | integer | yes | The plan row of the disability option. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type DisabilityOptionPlanRequest (chapter 19).

Example:

{

"isEmployeePaid": true

}

### Response

200 OK, type OptionPlan.

## 14.9 Remove an option plan

DELETE  /v1/setup/life-disability/options/{optionId}/plans/{planId}

A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| optionId | path | integer | yes | The disability or excess option. |
| planId | path | integer | yes | The plan row of the disability option. |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

# 15. Supplements (Phase 04)

## 15.1 About this category

Base path: /v1/setup/supplements

Excess options (extra life, AD&D or disability coverage) and voluntary plan types belong to a rule set [FR-19]. Reads can be narrowed to one rule set with ruleSetId.

Give either setupId (the setup’s data on every date, each row with its status) or exchange, quarter and planYear of a live quarter (what is in effect on that plan year’s first day; 404 unless the quarter is live).

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/supplements | List supplements |
| POST | /v1/setup/supplements | Create a supplement |
| PATCH | /v1/setup/supplements/{supplementId} | Change a supplement |
| DELETE | /v1/setup/supplements/{supplementId} | Remove a supplement |

## 15.2 List supplements

GET  /v1/setup/supplements

Every supplement with its rule set: EXCESS rows carry a code, VOLUNTARY rows a benefit type and display order. Optional filters: type and ruleSetId. Without a type, excess options come first, then voluntary plan types in display order.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| quarter | query | string | no | Open-enrollment quarter, for example Q1. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| ruleSetId | query | integer | no | Only rows of this rule set. |
| type | query | string (one of the values listed) | no | EXCESS or VOLUNTARY. Values: EXCESS, VOLUNTARY |

### Response

200 OK, type array of SupplementView.

### Example from the running service

GET /v1/setup/supplements?exchange=TN-III&quarter=Q1&planYear=2026 → 200

[

{

"id": 1,

"type": "EXCESS",

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"code": "XS-LIFE-1X",

"description": "Excess life, 1x salary",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

{

"id": 2,

"type": "EXCESS",

"ruleSet": {

"id": 1,

"quarter": "Q1"

},

"code": "XS-LIFE-2X",

"description": "Excess life, 2x salary",

"effectiveFrom": "2025-01-01",

"status": "ACTIVE"

},

… 6 more

]

## 15.3 Create a supplement

POST  /v1/setup/supplements

Adds a supplement to a rule set from the plan-year start date. type is required; EXCESS takes code and description, VOLUNTARY takes benefitTypeCode, description and displayOrder. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type SupplementRequest (chapter 19).

Example:

{

"type": "VOLUNTARY",

"offeringRuleSetId": 1,

"benefitTypeCode": "CI",

"description": "Voluntary critical illness",

"displayOrder": 2

}

### Response

201 Created, type SupplementView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | type missing, or a field of the other type (for example displayOrder on an EXCESS supplement). |

## 15.4 Change a supplement

PATCH  /v1/setup/supplements/{supplementId}

Changes the fields sent, following the change rule [BR-03]. type is required as a parameter because each type keeps its own ids; the fields must fit that type. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| supplementId | path | integer | yes | The supplement. |
| type | query | string (one of the values listed) | yes | EXCESS or VOLUNTARY. Values: EXCESS, VOLUNTARY |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Request body

application/json, type SupplementRequest (chapter 19).

Example:

{

"description": "Excess AD&D, twice the salary"

}

### Response

200 OK, type SupplementView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | A field of the other type, or a type in the body that differs from the parameter. |

## 15.5 Remove a supplement

DELETE  /v1/setup/supplements/{supplementId}

type is required as a parameter. A row this setup added (starting on the plan-year start date) is deleted; a row already in effect is ended on the day before the plan-year start date, so earlier plan years keep it [BR-03]. setupId is required: the change starts on that setup’s plan-year start date and is recorded in its history. Refused with 423 while the setup is awaiting approval or activating.

Permission: bss-setup:phase:edit (Admin, CDM, Business)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| supplementId | path | integer | yes | The supplement. |
| type | query | string (one of the values listed) | yes | EXCESS or VOLUNTARY. Values: EXCESS, VOLUNTARY |
| setupId | query | integer | yes | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |

### Response

204 No Content, no body.

# 16. Live offering (read only)

## 16.1 About this category

Base path: /v1/setup/offering, /v1/setup/plans

Plans created by a setup are offered to no one until the setup is activated; then all of them become active together [BR-06]. These endpoints show only what is live.

The offering overview has one tile per exchange and OE quarter for a chosen plan year: whether it is live, being set up or not set up, its plan-year dates and counts, and the setup that activated it. A quarter whose plan year is still being set up shows nothing of that setup [FR-46].

One plans resource serves both readers [D-37]. With exchange and planYear it returns the plans of a live quarter as in effect on its plan-year start date, for the read-only Plans screen. With asOf it returns the active plans of a quarter on that date, for downstream services, above all the BSS transactional service [FR-30]. Service accounts may use only the date form. Filters by state, region and bundle for the transactional service are planned and not built yet; how that service supplies the employee’s state or region and the client’s bundle is still open [OI-35].

No event is sent when a setup is activated [D-38]. A downstream service reads with asOf when it needs plans, and a setup’s plans appear in the answer the moment it is activated. If a downstream service keeps its own copy of plans, it re-reads them; whether any service needs to be told instead is open [OI-37].

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/offering | Get the offering overview |
| GET | /v1/setup/plans | List the plans of a quarter |
| GET | /v1/setup/plans/{planCode} | Get one plan of a quarter |

## 16.2 Get the offering overview

GET  /v1/setup/offering

One tile per exchange and OE quarter for a plan year (default: the plan year in effect today), with the available plan years. A live tile carries its plan-year dates, the counts of active plans, carriers, bundles and rules, and the setup that activated it with who approved it and when. A quarter in setup shows nothing of that setup [FR-46, BR-06].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |

### Response

200 OK, type Offerings.

### Example from the running service

GET /v1/setup/offering?planYear=2026 → 200

{

"planYear": 2026,

"availableYears": [

2025,

2026,

… 1 more

],

"defaultYear": 2026,

"tiles": [

{

"exchange": "TN-I",

"quarter": "AC",

"planYear": 2026,

"status": "NOT_SET_UP"

},

{

"exchange": "TN-II",

"quarter": "SM",

"planYear": 2026,

"status": "NOT_SET_UP"

},

… 7 more

]

}

## 16.3 List the plans of a quarter

GET  /v1/setup/plans

Two forms, never combined. With exchange and planYear: the plans of a live quarter as in effect on its plan-year start date, for the read-only Plans screen (404 unless the quarter is live). Without them: the active plans of the quarter on asOf (default today), for downstream services such as the BSS transactional service [FR-30, FR-46].

Service accounts may use only the date form. Plans of a setup that is not activated never appear [BR-06]. Each plan comes with its carrier, regions and base plan; up to 1,000 per page. Filters by state, region and bundle are planned and not built yet [OI-35].

Permission: bss-setup:read (Admin, CDM, Business, Viewer) or bss-setup:active-plans:read (Service account)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| quarter | query | string | yes | Open-enrollment quarter, for example Q1. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| asOf | query | date (yyyy-MM-dd) | no | Date to read on (yyyy-MM-dd); default today. |
| search | query | string | no | Text the code or name contains, ignoring case. at most 100 characters |
| page | query | integer | no | Page number, starting at 0. |
| size | query | integer | no | Rows per page; default 50, at most 1,000. |
| sort | query | string | no | field,asc or field,desc. |

### Response

200 OK, type Page of OfferedPlanView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | exchange without planYear (or the reverse), or both forms together. |
| 403 forbidden | A service account uses the live-quarter form. |
| 404 not-found | The quarter is not live for this plan year. |

### Example from the running service

GET /v1/setup/plans?quarter=Q1&asOf=2026-06-01&size=2 → 200

{

"content": [

{

"code": "AE-1001",

"quarter": "Q1",

"name": "Aetna TX Choice POS II HSA Bronze 4500",

"benefitType": {

"code": "MED",

"name": "Medical"

},

"carrier": {

"id": 7,

"name": "Aetna Texas"

},

"situs": "TX",

"category": "HSA",

"widelyAvailable": true,

"bundleExclusive": false,

"effectiveFrom": "2025-01-01",

"regions": [

{

"region": "TX",

"mandatory": true

}

],

"basePlan": {

"code": "B-AETX-HSA-B4500",

"description": "Aetna TX Choice POS II HSA Bronze 4500"

}

},

{

"code": "AE-1002",

"quarter": "Q1",

"name": "Aetna TX Choice POS II HSA Bronze 6000",

"benefitType": {

"code": "MED",

"name": "Medical"

},

"carrier": {

… (shortened)

## 16.4 Get one plan of a quarter

GET  /v1/setup/plans/{planCode}

One plan in either form of the list: in the live quarter, or active on asOf, with its regions and base plan.

Permission: bss-setup:read (Admin, CDM, Business, Viewer) or bss-setup:active-plans:read (Service account)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| planCode | path | string | yes | The plan ID (BPL legacy plan ID within the quarter). at most 24 characters |
| quarter | query | string | yes | Open-enrollment quarter, for example Q1. |
| exchange | query | string | no | Exchange code, for example TN-III. With quarter and planYear: a live quarter. |
| planYear | query | integer | no | Plan year, four digits. 1000 to 9999 |
| asOf | query | date (yyyy-MM-dd) | no | Date to read on (yyyy-MM-dd); default today. |

### Response

200 OK, type OfferedPlanView.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 403 forbidden | A service account uses the live-quarter form. |
| 404 not-found | The plan is not in the live quarter, or not active on that date. |

### Example from the running service

GET /v1/setup/plans/AE-1001?exchange=TN-III&quarter=Q1&planYear=2026 → 200

{

"code": "AE-1001",

"quarter": "Q1",

"name": "Aetna TX Choice POS II HSA Bronze 4500",

"benefitType": {

"code": "MED",

"name": "Medical"

},

"carrier": {

"id": 7,

"name": "Aetna Texas"

},

"situs": "TX",

"category": "HSA",

"widelyAvailable": true,

"bundleExclusive": false,

"effectiveFrom": "2025-01-01",

"regions": [

{

"region": "TX",

"mandatory": true

}

],

"basePlan": {

"code": "B-AETX-HSA-B4500",

"description": "Aetna TX Choice POS II HSA Bronze 4500"

}

}

# 17. Validation rule library

## 17.1 About this category

Base path: /v1/setup/validation-rules

Rules are kept as data: ID, area, title, how to fix, severity, the stages it runs in, owner and version. An Admin adds or changes a rule; every change is a new DRAFT version. A second Admin, who is not the author, approves it before it is used; an approved version is never edited. A rule can be test-run against a setup first, and a rule can be retired [FR-42].

Rule SQL only reads data. It runs through a separate read-only database user with a time limit per rule; a rule that errors or times out counts as blocking.

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/validation-rules | List validation rules |
| POST | /v1/setup/validation-rules | Add a validation rule |
| GET | /v1/setup/validation-rules/{ruleId} | Get one validation rule |
| PATCH | /v1/setup/validation-rules/{ruleId} | Change, approve or retire a rule |
| POST | /v1/setup/validation-rules/test-runs | Test-run a rule |

## 17.2 List validation rules

GET  /v1/setup/validation-rules

The newest version of each rule, with the version that runs today.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Response

200 OK, type array of RuleView.

### Example from the running service

GET /v1/setup/validation-rules → 200

[

{

"rule": {

"pk": 25,

"ruleId": "BAS-01",

"version": 1,

"area": "PLANS",

"title": "Every new plan has a base plan mapping in effect on S with a carrier",

"fix": "Correct the base plan mapping in Plan mapping › Base plans",

"severity": "BLOCKING",

"stages": [

"P03"

],

"kind": "SQL",

"sql": "SELECT p.offering_benefit_plan_code AS plan_code FROM offering_benefit_plan p\nWHERE p.setup_request_id = :id AND NOT EXISTS (\n    SELECT 1 FROM offering_base…",

"owner": "BSS Data Setup",

"status": "APPROVED",

"createdBy": "SYSTEM",

"createdAt": "2026-11-28T18:13:30.98653",

"approvedBy": "SYSTEM",

"approvedAt": "2026-11-28T18:13:30.98653"

},

"liveVersion": 1

},

{

"rule": {

"pk": 26,

"ruleId": "BAS-02",

"version": 1,

"area": "PLANS",

"title": "The base-mapping carrier equals the plan’s carrier",

"fix": "Assign the carrier again so both match",

"severity": "BLOCKING",

"stages": [

"P03"

],

"kind": "SQL",

"sql": "SELECT p.offering_benefit_plan_code AS plan_code, p.offering_carrier_id AS plan_carrier, m.offering_carrier_id AS mapping_carrier\nFROM offering_benefit_plan …",

"owner": "BSS Data Setup",

… (shortened)

## 17.3 Add a validation rule

POST  /v1/setup/validation-rules

Saves a new rule as DRAFT version 1. It does not run until a second Admin approves it [FR-42]. The SQL is checked before it is saved: it may only read, may use only known tables and must use the engine’s named parameters.

Permission: bss-setup:rule:write (Admin)

### Request body

application/json, type RuleInput (chapter 19).

Example:

{

"ruleId": "BUN-09",

"area": "BUNDLES",

"title": "Every bundle offers at least one medical plan",

"fix": "Add a medical bundle plan in Plan-year setup, Bundles",

"severity": "BLOCKING",

"stages": [

"P04"

],

"sql": "SELECT b.id AS bundle_id, b.name AS bundle_name FROM bundle b WHERE NOT EXISTS (SELECT 1 FROM bundle_plan p WHERE p.bundle_id = b.id AND p.benefit_type_code = 'MED')",

"owner": "BSS Data Setup"

}

### Response

201 Created, type Rule.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | The SQL writes data, uses an unknown table or misses a required parameter. |
| 409 duplicate | A rule with this ID exists. |

## 17.4 Get one validation rule

GET  /v1/setup/validation-rules/{ruleId}

One rule with every version, newest first, and the version live today.

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleId | path | string | yes | The rule ID, for example FND-02. Pattern [A-Z]{3}-\d{2} |

### Response

200 OK, type RuleView.

### Example from the running service

GET /v1/setup/validation-rules/FND-02 → 200

{

"rule": {

"pk": 10,

"ruleId": "FND-02",

"version": 1,

"area": "FOUNDATION",

"title": "Every BPL carrier used by a new plan has an offering carrier",

"fix": "Create an offering carrier for the BPL carrier in Foundation › Carriers",

"severity": "BLOCKING",

"stages": [

"P02"

],

"kind": "BUILT_IN",

"owner": "BSS Data Setup",

"status": "APPROVED",

"createdBy": "SYSTEM",

"createdAt": "2026-11-28T18:13:30.98653",

"approvedBy": "SYSTEM",

"approvedAt": "2026-11-28T18:13:30.98653"

},

"liveVersion": 1,

"versions": [

{

"pk": 10,

"ruleId": "FND-02",

"version": 1,

"area": "FOUNDATION",

"title": "Every BPL carrier used by a new plan has an offering carrier",

"fix": "Create an offering carrier for the BPL carrier in Foundation › Carriers",

"severity": "BLOCKING",

"stages": [

"P02"

],

"kind": "BUILT_IN",

"owner": "BSS Data Setup",

"status": "APPROVED",

"createdBy": "SYSTEM",

"createdAt": "2026-11-28T18:13:30.98653",

"approvedBy": "SYSTEM",

… (shortened)

## 17.5 Change, approve or retire a rule

PATCH  /v1/setup/validation-rules/{ruleId}

Three uses that cannot be combined: definition fields (title, fix, severity, stages, SQL, owner) save a new DRAFT version; status APPROVED approves the newest draft; status RETIRED retires the rule.

Approving needs the rule-approve permission and must be done by an Admin who did not write the draft [FR-42].

Permission: bss-setup:rule:write; approving needs bss-setup:rule:approve (Admin, not the author).

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| ruleId | path | string | yes | The rule ID, for example FND-02. Pattern [A-Z]{3}-\d{2} |

### Request body

application/json, type RuleChange (chapter 19).

Example:

{

"status": "APPROVED"

}

### Response

200 OK, type Rule.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 403 forbidden | The approver wrote the draft, or lacks the permission. |
| 409 invalid-transition | There is no draft to approve. |

## 17.6 Test-run a rule

POST  /v1/setup/validation-rules/test-runs

Runs a saved rule (ruleId) or an unsaved draft (draft) against one setup and returns the result. Nothing is stored. Send exactly one of ruleId and draft.

Permission: bss-setup:rule:write (Admin)

### Request body

application/json, type RuleTestRun (chapter 19).

Example:

{

"setupId": 2,

"ruleId": "FND-07"

}

### Response

200 OK, type CheckResult.

### Errors specific to this operation

| Status and code | When |
|---|---|
| 400 validation-failed | Both or neither of ruleId and draft, or the draft SQL fails the check. |

# 18. Audit log

## 18.1 About this category

Base path: /v1/setup/audit

Every change, decision, upload and status change is recorded with who made it, when, and the old and new values [BR-12]. Users can search the history of any setup or record [FR-36].

table and key are the one place storage names are exposed on purpose: the audit log records what changed in the database, and support needs to match it to a row.

| Method | Path | What it does |
|---|---|---|
| GET | /v1/setup/audit | Search the audit log |

## 18.2 Search the audit log

GET  /v1/setup/audit

Every recorded change, newest first, with old and new values. Filters: setupId, table, key, actor, action and a time range (from, to). Paged [FR-36, BR-12].

Permission: bss-setup:read (Admin, CDM, Business, Viewer)

### Parameters

| Name | In | Type | Required | Description |
|---|---|---|---|---|
| setupId | query | integer | no | The setup. For reads: its data on every date. For writes: the setup the change belongs to; the change starts on its plan-year start date. |
| table | query | string | no | Database table name, for example offering_benefit_plan. |
| key | query | string | no | Business key of one record. |
| actor | query | string | no | User ID of who made the change. |
| action | query | string (one of the values listed) | no | Kind of change. Values: CREATE, UPDATE, DELETE, STATUS, PHASE, UPLOAD |
| from | query | date-time | no | Only changes made at or after this time. |
| to | query | date-time | no | Only changes made at or before this time. |
| page | query | integer | no | Page number, starting at 0. |
| size | query | integer | no | Rows per page; default 50. |
| sort | query | string | no | field,asc or field,desc. |

### Response

200 OK, type Page of AuditEntry.

### Example from the running service

GET /v1/setup/audit?setupId=2&size=2 → 200

{

"content": [

{

"id": 521,

"setupId": 2,

"table": "offering_carrier",

"key": "8",

"action": "UPDATE",

"oldValue": {

"id": 8,

"name": "Test",

"bplCarrier": "Aetna"

},

"newValue": {

"id": 8,

"name": "Aetna Illinois",

"bplCarrier": "Aetna"

},

"actor": "admin1",

"actorRole": "ADMIN",

"actedAt": "2026-12-04T15:53:55.613591"

},

{

"id": 520,

"setupId": 2,

"table": "offering_carrier_availability",

"key": "21",

"action": "DELETE",

"oldValue": {

"id": 21,

"offeringCarrierId": 8,

"postalCode": "12345",

"county": "Test",

"stateCode": "NY",

"effectiveDate": "2027-01-01",

"endDate": "9999-12-31"

},

"actor": "admin1",

"actorRole": "ADMIN",

… (shortened)

# 19. Data types

Every request and response type, in alphabetical order. “Page of X” is the page wrapper of 2.6 around rows of type X. Required means the request is refused without the field; responses leave out fields with no value.

## 19.1 Activation

| Field | Type | Required | Description |
|---|---|---|---|
| setupId | integer |  | The setup. |
| approvedBy | string |  | User who approved it. |
| approvedAt | date-time |  | When it was approved. |
| activatedAt | date-time |  | When the quarter’s setup was activated. |

## 19.2 AuditEntry

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| setupId | integer |  | The setup. |
| table | string |  | Database table changed. |
| key | string |  | Business key of the record. |
| action | string (one of the values listed) |  | CREATE, UPDATE, DELETE, STATUS, PHASE or UPLOAD. Values: CREATE, UPDATE, DELETE, STATUS, PHASE, UPLOAD |
| oldValue | JsonNode |  | Values before. |
| newValue | JsonNode |  | Values after. |
| actor | string |  | User ID of who acted. |
| actorRole | string |  | Role of who acted. |
| actedAt | date-time |  | When it happened. |

## 19.3 AvailabilityRequest

| Field | Type | Required | Description |
|---|---|---|---|
| postalCode | string |  | ZIP code, 5 or 9 digits; empty means the whole state or county. Pattern ^$\|^\d{5}(-\d{4})?$ |
| county | string |  | County; empty means the whole state or ZIP. at most 50 characters |
| stateCode | string |  | Two-letter state code. at least 1 characters; Pattern ^\s*[A-Za-z]{2}\s*$ |

## 19.4 AvailabilityView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| offeringCarrierId | integer |  | The carrier. |
| postalCode | string |  | ZIP code, 5 or 9 digits; empty means the whole state or county. |
| county | string |  | County; empty means the whole state or ZIP. |
| stateCode | string |  | Two-letter state code. |
| effectiveDate | date (yyyy-MM-dd) |  | First day the row is in effect. |
| endDate | date (yyyy-MM-dd) |  | Last day the row is in effect (9999-12-31 when open-ended). |

## 19.5 BaseMapping

| Field | Type | Required | Description |
|---|---|---|---|
| basePlanCode | string |  | Base plan code. |
| offeringCarrierId | integer |  | Carrier of the base plan. |
| basePlanDescription | string |  | Base plan description. |
| offeringPlanDescription | string |  | Regional plan description. |
| effectiveDate | date (yyyy-MM-dd) |  | First day the row is in effect. |

## 19.6 BaseMappingChange

| Field | Type | Required | Description |
|---|---|---|---|
| basePlanCode | string |  | Base plan code. at most 32 characters; Pattern (?s).*\S.* |
| basePlanDescription | string |  | Base plan description. at most 255 characters |
| offeringPlanDescription | string |  | Regional plan description. at most 255 characters |

## 19.7 BasePlanMapping

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| description | string |  | Base plan description. |
| offeringPlanDescription | string |  | Regional plan description. |

## 19.8 BasePlanRef

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| description | string |  | Description. |

## 19.9 BenefitTypeRef

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| name | string |  | Name. |

## 19.10 BenefitTypeView

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| name | string |  | Name. |
| displaySequence | integer |  | Position in lists. |
| mappedBenefitTypeCode | string |  | BSS type this type is mapped to, if any. |
| newInSetup | boolean |  | The setup’s load added this type. |
| setupPlans | integer |  | Number of the setup’s plans of this type. |

## 19.11 BundlePlanRequest

| Field | Type | Required | Description |
|---|---|---|---|
| offeringCarrierId | integer |  | Offering carrier. |
| baseBenefitPlanCode | string |  | Base plan code. at most 32 characters |
| benefitTypeCode | string |  | Benefit type. at most 10 characters |

## 19.12 BundlePlanView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| basePlan | BasePlanRef |  | Base plan (code and description). |
| carrier | CarrierRef |  | Offering carrier (id and name). |
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.13 BundleQuarterRequest

| Field | Type | Required | Description |
|---|---|---|---|
| cohortId | integer |  | Cohort of the quarter. |
| offeringRuleSetId | integer |  | Rule set the bundle uses in the quarter. |

## 19.14 BundleRequest

| Field | Type | Required | Description |
|---|---|---|---|
| name | string |  | Name. at most 255 characters |
| bundleType | string |  | Bundle type, for example STATIC or CUSTOM. at most 255 characters |

## 19.15 BundleView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| name | string |  | Name. |
| type | string |  | Bundle type, for example STATIC, CUSTOM or FULL_EXCHANGE. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |
| planCount | integer |  | Number of bundle plans in effect on the plan-year start date. |
| quarters | array of Quarter |  | Links to the quarter’s cohort and rule set, with NAICS codes. |
| disabilityOptions | array of DisabilityOptionRef |  | Disability options the bundle offers. |
| defaultPlans | array of DefaultPlan |  | Default life and disability plans, one per benefit type. |

## 19.16 CancelReport

| Field | Type | Required | Description |
|---|---|---|---|
| setupId | integer |  | The setup. |
| reason | string |  | Reason given by the user. |
| cancelledBy | string |  | Admin who cancelled. |
| cancelledAt | date-time |  | When. |
| configurationLeftInPlace | array of AuditEntry |  | Configuration changed during the setup, for manual review. |

## 19.17 CarrierMappingView

| Field | Type | Required | Description |
|---|---|---|---|
| bplCarrier | string |  | BPL carrier (company) the plan or carrier belongs to. |
| newPlanCount | integer |  | New plans of the setup from this BPL carrier. |
| newPlansWithoutCarrier | integer |  | Of those, without an offering carrier. |
| mappedOfferingCarriers | array of CarrierRef |  | Offering carriers mapped to it. |

## 19.18 CarrierRef

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| name | string |  | Name. |

## 19.19 CarrierRequest

| Field | Type | Required | Description |
|---|---|---|---|
| name | string |  | Name. at most 255 characters; Pattern (?s).*\S.* |
| bplCarrier | string |  | BPL carrier (company) the plan or carrier belongs to. at most 255 characters; Pattern (?s).*\S.* |
| exclMedPlan | string |  | Medical plan excluded for this carrier, if any. at most 4 characters |

## 19.20 CarrierRuleRequest

| Field | Type | Required | Description |
|---|---|---|---|
| offeringRuleSetId | integer |  | Rule set. |
| offeringCarrierId | integer |  | Offering carrier. |
| benefitTypeCode | string |  | Benefit type the rule applies to. at most 10 characters |
| rule | string |  | Where the carrier may be offered, in words. at most 255 characters |
| restriction | string |  | Restriction code, up to 16 characters. at most 16 characters |
| isPlanDeselectionAvailable | boolean |  | Clients can deselect the carrier’s plans. |
| isPrimaryCarrier | boolean |  | The carrier is a primary carrier. |
| hqStateCode | string |  | State of the carrier’s headquarters. at most 4 characters |

## 19.21 CarrierRuleView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| ruleSet | RuleSetRef |  | Rule set (id and quarter). |
| carrier | CarrierRef |  | Offering carrier (id and name). |
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| rule | string |  | Where the carrier may be offered, in words. |
| restriction | string |  | Restriction code, up to 16 characters, for example CA_ONLY. |
| planDeselectionAvailable | boolean |  | Clients can deselect this carrier’s plans of a bundle. |
| primaryCarrier | boolean |  | The carrier is a primary carrier. |
| hqStateCode | string |  | State of the carrier’s headquarters. |
| primaryCarriers | array of Primary |  | Primary carriers this carrier is offered with. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.22 CarrierView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| name | string |  | Name. |
| bplCarrier | string |  | BPL carrier (company) the plan or carrier belongs to. |
| exclMedPlan | string |  | Medical plan excluded for this carrier, if any. |
| nameHistory | array of NameRow |  | Every name with its dates. |
| planCount | integer |  | Plans of the carrier in the scope asked for. |

## 19.23 CheckResult

| Field | Type | Required | Description |
|---|---|---|---|
| checkId | string |  | Rule ID. |
| severity | string (one of the values listed) |  | BLOCKING keeps the phase or approval closed; WARNING and INFO inform. Values: BLOCKING, WARNING, INFO |
| result | string (one of the values listed) |  | PASS, FAIL, WARN, INFO, NOT_RUN or ERROR (an error counts as blocking). Values: PASS, FAIL, WARN, INFO, NOT_RUN, ERROR |
| description | string |  | What the rule checks. |
| fix | string |  | How to fix a failure. |
| expected | object |  | Expected value, where the rule compares values. |
| actual | object |  | Actual value, where the rule compares values. |
| rowCount | integer |  | Number of records that break the rule (only the first 500 are returned). |
| rows | array of object |  | The records behind the result. |

## 19.24 CohortRef

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |

## 19.25 CohortRequest

| Field | Type | Required | Description |
|---|---|---|---|
| openEnrollmentQuarter | string |  | Quarter of the cohort. at most 8 characters |

## 19.26 CohortView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |
| planYears | array of PlanYear |  | Plan years of the cohort. |

## 19.27 Config

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| key | string |  | Key of the flag, config or audited record. |
| value | string |  | The value, as text. |
| description | string |  | Description. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.28 ContinuingDetails

| Field | Type | Required | Description |
|---|---|---|---|
| newName | string |  | Name from the plan-year start date, if BPL renamed the plan. |
| previousBplCarrier | string |  | BPL carrier at the last load, when it changed; the plan keeps its offering carrier [BR-15]. |
| nameHistory | array of NameRow |  | Every name with its dates; only when one plan is read. |

## 19.29 ContinuingPlanCounts

| Field | Type | Required | Description |
|---|---|---|---|
| total | integer |  | Continuing plans, renamed ones included. |
| renamed | integer |  | Of those, renamed. |

## 19.30 Counts

| Field | Type | Required | Description |
|---|---|---|---|
| plans | integer |  | Active plans. |
| carriers | integer |  | Carriers with active plans. |
| bundles | integer |  | Bundles. |
| rules | integer |  | Rules. |

## 19.31 CreateRequest

| Field | Type | Required | Description |
|---|---|---|---|
| exchange | string |  | Exchange code, for example TN-III. at least 1 characters |
| quarter | string |  | Open-enrollment quarter, for example Q1. at least 1 characters |
| planYear | integer | yes | Plan year. |
| planYearStart | date (yyyy-MM-dd) | yes | The plan-year start date: new plans and configuration start on this date. |

## 19.32 DatesRequest

| Field | Type | Required | Description |
|---|---|---|---|
| openDate | date (yyyy-MM-dd) | yes | First day the window is open. |
| closeDate | date (yyyy-MM-dd) | yes | Last day; at most three months after the open date. |

## 19.33 DefaultPlan

| Field | Type | Required | Description |
|---|---|---|---|
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| plan | PlanRef |  | The default plan. |

## 19.34 DefaultPlansRequest

| Field | Type | Required | Description |
|---|---|---|---|
| plans | array of Plan | yes | Default plans; at most one per benefit type. |

## 19.35 DisabilityOptionPlanRequest

| Field | Type | Required | Description |
|---|---|---|---|
| benefitTypeCode | string |  | Benefit type. at most 10 characters |
| offeringBenefitPlanCode | string |  | Plan ID. at most 24 characters |
| description | string |  | Description. at most 255 characters |
| shortDescription | string |  | Short label. at most 255 characters |
| isEmployeePaid | boolean |  | Paid by the employee. |
| isPrimaryPlan | boolean |  | The option’s primary plan. |
| isTaxFree | boolean |  | Benefits are tax free. |

## 19.36 DisabilityOptionRef

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| description | string |  | Option description. |

## 19.37 DisabilityOptionRequest

| Field | Type | Required | Description |
|---|---|---|---|
| description | string |  | Description. at most 255 characters |
| region | string |  | Region code, for example CA-N, or ALL. at most 10 characters |
| isStandalone | boolean |  | Offered on its own, without medical. |
| offeredGroupTypeCode | string |  | Client group type the option is offered to. at most 10 characters |
| displaySequence | integer |  | Position in lists. |

## 19.38 DisabilityOptionsRequest

| Field | Type | Required | Description |
|---|---|---|---|
| disabilityOptionIds | array of integer | yes | Disability options the bundle offers; the whole set. |

## 19.39 DisabilityOptionView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| description | string |  | Description. |
| region | string |  | Region code, for example CA-N, or ALL. |
| standalone | boolean |  | Offered on its own, without medical. |
| offeredGroupTypeCode | string |  | Client group type the option is offered to. |
| displaySequence | integer |  | Position in lists. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |
| plans | array of OptionPlan |  | Plans the option is made of. |

## 19.40 Flag

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| key | string |  | Key of the flag, config or audited record. |
| value | boolean |  | true or false. |
| description | string |  | Description. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.41 GoingAwayChange

| Field | Type | Required | Description |
|---|---|---|---|
| action | string (one of the values listed) | yes | END ends a continuing plan by hand; CONFIRM ends a going-away plan at activation; KEEP keeps it; RESET makes the decision pending again; REMOVE takes a plan ended by hand off the list. Values: END, CONFIRM, KEEP, RESET, REMOVE |
| reason | string |  | Required for END and KEEP. at most 1000 characters |

## 19.42 GoingAwayCounts

| Field | Type | Required | Description |
|---|---|---|---|
| total | integer |  | Going-away plans. |
| pending | integer |  | Undecided (blocks Phase 03). |
| confirmed | integer |  | Confirmed. |
| kept | integer |  | Kept. |

## 19.43 GoingAwayDetails

| Field | Type | Required | Description |
|---|---|---|---|
| source | string (one of the values listed) |  | MISSING_FROM_BPL: BPL no longer sends the plan; MANUAL: a user ended it. Values: MISSING_FROM_BPL, MANUAL |
| decision | string (one of the values listed) |  | PENDING, CONFIRMED or KEPT. Values: PENDING, CONFIRMED, KEPT |
| reason | string |  | Reason given by the user. |
| decidedBy | string |  | User who decided. |
| decidedAt | date-time |  | When it was decided. |
| endsOn | date (yyyy-MM-dd) |  | Date the plan ends when confirmed: the last day of the current plan year. |

## 19.44 GoingAwayEntry

| Field | Type | Required | Description |
|---|---|---|---|
| planCode | string |  | Plan ID. |
| source | string (one of the values listed) |  | MISSING_FROM_BPL or MANUAL. Values: MISSING_FROM_BPL, MANUAL |
| decision | string (one of the values listed) |  | PENDING, CONFIRMED or KEPT. Values: PENDING, CONFIRMED, KEPT |
| reason | string |  | Reason given by the user. |
| decidedBy | string |  | User who decided. |
| decidedAt | date-time |  | When. |

## 19.45 Issue

| Field | Type | Required | Description |
|---|---|---|---|
| id | string |  | Issue ID, used to resolve it. |
| code | string |  | Kind of issue, for example RETURNING_PLAN or CARRIER_CHANGED. |
| planCode | string |  | Plan the issue is about. |
| message | string |  | The issue in words. |

## 19.46 LiveOfferingTile

| Field | Type | Required | Description |
|---|---|---|---|
| exchange | string |  | Exchange code, for example TN-III. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |
| planYear | integer |  | Plan year. |
| status | string (one of the values listed) |  | LIVE, IN_SETUP or NOT_SET_UP. Values: LIVE, IN_SETUP, NOT_SET_UP |
| planYearStart | date (yyyy-MM-dd) |  | First day of the plan year. |
| planYearEnd | date (yyyy-MM-dd) |  | Last day of the plan year. |
| counts | Counts |  | Counts by kind. |
| activation | Activation |  | The setup that made the quarter live. |

## 19.47 LoadSummaryView

| Field | Type | Required | Description |
|---|---|---|---|
| pulledAt | date-time |  | When BPL was read. |
| counts | object |  | Plans by classification: NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY. |
| newBenefitTypes | array of string |  | Benefit types the load added. |
| unmappedBplCarriers | array of string |  | BPL carriers without an offering carrier. |
| plansWithoutCarrier | integer |  | New plans without an offering carrier. |
| issues | array of Issue |  | Problems found that need a person. |

## 19.48 MappingRequest

| Field | Type | Required | Description |
|---|---|---|---|
| mappedBenefitTypeCode | string |  | BSS benefit type to map to; null clears the mapping. at most 10 characters |

## 19.49 NaicsCodesRequest

| Field | Type | Required | Description |
|---|---|---|---|
| codes | array of string | yes | NAICS codes, 2 to 6 digits each; the whole set. |

## 19.50 NameRow

| Field | Type | Required | Description |
|---|---|---|---|
| name | string |  | Name. |
| effectiveDate | date (yyyy-MM-dd) |  | First day of the name. |
| endDate | date (yyyy-MM-dd) |  | Last day of the name. |

## 19.51 NewBenefitType

| Field | Type | Required | Description |
|---|---|---|---|
| code | string | yes | 2 to 10 capital letters or digits. Pattern [A-Z0-9]{2,10} |
| name | string |  | Name. at most 100 characters |
| displaySequence | integer |  | Position in lists. at least 0 |

## 19.52 NewPlanCounts

| Field | Type | Required | Description |
|---|---|---|---|
| total | integer |  | New plans. |
| withoutCarrier | integer |  | Of those, without an offering carrier (blocks Phase 03). |

## 19.53 NewPlanDetails

| Field | Type | Required | Description |
|---|---|---|---|
| category | string |  | Plan category, for example HMO or PPO. |
| widelyAvailable | boolean |  | The plan is offered to every client. |
| bundleExclusive | boolean |  | The plan is offered only through bundles. |
| associatedPlanCode | string |  | The dependent or HSA plan linked to this plan. |
| carrierSource | string (one of the values listed) |  | How the carrier was chosen: OTHER_QUARTER (same plan in another quarter), SINGLE_MAPPING (only carrier of the BPL carrier), AVAILABILITY_STATE (only one available in the plan’s state), UNRESOLVED (none yet) or MANUAL (set by a user). Values: OTHER_QUARTER, SINGLE_MAPPING, AVAILABILITY_STATE, UNRESOLVED, MANUAL |
| regions | array of PlanRegion |  | Regions where the plan is offered. |
| basePlan | BasePlanMapping |  | Base plan the new plan maps to. |

## 19.54 OfferedPlanView

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |
| name | string |  | Name. |
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| carrier | CarrierRef |  | Offering carrier (id and name). |
| situs | string |  | Two-letter state the plan is written in. |
| category | string |  | Plan category, for example HMO or PPO. |
| widelyAvailable | boolean |  | The plan is offered to every client. |
| bundleExclusive | boolean |  | The plan is offered only through bundles. |
| associatedPlanCode | string |  | The dependent or HSA plan linked to this plan. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| regions | array of PlanRegion |  | Regions where the plan is offered. |
| basePlan | BasePlanRef |  | Base plan. |

## 19.55 Offerings

| Field | Type | Required | Description |
|---|---|---|---|
| planYear | integer |  | Plan year. |
| availableYears | array of integer |  | Plan years that can be chosen. |
| defaultYear | integer |  | Plan year in effect today. |
| tiles | array of LiveOfferingTile |  | One per exchange and quarter. |

## 19.56 OptionPlan

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| plan | PlanRef |  | Plan (code and name). |
| description | string |  | Description. |
| shortDescription | string |  | Short label, for example LTD 60%. |
| employeePaid | boolean |  | Paid by the employee. |
| primaryPlan | boolean |  | The option’s primary plan. |
| taxFree | boolean |  | Benefits are tax free. |

## 19.57 Pageable

| Field | Type | Required | Description |
|---|---|---|---|
| page | integer |  | Page number, starting at 0. at least 0 |
| size | integer |  | Rows per page. at least 1 |
| sort | array of string |  | field,asc or field,desc. |

## 19.58 PageInfo

| Field | Type | Required | Description |
|---|---|---|---|
| number | integer |  | Page number, starting at 0. |
| size | integer |  | Rows per page. |
| totalElements | integer |  | Rows in all pages. |
| totalPages | integer |  | Number of pages. |

## 19.59 PhaseChange

| Field | Type | Required | Description |
|---|---|---|---|
| type | string (one of the values listed) |  | PHASE: a phase was completed; STATUS: the status changed. Values: PHASE, STATUS |
| from | string |  | Value before. |
| to | string |  | Value after. |
| reason | string |  | Reason given by the user. |
| actor | string |  | User ID of who acted. |
| actorRole | string |  | Role of who acted. |
| actedAt | date-time |  | When it happened. |

## 19.60 Plan

| Field | Type | Required | Description |
|---|---|---|---|
| benefitTypeCode | string |  | Benefit type of the default plan. at most 10 characters |
| offeringBenefitPlanCode | string |  | Plan ID of the default plan. at most 24 characters |

## 19.61 PlanMappingBulkChange

| Field | Type | Required | Description |
|---|---|---|---|
| planCodes | array of string |  | Plans the change applies to. |
| changes | PlanMappingChange | yes | The change: offeringCarrierId and/or baseMapping for new plans, or goingAway. |

## 19.62 PlanMappingChange

| Field | Type | Required | Description |
|---|---|---|---|
| offeringCarrierId | integer |  | New plan: offering carrier; must be mapped to the plan’s BPL carrier. |
| name | string |  | New plan: corrected name. at most 255 characters; Pattern (?s).*\S.* |
| planCategoryCode | string |  | New plan: plan category. at most 10 characters |
| widelyAvailable | boolean |  | New plan: offered to every client. |
| bundleExclusive | boolean |  | New plan: offered only through bundles. |
| associatedPlanCode | string |  | New plan: dependent or HSA plan; empty clears it. at most 24 characters |
| regions | array of PlanRegion |  | New plan: the whole set of regions. |
| baseMapping | BaseMappingChange |  | New plan: base plan. |
| newName | string |  | Continuing plan: name from the plan-year start date; empty or the current name removes the rename. at most 255 characters |
| goingAway | GoingAwayChange |  | Continuing plan: END. Going-away plan: CONFIRM, KEEP, RESET or REMOVE. |

## 19.63 PlanMappingCounts

| Field | Type | Required | Description |
|---|---|---|---|
| newPlans | NewPlanCounts |  | New plan counts. |
| continuingPlans | ContinuingPlanCounts |  | Continuing plan counts. |
| goingAway | GoingAwayCounts |  | Going-away counts. |

## 19.64 PlanMappingList

| Field | Type | Required | Description |
|---|---|---|---|
| content | array of PlanMappingRow |  | The rows of this page. |
| page | PageInfo |  | Paging information. |
| counts | PlanMappingCounts |  | Counts of every classification for the tiles; not narrowed by the filters. |

## 19.65 PlanMappingRow

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| name | string |  | Name. |
| classification | string (one of the values listed) |  | NEW (not in BSS), CONTINUING (same plan ID and name), RENAMED (same plan ID, new name from the plan-year start date) or GOING_AWAY (BPL no longer sends it, or a user ended it) [BR-05]. Values: NEW, CONTINUING, RENAMED, GOING_AWAY |
| benefitType | BenefitTypeRef |  | Benefit type (code and name). |
| situs | string |  | Two-letter state the plan is written in. |
| bplCarrier | string |  | BPL carrier (company) the plan or carrier belongs to. |
| carrier | CarrierRef |  | Offering carrier (id and name). |
| status | string (one of the values listed) |  | PENDING until the setup is activated, then ACTIVE [BR-06]. Values: ACTIVE, PENDING |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| newPlan | NewPlanDetails |  | Only for a NEW plan. |
| continuing | ContinuingDetails |  | Only for a CONTINUING or RENAMED plan. |
| goingAway | GoingAwayDetails |  | Only for a GOING_AWAY plan. |

## 19.66 PlanRef

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Plan ID. |
| name | string |  | Plan name. |

## 19.67 PlanRegion

| Field | Type | Required | Description |
|---|---|---|---|
| region | string |  | Region code, for example CA-N, or ALL. at most 10 characters |
| subRegion | string |  | Sub-region within the region. at most 10 characters |
| mandatory | boolean |  | The plan must be offered in this region. |

## 19.68 PlanView

| Field | Type | Required | Description |
|---|---|---|---|
| code | string |  | Code. |
| openEnrollmentQuarter | string |  | Quarter. |
| name | string |  | Name. |
| benefitTypeCode | string |  | Benefit type. |
| offeringCarrierId | integer |  | Offering carrier. |
| situs | string |  | Two-letter state the plan is written in. |
| planCategoryCode | string |  | Plan category. |
| widelyAvailable | boolean |  | The plan is offered to every client. |
| bundleExclusive | boolean |  | The plan is offered only through bundles. |
| associatedPlanCode | string |  | The dependent or HSA plan linked to this plan. |
| effectiveDate | date (yyyy-MM-dd) |  | First day the row is in effect. |
| endDate | date (yyyy-MM-dd) |  | Last day the row is in effect (9999-12-31 when open-ended). |
| setupRequestId | integer |  | Setup that created the plan. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, PENDING |
| classification | string (one of the values listed) |  | NEW, CONTINUING, CONTINUING_RENAMED or GOING_AWAY. Values: NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY |
| newName | string |  | Name from the plan-year start date. |
| bplCarrier | string |  | BPL carrier (company) the plan or carrier belongs to. |
| previousBplCarrier | string |  | BPL carrier at the last load, when it changed. |
| suggestionSource | string (one of the values listed) |  | How the carrier was chosen. Values: OTHER_QUARTER, SINGLE_MAPPING, AVAILABILITY_STATE, UNRESOLVED, MANUAL |
| carrier | CarrierRef |  | Offering carrier (id and name). |
| regions | array of PlanRegion |  | Regions where the plan is offered. |
| baseMapping | BaseMapping |  | Base plan. |
| nameHistory | array of NameRow |  | Every name with its dates. |

## 19.69 PlanYear

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| startDate | date (yyyy-MM-dd) |  | First day of the plan year. |
| endDate | date (yyyy-MM-dd) |  | Last day of the plan year. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.70 PlanYearRequest

| Field | Type | Required | Description |
|---|---|---|---|
| startDate | date (yyyy-MM-dd) | yes | First day of the plan year. |
| endDate | date (yyyy-MM-dd) | yes | Last day of the plan year. |

## 19.71 Preview

| Field | Type | Required | Description |
|---|---|---|---|
| counts | object |  | Counts by kind. |
| newPlans | array of PlanView |  | New plans. |
| continuingPlans | array of string |  | Plan IDs of continuing plans. |
| renamedPlans | array of RenamedPlan |  | Plans with a new name. |
| goingAwayPlans | array of GoingAwayEntry |  | Going-away entries with decision. |
| configurationChanges | array of AuditEntry |  | Configuration changed from the plan-year start date. |
| comparisons | array of CheckResult |  | Comparison results. |
| warnings | array of CheckResult |  | Warnings. |
| goingAwayShare | CheckResult |  | Share of going-away plans against the threshold. |
| validationReport | Report |  | Latest validation report. |

## 19.72 Primary

| Field | Type | Required | Description |
|---|---|---|---|
| carrierRuleId | integer |  | The primary carrier’s rule. |
| carrier | CarrierRef |  | Offering carrier (id and name). |

## 19.73 PrimaryCarriersRequest

| Field | Type | Required | Description |
|---|---|---|---|
| carrierRuleIds | array of integer | yes | The carrier rules (primary carriers) this rule is offered with; the whole set. |

## 19.74 Quarter

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| cohort | CohortRef |  | Cohort of the quarter. |
| ruleSet | RuleSetRef |  | Rule set the bundle uses in the quarter. |
| naicsCodes | array of string |  | NAICS codes for which this bundle is the default in the quarter. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.75 RenamedPlan

| Field | Type | Required | Description |
|---|---|---|---|
| planCode | string |  | Plan ID. |
| currentName | string |  | Name today. |
| newName | string |  | Name from the plan-year start date. |

## 19.76 Report

| Field | Type | Required | Description |
|---|---|---|---|
| stage | string |  | Stage the run covers. |
| runAt | date-time |  | When the checks ran. |
| checks | array of CheckResult |  | Result of each rule. |
| runId | integer |  | Stored run, when the report was stored. |
| blockingFailures | array of CheckResult |  | The checks that failed and block. |

## 19.77 RowResult

| Field | Type | Required | Description |
|---|---|---|---|
| line | integer |  | Line number in the file. |
| result | string (one of the values listed) |  | ACCEPTED, SKIPPED (no change) or REJECTED. Values: ACCEPTED, SKIPPED, REJECTED |
| reason | string |  | Why the line was rejected or skipped. |
| values | object |  | The values read from the line. |

## 19.78 Rule

| Field | Type | Required | Description |
|---|---|---|---|
| pk | integer |  | Numeric ID of this rule version. |
| ruleId | string |  | Rule ID, for example FND-02. |
| version | integer |  | Version number of the rule. |
| area | string |  | Area of the rule, for example PLANS or BUNDLES. |
| title | string |  | What the rule checks, in words. |
| fix | string |  | How to fix a failure. |
| severity | string (one of the values listed) |  | BLOCKING keeps the phase or approval closed; WARNING and INFO inform. Values: BLOCKING, WARNING, INFO |
| stages | array of string (one of the values listed) |  | Stages the rule runs in. Values: LOAD, P02, P03, P04, P05, P06, NIGHTLY |
| kind | string (one of the values listed) |  | SQL: rule written as a query; BUILT_IN: rule written in code. Values: SQL, BUILT_IN |
| sql | string |  | The rule’s SELECT statement; rows returned are failures. |
| owner | string |  | Team that owns the rule. |
| status | string (one of the values listed) |  | DRAFT: not yet used; APPROVED: runs; RETIRED: no longer runs. Values: DRAFT, APPROVED, RETIRED |
| createdBy | string |  | User who created it. |
| createdAt | date-time |  | When it was created. |
| approvedBy | string |  | User who approved it. |
| approvedAt | date-time |  | When it was approved. |

## 19.79 RuleChange

| Field | Type | Required | Description |
|---|---|---|---|
| area | string |  | Area of the rule, for example PLANS or BUNDLES. Pattern (?s).*\S.* |
| title | string |  | What the rule checks, in words. Pattern (?s).*\S.* |
| fix | string |  | How to fix a failure. |
| severity | string (one of the values listed) |  | BLOCKING keeps the phase or approval closed; WARNING and INFO inform. Values: BLOCKING, WARNING, INFO |
| stages | array of string (one of the values listed) |  | Stages the rule runs in. Values: LOAD, P02, P03, P04, P05, P06, NIGHTLY; at most 2147483647 items |
| sql | string |  | The rule’s SELECT statement; rows returned are failures. |
| owner | string |  | Team that owns the rule. |
| status | string (one of the values listed) |  | APPROVED or RETIRED; cannot be combined with definition fields. Values: DRAFT, APPROVED, RETIRED |

## 19.80 RuleEntryRequest

| Field | Type | Required | Description |
|---|---|---|---|
| kind | string (one of the values listed) |  | Required on create: FLAG or CONFIG. Values: FLAG, CONFIG |
| key | string |  | Flag or config key, for example REQUIRE_LTD; required on create. at most 255 characters |
| value | string |  | FLAG: "true" or "false"; CONFIG: any text. at most 255 characters |
| description | string |  | Description. at most 255 characters |

## 19.81 RuleEntryView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| kind | string (one of the values listed) |  | FLAG: a yes-or-no rule; CONFIG: a value. Values: FLAG, CONFIG |
| key | string |  | Key of the flag, config or audited record. |
| value | string |  | FLAG: "true" or "false"; CONFIG: any text. |
| description | string |  | Description. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.82 RuleInput

| Field | Type | Required | Description |
|---|---|---|---|
| ruleId | string |  | Rule ID, for example FND-02. at least 1 characters; Pattern [A-Z]{3}-\d{2} |
| area | string |  | Area of the rule, for example PLANS or BUNDLES. at least 1 characters |
| title | string |  | What the rule checks, in words. at least 1 characters |
| fix | string |  | How to fix a failure. |
| severity | string (one of the values listed) | yes | BLOCKING keeps the phase or approval closed; WARNING and INFO inform. Values: BLOCKING, WARNING, INFO |
| stages | array of string (one of the values listed) |  | Stages the rule runs in. Values: LOAD, P02, P03, P04, P05, P06, NIGHTLY |
| sql | string |  | The rule’s SELECT statement; rows returned are failures. |
| owner | string |  | Team that owns the rule. |

## 19.83 RuleSetRef

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| quarter | string |  | Quarter of the rule set’s cohort. |

## 19.84 RuleSetRequest

| Field | Type | Required | Description |
|---|---|---|---|
| cohortId | integer | yes | Cohort the rule set belongs to. |

## 19.85 RuleSetView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| cohort | CohortRef |  | Cohort (id and quarter). |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |
| flags | array of Flag |  | Yes-or-no rules. |
| configs | array of Config |  | Values. |

## 19.86 RuleTestRun

| Field | Type | Required | Description |
|---|---|---|---|
| setupId | integer | yes | The setup. |
| ruleId | string |  | A saved rule to run. Pattern [A-Z]{3}-\d{2} |
| draft | RuleInput |  | An unsaved rule to run. |

## 19.87 RuleView

| Field | Type | Required | Description |
|---|---|---|---|
| rule | Rule |  | The newest version. |
| liveVersion | integer |  | Version that runs today. |
| versions | array of Rule |  | Every version, newest first. |

## 19.88 RunDetail

| Field | Type | Required | Description |
|---|---|---|---|
| run | RunSummary |  | The run. |
| report | Report |  | Its results. |

## 19.89 RunRequest

| Field | Type | Required | Description |
|---|---|---|---|
| stage | string (one of the values listed) | yes | Stage whose rules run. Values: LOAD, P02, P03, P04, P05, P06, NIGHTLY |
| area | string |  | Only rules of this area; omit for all. |

## 19.90 RunSummary

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| setupId | integer |  | The setup. |
| trigger | string (one of the values listed) |  | What started the run. Values: LOAD, PHASE, MANUAL, FULL, ACTIVATION, NIGHTLY |
| stage | string (one of the values listed) |  | Stage the run covers. Values: LOAD, P02, P03, P04, P05, P06, NIGHTLY |
| area | string |  | Area of the rule, for example PLANS or BUNDLES. |
| startedBy | string |  | User or SYSTEM. |
| startedAt | date-time |  | When the run started. |
| outcome | string |  | PASS, WARN or FAIL. |
| blockingFailures | integer |  | Blocking rules that failed. |
| warnings | integer |  | Rules that warned. |
| passed | integer |  | Rules that passed. |

## 19.91 SetupView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| exchange | string |  | Exchange code, for example TN-III. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |
| planYear | integer |  | Plan year. |
| planYearStart | date (yyyy-MM-dd) |  | The plan-year start date. |
| planYearEnd | date (yyyy-MM-dd) |  | Last day of the plan year. |
| status | string (one of the values listed) |  | PENDING, IN_PROGRESS (loading), MAPPING (Phases 02–03), CONFIGURING (Phase 04), AWAITING_APPROVAL, ACTIVATING, COMPLETED, RETURNED, FAILED or CANCELLED. Values: PENDING, IN_PROGRESS, MAPPING, CONFIGURING, AWAITING_APPROVAL, ACTIVATING, COMPLETED, RETURNED, FAILED, CANCELLED |
| currentPhase | string (one of the values listed) |  | Phase the setup is in: P01 to P06. Values: P01, P02, P03, P04, P05, P06 |
| createdBy | string |  | User who created it. |
| createdAt | date-time |  | When it was created. |
| bplPulledAt | date-time |  | When BPL data was read. |
| approvedBy | string |  | User who approved it. |
| approvedAt | date-time |  | When it was approved. |
| activatedAt | date-time |  | When the setup’s plans became active. |
| completedAt | date-time |  | When reconciliation was stored. |
| returnedToPhase | string (one of the values listed) |  | Phase a reviewer returned it to. Values: P01, P02, P03, P04, P05, P06 |
| returnReason | string |  | Why it was returned. |
| failureCause | string |  | Why the load or activation failed. |

## 19.92 SupplementRequest

| Field | Type | Required | Description |
|---|---|---|---|
| type | string (one of the values listed) |  | Required on create: EXCESS or VOLUNTARY. Values: EXCESS, VOLUNTARY |
| offeringRuleSetId | integer |  | Rule set the supplement belongs to; required on create. |
| code | string |  | EXCESS only: option code. at most 20 characters |
| benefitTypeCode | string |  | VOLUNTARY only: benefit type. at most 10 characters |
| description | string |  | Description. at most 255 characters |
| displayOrder | integer |  | VOLUNTARY only: position in lists; required on create. |

## 19.93 SupplementView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| type | string (one of the values listed) |  | EXCESS: an excess option; VOLUNTARY: a voluntary plan type. Values: EXCESS, VOLUNTARY |
| ruleSet | RuleSetRef |  | Rule set (id and quarter). |
| code | string |  | EXCESS only: option code, for example XS-LIFE-1X. |
| benefitType | BenefitTypeRef |  | VOLUNTARY only: benefit type of the voluntary plans. |
| description | string |  | Description. |
| displayOrder | integer |  | VOLUNTARY only: position in lists. |
| effectiveFrom | date (yyyy-MM-dd) |  | First day the row is in effect. |
| effectiveTo | date (yyyy-MM-dd) |  | Last day the row is in effect; absent when open-ended. |
| status | string (one of the values listed) |  | ACTIVE: in effect today; FUTURE: starts later; EXPIRED: already ended. Values: ACTIVE, FUTURE, EXPIRED |

## 19.94 TransitionRequest

| Field | Type | Required | Description |
|---|---|---|---|
| event | string (one of the values listed) | yes | Workflow event to apply. Values: COMPLETE_PHASE, APPROVE, RETURN, RETRY, CANCEL, RE_PULL, RESOLVE_ISSUE |
| phase | string (one of the values listed) |  | For COMPLETE_PHASE: the phase to complete. Values: P01, P02, P03, P04, P05, P06 |
| targetPhase | string (one of the values listed) |  | Phase to return to. Values: P01, P02, P03, P04, P05, P06 |
| reason | string |  | For RETURN, CANCEL and RESOLVE_ISSUE. at most 1000 characters |
| issueId | string |  | Load-summary issue to resolve. at most 100 characters |

## 19.95 UploadResult

| Field | Type | Required | Description |
|---|---|---|---|
| fileName | string |  | Name of the uploaded file. |
| accepted | integer |  | Lines saved. |
| skipped | integer |  | Lines with no change. |
| rejected | integer |  | Lines refused, with a reason each. |
| rows | array of RowResult |  | The records behind the result. |

## 19.96 WindowRequest

| Field | Type | Required | Description |
|---|---|---|---|
| exchange | string |  | Exchange code, for example TN-III. at least 1 characters |
| quarter | string |  | Open-enrollment quarter, for example Q1. at least 1 characters |
| planYear | integer | yes | Plan year. |
| openDate | date (yyyy-MM-dd) | yes | First day the window is open. |
| closeDate | date (yyyy-MM-dd) | yes | Last day the window is open. |

## 19.97 WindowView

| Field | Type | Required | Description |
|---|---|---|---|
| id | integer |  | Numeric ID of the row. |
| exchange | string |  | Exchange code, for example TN-III. |
| quarter | string |  | Open-enrollment quarter, for example Q1. |
| planYear | integer |  | Plan year. |
| openDate | date (yyyy-MM-dd) |  | First day the window is open. |
| closeDate | date (yyyy-MM-dd) |  | Last day the window is open. |
| state | string (one of the values listed) |  | OPENS_LATER, OPEN or CLOSED, from the dates against today. Values: OPENS_LATER, OPEN, CLOSED |

# 20. Planned and known gaps

What the design describes but the service does not offer yet, so that no reader relies on it:

- Comparison lines (year over year and with the most recent quarter) have no endpoint yet; the preview and the validation rules report comparison results.

- Some comparison checks are not built yet and report NOT_RUN in validation results: the year-over-year comparison of bundles, bundle plans and NAICS defaults [CMP-03], the check that every year-over-year difference is explained [CMP-05], and the check that the comparison after activation equals the approved one [REC-06]. The vendor plan mapping comparison [CMP-06] reports NOT_RUN because vendor plan mapping is not in the setup schema, and the plan-to-employee comparison [CMP-07] until the PeopleSoft read facade is connected.

- The results of a validation run cannot be downloaded as CSV yet; a run and its offending rows are returned as JSON [FR-41].

- No notifications are sent when a setup awaits approval, is returned, fails or is completed; users see the status on the setup list and the setup page [FR-39].

- Filters by state, region and bundle on the plans endpoint (date form), for the BSS transactional service, are planned [OI-35].

- Optimistic concurrency with ETag and If-Match headers is planned; today a stale change to a Phase 04 row is refused with 409 stale-update.

- The preview report still lists new plans in an older shape (PlanView) than the plan mapping list (PlanMappingRow).

- The Technical Design Document lists every planned item with what it adds and what happens until then (TDD 19.4).

# 21. Change history

| Version | Changes |
|---|---|
| v1.8 · 2026.12.06 | Change history moved here from the version line; IDs written as tags; validation text matches the build (full validation runs when Phase 04 is completed); section 20 adds notifications, the CSV download of validation results and the vendor plan mapping comparison, as TDD 19.4 does. |
| v1.7 · 2026.12.06 | Open items of the TDD renumbered: OI-35 transactional service inputs, OI-37 telling consumers about activation; the PRD keeps OI-30 to OI-32. |
| v1.6 · 2026.12.06 | CSV imports accept files up to 10 MB; a larger file gets 400 upload-rejected. |
| v1.5 · 2026.12.05 | A setup no longer returns attemptNo: the phase history shows each retry [D-40]. Check results of stored runs include expected and actual. |
| v1.4 · 2026.12.05 | In line with the TDD review: section 20 lists what is planned, as TDD 19.4 does. |
| v1.3 · 2026.12.05 | No event bus: downstream services read active plans with asOf and are sent no event when a setup is activated [D-38]. Example paths updated. |
| v1.2 · 2026.12.04 | Supplements, rule set entries, plans and reports are each one resource with a type [D-37]. |
| v1.1 | Plan mapping is one resource [D-36]. |
| v1.0 | Every endpoint of api-bs-hw-bss-datasetup as built, generated from the running service. |
