# Work order WO-05: Consolidated API contract (contract first)

| Field | Value |
|---|---|
| Agent | solution-architect |
| Skill | write-tdd (API part) |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 28-Nov-2026 |

## Goal
Redesign the backend API so that it is **resource-oriented and reuses endpoints**. Today there are about 60 operations, many of them one small read per screen. Target: about 30, behaviour unchanged. The user reviews this contract **before any code changes** (decided 28-Nov-2026). Write the contract only; do not change code or Word documents.

## Decisions already made by the user
- **Workflow state changes** go through one endpoint: `POST /v1/setup-requests/{id}/transitions` with `{ event, phase?, reason?, targetPhase?, issueId? }`. Events: COMPLETE_PHASE, APPROVE, RETURN, RETRY, CANCEL, RE_PULL, RESOLVE_ISSUE. The guards and error codes of today's endpoints are kept: 409 for a transition the state does not allow, 422 for failed checks, 423 when the setup is locked.
- **Contract first:** this work order produces the contract; implementation follows only after the user approves it.

## Principles to apply (from the tech lead's proposal, agreed with the user)
1. **One collection endpoint per resource.** A path names a business thing, never a screen.
2. **Variations through parameters:**
   - scope: `setupRequestId`, or `exchange` + `quarter` + `planYear`;
   - date: `asOf`;
   - filters;
   - related data: `include=`, a fixed and documented list per resource.
3. **Field changes are PATCH on the resource,** including bulk PATCH where the UI does bulk work.
4. **A new endpoint is justified only when** it is a different resource, needs different access rules, has a different consistency or performance profile (upload, long-running), or its response would be mostly fields the existing resource does not have. Write the reason next to every endpoint that is not a plain collection or item.
5. **Guard rails:**
   - unknown `include` or filter values give 400;
   - every include is loaded set-based (no N+1);
   - one response shape per resource everywhere.

## Target map (starting point; improve it where you see a better design, and explain why)
| Today | Proposed |
|---|---|
| `/active-plans`, `/setup-requests/{id}/plans`, `/live-offering/.../plans`, `GET /setup-requests/{id}/base-mappings` | `GET /v1/plans` (scope, `asOf`, `status=ACTIVE\|PENDING`, `classification`, `search`, paging, `include=regions,baseMapping,nameHistory`) |
| `PATCH /plans/{code}`, `PUT /plans/{code}/new-name`, `PATCH /base-mappings/{code}`, `POST /plans/assign-carrier` | `PATCH /v1/plans/{code}?setupRequestId=` (new name and base mapping are fields) + `PATCH /v1/plans` (bulk carrier assignment) |
| `/offering-carriers` (+ `/{id}`), `/live-offering/.../carriers`, `GET .../availability` | `GET /v1/carriers` (scope, `include=availability,planCount,nameHistory`) and `GET /v1/carriers/{id}`; create and rename stay as POST / PATCH; availability rows: decide whether they become a configuration table or stay a sub-collection |
| `/setup-requests/{id}/checks`, `/phase-history`, `/preview`, `GET /going-away` | `GET /v1/setup-requests/{id}?include=checks,phaseHistory,preview,goingAway` |
| `/validation-report`, `/reconciliation-report`, `/cancel-report` | `GET /v1/setup-requests/{id}/reports/{kind}` |
| `/approve`, `/return`, `/retry`, `/cancel`, `/re-pull`, `/phases/{p}/complete`, `/issues/resolve` | `POST /v1/setup-requests/{id}/transitions` |
| Going-away POST / PATCH / DELETE | keep as a sub-collection, or fold into PATCH on the setup; recommend one |
| Rules: `/{id}/versions`, `/{id}/approve`, `/{id}/retire`, `/{id}/test-run`, `/test` | `GET ?include=versions`; `PATCH {status}` for approve and retire (second-admin rule kept); one `POST /v1/validation-rules/test-runs` |
| Configuration `/v1/{table}`, which needs a setup; counts cost 17 calls | keep the generic `/v1/{table}`, allow the quarter scope as well as `setupRequestId`; `GET /v1/config-resources?{scope}&counts=true` returns the catalog with counts |
| `/live-offering/years`, `/live-offering?planYear=`, `/live-offering/.../plans/carriers/config` (in the working copy, not released) | `GET /v1/offerings?planYear=` returns the tiles and `availableYears` / `defaultYear`; plans, carriers and configuration reuse the endpoints above with the quarter scope (only LIVE quarters; 404 otherwise) |
| `/bundle-plans/upload`, `/offering-carriers/availability/upload` | `POST /v1/{table}/upload` for tables that allow CSV |
| Unchanged | renewal windows, benefit types, BPL carriers (`/v1/setup-requests/{id}/bpl-carriers` or `/v1/bpl-carriers?setupRequestId=`, your call), validation runs, audit log |

## Inputs
| Key | Path |
|---|---|
| Current API (generated from the running code) | `docs/api/openapi.yaml` (springdoc output of the current working copy, including the unreleased live-offering endpoints) |
| Live service | `http://localhost:8080/api-bs-hw-bss-datasetup/v3/api-docs` and `/swagger-ui/index.html` (new build, started 28-Nov-2026) |
| Code | `apps/api-bs-hw-bss-datasetup/src/main/java/com/trinet/hw/bss/datasetup/controller` and `dto` (read only) |
| UI calls | `apps/ui-hw-bss-datasetup/src/app/core/api/*.api.ts` (every call the UI makes must map to the new contract) |
| Requirements | `docs/text/BSS Data Setup - PRD.md` (FR-01–FR-46, roles section 4), `docs/text/BSS Data Setup - Technical Design Document (TDD).md` (8.1, 8.2, 8.5 errors) |

## Expected outputs
1. Rename the current file to `docs/api/openapi-current.yaml` (the "before").
2. **`docs/api/openapi.yaml`**: the new contract in OpenAPI 3.1. It includes:
   - every path, parameter, include list, request and response schema;
   - the roles per operation (as `x-roles`);
   - the RFC 7807 error responses;
   - the transitions event schema.

   Lint it with `npx -y @redocly/cli@latest lint docs/api/openapi.yaml`.
3. **`docs/api/API design.md`**, for the user's review, in plain wording:
   - the principles;
   - the full before → after table, covering every current operation, each marked kept, merged into X, or removed;
   - the count before and after;
   - every new or special endpoint with its reason;
   - three or four example requests and responses (plans with includes, the tiles, one transition, a configuration table in the quarter scope);
   - the open choices, each with a recommendation.
4. In the handover, the list of TDD 8.2 rows to replace, so the tech lead can apply them as tracked changes after approval.

## Done when
- [ ] Every operation in `openapi-current.yaml` appears in the before → after table.
- [ ] Every UI call in `core/api/*.api.ts` maps to an operation in the new contract.
- [ ] Every PRD FR that has an API today is still covered; roles match PRD section 4.
- [ ] The Redocly lint passes with no errors.
- [ ] No code and no Word file changed.

## Handover
Done:              Consolidated, resource-oriented API contract (OpenAPI 3.1) and a review document. 67 operations on 54 paths become 42 operations on 29 paths, with the same behaviour (small contract differences are listed B1-B14). Contract only: no Java, Angular or Word file changed.
Outputs:
- docs/api/openapi-current.yaml - the "before": springdoc output of the running build. It matched the live /v3/api-docs on 28-Nov-2026 except for the server URL.
- docs/api/openapi.yaml - the new contract. It has every path, parameter, include list, scope rule, request and response schema, x-permission/x-roles, the RFC 7807 responses and the TransitionRequest schema (with conditional required fields per event).
- docs/api/API design.md - the review document: principles, the contract at a glance, before and after for all 67 operations, the reasons for the special endpoints, changes to the target map, behaviour differences, the UI call map, FR and role checks, 4 examples, open choices C-1 to C-7 and findings F1 to F7.
How to check:      npx -y @redocly/cli@latest lint docs/api/openapi.yaml  ->  valid, 0 errors, 0 warnings (checked).
                   "API design.md" section 4 (all 67 operations), 8.1 (all 56 UI methods), 8.2 (FRs) and 8.3 (roles against PRD section 4).
Not done:          No implementation; it waits for approval. TDD 8.2 is not edited; the replacement rows are below. I did not add comparison lines or a CSV export of results; they have no code today (F1).
Assumptions:
- A1: Plan codes are unique across quarters (PRD BR-13), so /v1/plans/{code} needs no quarter in the path. If wrong, the PATCH path needs the quarter.
- A2: No downstream product calls /v1/active-plans yet, so it can merge into GET /v1/plans. If wrong, take C-6 option (b).
- A3: The UI ignores the responses of rename, cancel and bulk assignment; it reloads instead (checked in the facades). The response types change (B4, B5).
- A4: When the TDD and the code disagree on a path, upload limit or verb (F3 to F5), the contract follows the code's behaviour.
Questions:
- [Assumption] Does any downstream product already call GET /v1/active-plans? - assumed no (A2) - decides C-6.
- [Nice to know] Should the configuration list in the setup scope filter to the setup's cohort? Today it does not (F6). - kept as today - affects the screens' column filters only.
Decisions needed:
- C-1 Load summary and going-away list on the setup: include (recommended) / always in the body.
- C-2 RESOLVE_ISSUE issue id: server-given "<code>:<planCode>" as issueId (recommended) / issueCode + planCode / numeric issue rows.
- C-3 Going-away writes: sub-collection (recommended) / PATCH on setup / field on PATCH plan.
- C-4 End a configuration row: keep POST /{id}/end (recommended) / fold into DELETE.
- C-5 Carrier availability: sub-collection plus include (recommended) / generic configuration table.
- C-6 Consumer active plans: inside GET /v1/plans (recommended if A2 holds) / keep a separate /active-plans.
- C-7 Go below 42 operations: stop at 42 (recommended) / apply C-3c, C-4b and C-5b to reach 36.
  Also approve, as a whole, the changes to the target map ("API design.md" section 6): offering-carriers path kept, checks and preview under reports, POST /v1/uploads, the consumer scope on plans, PUT merged into PATCH for rules.

TDD 8.2 rows to replace after approval (tracked changes):
- Header paragraph: "OpenAPI 3.0" -> "OpenAPI 3.1". Add the conventions: scope = setupRequestId or exchange + quarter + planYear (LIVE only, else 404), asOf, include= with fixed lists, unknown include or filter = 400, roles in x-roles.
- Rows 1 and 2: keep.
- Rows 3, 8 and 9: replace with one row. "/setup-requests/{id}/transitions | POST | Workflow events COMPLETE_PHASE, APPROVE, RETURN, RETRY, CANCEL, RE_PULL, RESOLVE_ISSUE | Guards per 8.1.2; permission per event (14.4); 409 invalid transition, 422 failed checks, 423 locked; APPROVE answers 202".
- Rows 4, 7 and 10: replace with "/setup-requests/{id}/reports/{kind} (validation, reconciliation, cancel, preview, checks?phase=) | GET | Reports | checks and preview may run the rule engine; 404 until a stored report exists".
- Row 2 (note): add "GET /setup-requests/{id}?include=loadSummary,goingAway,phaseHistory".
- Rows 5 and 14: replace with "/plans (scope, status, classification, unresolved, search, include=carrier,regions,baseMapping,nameHistory), PATCH /plans (bulk carrier), PATCH /plans/{code}?setupRequestId= (fields, regions, newName, baseMapping) | GET, PATCH | Plans | Carrier must map to the plan's BPL carrier; key fields read only".
- Row 6: "/setup-requests/{id}/going-away, /going-away/{code} | POST, PATCH, DELETE | Going-away decisions (read via include=goingAway) | Reason required for KEPT and MANUAL".
- Row 11: "/benefit-types, /benefit-types/{code} | GET, POST, PATCH | ...". The mapping becomes a field.
- Row 12: "/offering-carriers (scope, include=nameHistory,planCount), /offering-carriers/{id} (include=nameHistory,availability), /offering-carriers/{id}/availability(/{availabilityId}) | GET, POST, PATCH, DELETE | ...". Uploads go to the new uploads row.
- Row 13: "/setup-requests/{id}/bpl-carriers" (matches the code).
- Row 15: add the quarter scope; add "/config-resources?{scope}&counts=true"; uploads go to the new uploads row.
- New row: "/uploads?target=bundle-plans|carrier-availability | POST (multipart) | CSV uploads | 400 upload-rejected; JSON or text/csv results".
- Row 17: replace with "/plans?quarter=&asOf=&status=ACTIVE (consumer scope; service accounts limited to it)", or keep it if C-6 (b) is chosen.
- Rows 18, 19 and 20: keep. Rows 19 (CSV) and 20 are still not implemented (F1).
- Row 21: "/validation-rules, /validation-rules/{ruleId}?include=versions, PATCH /validation-rules/{ruleId} (definition or status APPROVED/RETIRED), POST /validation-rules/test-runs | GET, POST, PATCH | Rule library | Admin; approver is not the author".
- Rows 22 and 23: replace with "/offerings?planYear= | GET | Tiles plus availableYears and defaultYear".
- Rows 24, 25 and 26: replace with "/plans, /offering-carriers, /{resource} with exchange + quarter + planYear | GET | Live plans, carriers and configuration | 404 unless LIVE (BR-06)".
- Also update: TDD 8.4 examples ("Complete a phase", "List the setup's plans", "Approve") to the new paths, and the "Endpoints" column of TDD 14.4.
Next:              1. The user reviews "API design.md" and decides C-1 to C-7. 2. The tech lead applies the TDD 8.2, 8.4 and 14.4 rows as tracked changes and regenerates docs/text. 3. The backend-engineer implements the contract, keeping the old endpoints until the UI has switched (one release). 4. The ui-engineer moves core/api/*.api.ts to the new operations (map in "API design.md" 8.1).
