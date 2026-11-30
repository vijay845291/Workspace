# Work order WO-06: Implement the consolidated API contract

| Field | Value |
|---|---|
| Agent | backend-engineer |
| Skill | build-backend (refactor + feature), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 28-Nov-2026 |

## Goal
The backend serves exactly the contract in `docs/api/openapi.yaml`: 42 operations on 29 paths. The user approved it on 28-Nov-2026 with every recommendation of "API design.md" section 9 (C-1 to C-7) and the section 6 changes to the target map, recorded as D-26. Behaviour stays the same apart from the listed contract differences B1–B14. **Old endpoints are removed in this release.** The UI moves to the new API right after this order, in WO-07. Until then the running UI on port 4200 will show errors; that is expected.

## Inputs
| Key | Path |
|---|---|
| Contract | `docs/api/openapi.yaml` (the target, authoritative) |
| Review document | `docs/api/API design.md`: section 4 (every old → new operation), 5 (special endpoints), 7 (behaviour differences B1–B14), 8 (UI map, FR and role checks), 9 (choices C-1 to C-7, all "recommended") |
| Old API | `docs/api/openapi-current.yaml` |
| Requirements | `docs/text/BSS Data Setup - PRD.md` (FR-46, AC-56; roles section 4) |
| Code | `apps/api-bs-hw-bss-datasetup` (base package `com.trinet.hw.bss.datasetup`) |

## Scope
- Implement every path, parameter, `include` list, scope rule, schema, `x-roles` and error response in the contract. Unknown `include` or filter values return 400.
- `POST /v1/setup-requests/{id}/transitions` replaces the workflow verb endpoints. Keep the guards, error codes (409 / 422 / 423) and audit entries; APPROVE answers 202 as the contract says.
- Quarter scope (`exchange` + `quarter` + `planYear`) on `/v1/plans`, `/v1/offering-carriers` and the generic configuration tables. Return 404 unless the quarter is LIVE.
- `GET /v1/offerings?planYear=` for the tiles, with `availableYears` and `defaultYear`.
- **Reuse the WO-04 live-offering logic** already in the working tree (status rules, set-based counts, `LiveOfferingDao`/`Repository`, `Exchanges` order). Remove its `/v1/live-offering/...` controller and endpoints.
- `GET /v1/config-resources?{scope}&counts=true` returns the catalog with record counts in one call. This replaces the UI's 17 calls.
- `POST /v1/uploads?target=` for both CSV uploads.
- Remove every old endpoint that the contract merges or replaces. No duplicates may remain.
- Swagger stays: `/swagger-ui/index.html` and `/v3/api-docs` must reflect the new contract.

## Constraints
- **Layering** (D-24, coding standards A1/A2): controller → service interface → `*ServiceImpl` → DAO interface → `*DaoImpl` → repository. All SQL in repositories. No N+1: every `include` is loaded set-based. DTOs are records. `@Transactional` on services only.
- **Lean code:** Lombok, no boilerplate and no pass-through layers. Merge controllers where the contract merges resources.
- **Tests:** keep `ArchitectureTest` (all rules) and `Phase01LoadTest` passing. Update the test calls to the new paths. Add a test for one transition and one quarter-scope read if cheap.
- **Machine:**
  - Windows, 4 GB RAM. Build offline with small heaps:
    `MAVEN_OPTS="-Xmx256m -XX:TieredStopAtLevel=1" ./mvnw -o verify "-DargLine=-Xmx320m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k"`
  - Port 8080 runs the current build (PID 27504) and holds `target/*.jar`, so add `-Dspring-boot.repackage.skip=true`. Do not stop or restart 8080; the tech lead does that afterwards.
  - Smoke-test on port 8082 with a scratch H2 database under the scratchpad, then stop that copy.
- Do not change the schema, the seed, the UI or any Word document. Do not commit.

## Done when
- [ ] Every operation in `openapi.yaml` is served. The springdoc output (`/v3/api-docs` on 8082) matches the contract's paths and verbs: 42 operations, no extras.
- [ ] No old path from `openapi-current.yaml` that the contract removes still answers (404).
- [ ] Smoke test on 8082:
  - the tiles for 2026;
  - plans with `include=regions,baseMapping`;
  - a configuration table in the quarter scope;
  - `counts=true`;
  - one transition, COMPLETE_PHASE with failing checks giving 422;
  - one upload;
  - one 400 for an unknown include;
  - one 403 for a role that is not allowed.
- [ ] `mvnw -o verify -Dspring-boot.repackage.skip=true` passes (ArchUnit, tests, Spotless).
- [ ] `check-standards` on the changed code shows no MUST violations.
- [ ] The handover lists every controller and service changed, the operations count, any place the code differs from the contract and why, and the old-to-new map of the paths the UI must change (for WO-07).

## Handover

**Done:** The backend now serves exactly `docs/api/openapi.yaml`: 42 operations on 29 paths. springdoc on 8082 matches it with none missing and no extras. Every old endpoint the contract removes is gone. The WO-04 live-offering logic is reused; its `/v1/live-offering` controller is removed. `mvnw -o verify` passes (Spotless, 17 ArchUnit rules, 6 tests).

**Outputs** (all under `apps/api-bs-hw-bss-datasetup/src/main/java/com/trinet/hw/bss/datasetup/`):

- **Controllers.** 11 remain, and their operation counts add up to 42.
  - New: `PlanController` (3), `OfferingController` (1).
  - Rewritten: `SetupRequestController` (8: CRUD, transitions, reports, going-away), `CarrierController` (7, including bpl-carriers), `ConfigResourceController` (7, including the catalog), `RuleController` (5), `UploadController` (1).
  - Path or constraint changes only: `BenefitTypeController` (3, PATCH now on `/{code}`), `ValidationController` (3, `limit` 1 to 500).
  - Unchanged: `RenewalWindowController` (3), `AuditController` (1).
  - Deleted: `WorkflowController`, `PlanMappingController`, `SetupPlanController`, `ActivePlanController`, `LiveOfferingController`, `ConfigResourceCatalogController`.
- **Services changed** (interface and impl):
  - `SetupRequestService`: `get` with includes, and `transition`, which checks the event's permission and fields and then calls the state machine.
  - `WorkflowService`: `cancel` returns the setup; `validationReport` and `reconciliationReport` added; the preview's `newPlans` use the Plan shape.
  - `PlanQueryService`: one list for the setup, live-quarter and consumer scopes, with set-based includes.
  - `PlanMappingService`: `change` (fields, regions, baseMapping, newName) and `bulkChange`.
  - `LiveOfferingService`: `offerings(planYear)` and the shared `requireLive`.
  - `CarrierService`: a scoped list, and one carrier with includes.
  - `ConfigResourceService`: quarter scope, unknown column filter gives 400, catalog with `counts`.
  - `UploadService`: one `upload(target, …)`.
  - `RuleService`: `get` with versions, one `change` (definition or status), `test(RuleTestRun)`.
- **New model and util types:**
  - `model/DataScope` (sealed scope type), `model/Include` (include lists), `util/Includes` (parses `include=`; an unknown value gives 400 with the allowed ones).
  - `model/WorkflowEvent` (event, permission and fields), `model/UploadTarget`, `model/PlanStatus`.
- **DTOs:**
  - New: `TransitionRequest`, `PlanView`, `PlanFilter`, `PlanBulkChange`, `Offerings`, `RuleChange`, `RuleTestRun`.
  - Changed: `SetupView`, `CarrierView`, `PlanChange`, `ResourceView`, `RuleView`, `BaseMapping` (`offeringPlanCode` hidden), `Preview`.
  - Deleted: `ReturnRequest`, `ReasonRequest`, `ResolveIssueRequest`, `AssignCarrier`, `NewName`, `SetupPlanView`, `LivePlan`, `LiveCarrier`, `LiveOfferingYears`.
- **DAOs and repositories:**
  - `PlanDao`/`PlanRepository`: paged active plans with the name in effect on the date, regions, name history.
  - `CarrierDao`/`CarrierRepository`: names on a date, plans per carrier, name history, references.
  - `ConfigResourceDao`/`ConfigResourceRepository`: one select with filters; row counts of all 17 tables in one UNION ALL statement.
  - `LiveOfferingDao`/`LiveOfferingRepository`: trimmed to plan years and counts.
- **Security:** `security/Actor` gains `hasPermission` and `requirePermission`, for permissions that depend on the request body (workflow event, rule status).
- **Errors:** `exception/GlobalExceptionHandler` and a new `ErrorCode.METHOD_NOT_ALLOWED` (see "Fix outside the contract").
- **Tests:** `src/test/.../Phase01LoadTest.java` uses the new paths. It now also tests:
  - transitions: 403, 400, reason-required, 409 and 422;
  - the quarter scope for plans, carriers and configuration;
  - `counts=true`;
  - an unknown include or filter (400);
  - the service-account scope (200 or 403);
  - removed paths (404 or 405).

**How to check:**

- **Build:** in `apps/api-bs-hw-bss-datasetup`, run `MAVEN_OPTS="-Xmx256m -XX:TieredStopAtLevel=1" ./mvnw -o verify -Dspring-boot.repackage.skip=true "-DargLine=-Xmx320m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k"`. It gives BUILD SUCCESS with 23 tests.
- **Smoke test** on 8082 with a scratch H2 database (that copy is now stopped):
  - The 2026 tiles show TN-III Q1 LIVE with plans 8, carriers 5, bundles 2, rules 5; the other quarters are NOT_SET_UP.
  - Plans of TN-III Q1 2026 with `include=regions,baseMapping`: 8 plans, each with regions and a base mapping.
  - `/v1/bundle-plans` in the quarter scope returns 6 rows. The filter `bundle=17` gives 400; quarter Q2 gives 404.
  - `counts=true` returns `rowCount` for all 17 tables and `uploadTarget` on bundle-plans; without a scope it gives 400.
  - Setup created after an ADMIN window and loaded. COMPLETE_PHASE P02 gives **422** `exit-checks-failed` [FND-02]. After an offering carrier is created for HighMark it gives 200, MAPPING / P03.
  - APPROVE while MAPPING gives 409. CANCEL without a reason gives `reason-required`.
  - Upload `target=carrier-availability`: 1 row accepted, 1 skipped, 1 rejected. `target=foo` gives 400.
  - `include=foo` gives **400**: "allowed: carrier, regions, baseMapping, nameHistory".
  - VIEWER or BUSINESS sending an Admin event gives **403**. SERVICE gets 403 in the live-quarter scope and 200 in the consumer scope.
  - Plan PATCH works with fields plus baseMapping, and with `newName` (nameHistory shows the dated rows). Mixed newName and new-plan fields give 400.
  - Bulk PATCH works, including 400 `carrier-not-allowed`. Going-away decide works, including `reason-required`.
- **Removed paths:** 31 of the 36 removed old operations give 404. Five give 405 because the same path still exists with other methods: `GET /offering-carriers/{id}/availability`, `GET /setup-requests/{id}/going-away`, `POST /bundle-plans/upload`, `POST /validation-rules/test`, `PUT /validation-rules/{ruleId}`.
- **Swagger:** `/swagger-ui/index.html` answers 200; `/v3/api-docs` lists the same 42 operations as the contract.
- **check-standards:** no MUST violations in the changed code.
  - Greps for field `@Autowired`, `@Value`, `System.out`, `Date`, TODO, Optional parameters or fields, `@Transactional` outside service/impl, repositories used outside dao/impl, and JDBC in services all came back clean.
  - The two catch blocks predate this order and rethrow as `ApiException`.
  - ArchUnit passes.

**Patterns and complexity:**

- **State machine:** `WorkflowEvent` holds each event's permission and fields, and one exhaustive switch in `SetupRequestServiceImpl.transition` sends the event on to `WorkflowService`.
- **Typed parameters:** the sealed `DataScope` type replaces the scope parameter combinations; the `Include` enums with `Includes.parse` replace include strings.
- **Layering:** the DAO and repository layers are kept.
- **No N+1:** each include is one query per page, never one per plan. Includes are looked up through `HashMap`s and `EnumSet`s.
- **Catalog counts:** one statement for all 17 tables.
- **Paging:** the setup scope keeps today's single read of the setup's plans (about 850 at most), then filters, sorts and pages in memory. The other scopes page in SQL (LIMIT and OFFSET).

**Where the code differs from the contract, and why:**

- **D1.** 405 rather than 404 for the five removed operations whose path survives with other methods. HTTP requires 405 here.
- **D2.** Approval of a rule by the draft's author gives 403 `approver-is-creator`, as today; the contract text says `forbidden`. Both are 403. I kept today's code, since the order says today's error codes are kept.
- **D3.** Plan `sort` accepts only `code` and `name`; any other property gives 400. The contract does not list the sortable fields.
- **D4.** In the setup scope, `name` is the plan row's current name and `newName` is the rename that starts on the plan-year start date. This matches B3 and `RenamedPlan`.
- **D5.** A carrier's `name` with a scope or `asOf` is the name in effect on that date. Unscoped with no `asOf`, it is the carrier's latest name, as today, so the UI list keeps working. Availability uses `asOf`, default today.
- **D6.** `GET /v1/offerings` with no plan year, when no cohort plan year exists at all, returns the current year's tiles (all NOT_SET_UP). The contract does not cover this case.
- **D7.** `status=PENDING` outside the setup scope gives 400, because those scopes read only active plans; the contract states only the default. For a service account it gives 403.
- **D8.** Without `counts=true`, the catalog does not check that a quarter scope is LIVE, because the scope does not change the result.

**Fix outside the contract (please note):** an unmatched path or a wrong method used to answer 401, even with valid headers. Missing required parameters or file parts did the same rather than giving 400. This predates this order. The cause is that the container's error dispatch does not run the header filter. `GlobalExceptionHandler` now answers all of these as RFC 7807 problems:

- 404 `not-found`;
- 405 `method-not-allowed`, with an `Allow` header (a new code, not in TDD 8.5);
- 400 `validation-failed`.

**Old to new map for WO-07 (UI)** (all paths are under `/api-bs-hw-bss-datasetup`):

| Old | New |
|---|---|
| `GET /v1/setup-requests/{id}` (body always had loadSummary and goingAwayPlans) | `GET /v1/setup-requests/{id}?include=loadSummary,goingAway` (B1) |
| `GET /v1/setup-requests/{id}/going-away` | `GET /v1/setup-requests/{id}?include=goingAway` |
| `GET /v1/setup-requests/{id}/phase-history` | `GET /v1/setup-requests/{id}?include=phaseHistory` |
| `POST .../phases/{phase}/complete` | `POST .../transitions` `{event:COMPLETE_PHASE, phase}` |
| `POST .../approve` | `POST .../transitions` `{event:APPROVE}` (202) |
| `POST .../return` `{phase, reason}` | `POST .../transitions` `{event:RETURN, targetPhase, reason}` |
| `POST .../retry` and `.../re-pull` | `POST .../transitions` `{event:RETRY}` and `{event:RE_PULL}` |
| `POST .../cancel` `{reason}` (returned CancelReport) | `POST .../transitions` `{event:CANCEL, reason}`, which returns the setup; the report is at `GET .../reports/cancel` (B5) |
| `POST .../issues/resolve` `{code, planCode, reason}` | `POST .../transitions` `{event:RESOLVE_ISSUE, issueId, reason}`, where `issueId` is `loadSummary.issues[].id` (B12) |
| `GET .../checks?phase=` | `GET .../reports/checks?phase=` |
| `GET .../preview` | `GET .../reports/preview` (`newPlans` items are the Plan shape: `code`, `openEnrollmentQuarter`, `status`) |
| `GET .../validation-report`, `.../reconciliation-report`, `.../cancel-report` | `GET .../reports/validation`, `/reconciliation`, `/cancel` |
| `GET /v1/setup-requests/{id}/plans?classification&unresolved&page&size` | `GET /v1/plans?setupRequestId=&classification=&unresolved=&page=&size=`; field `planCode` is now `code`, and `renamedTo` is now `newName` (B3) |
| `GET /v1/setup-requests/{id}/base-mappings` | `GET /v1/plans?setupRequestId=&classification=NEW&include=baseMapping&size=1000` |
| `PATCH /v1/setup-requests/{id}/plans/{planCode}` | `PATCH /v1/plans/{code}?setupRequestId=` (same fields; returns the Plan) |
| `PUT .../plans/{planCode}/new-name` `{name}` | `PATCH /v1/plans/{code}?setupRequestId=` `{newName}` (returns the Plan, B4) |
| `PATCH .../base-mappings/{planCode}` | `PATCH /v1/plans/{code}?setupRequestId=` `{baseMapping:{...}}` |
| `POST .../plans/assign-carrier` `{planCodes, offeringCarrierId}` | `PATCH /v1/plans?setupRequestId=` `{planCodes, changes:{offeringCarrierId}}` |
| `GET /v1/active-plans?quarter&asOf` (plain array) | `GET /v1/plans?quarter=&asOf=&status=ACTIVE` (paged, size up to 1000, B8) |
| `GET /v1/offering-carriers?bplCarrier` (with `names`) | `GET /v1/offering-carriers?bplCarrier=&include=nameHistory` (field `nameHistory`, B2) |
| `GET /v1/offering-carriers/{id}/availability?asOf` | `GET /v1/offering-carriers/{id}?include=availability&asOf=` (rows in `availability`) |
| `POST /v1/offering-carriers/availability/upload?setupRequestId` | `POST /v1/uploads?target=carrier-availability&setupRequestId=` |
| `POST /v1/bundle-plans/upload?setupRequestId` | `POST /v1/uploads?target=bundle-plans&setupRequestId=` |
| `PATCH /v1/benefit-types/{code}/mapping` | `PATCH /v1/benefit-types/{code}?setupRequestId=` (same body) |
| `GET /v1/config-resources` plus 17 per-table count calls | `GET /v1/config-resources?setupRequestId=&counts=true` (`rowCount`, `uploadTarget`, B13) |
| `GET /v1/{resource}` with any other query parameter | Now 400 (B9); send only `setupRequestId`, `asOf` and the catalog's column JSON names |
| `GET /v1/validation-rules` items `{rule, liveVersion}` | Same, plus `versions` when included (B10) |
| `GET /v1/validation-rules/{ruleId}/versions` | `GET /v1/validation-rules/{ruleId}?include=versions` (in `.versions`) |
| `PUT /v1/validation-rules/{ruleId}` (full definition) | `PATCH /v1/validation-rules/{ruleId}` with only the changed fields (B11) |
| `POST .../{ruleId}/approve` and `.../retire` | `PATCH /v1/validation-rules/{ruleId}` with `{status:APPROVED}` or `{status:RETIRED}` |
| `POST .../{ruleId}/test-run?setupRequestId` | `POST /v1/validation-rules/test-runs` `{setupRequestId, ruleId}` |
| `POST /v1/validation-rules/test?setupRequestId` (body RuleInput) | `POST /v1/validation-rules/test-runs` `{setupRequestId, draft:{...}}` |
| `GET /v1/live-offering/years` and `GET /v1/live-offering?planYear` | `GET /v1/offerings?planYear=` (`availableYears`, `defaultYear`, `tiles`, B14) |
| `GET /v1/live-offering/{ex}/{q}/{y}/plans` | `GET /v1/plans?exchange=&quarter=&planYear=&include=carrier,regions,baseMapping&search=` (the carrier name is in `carrier.name`, the base plan in `baseMapping.basePlanCode`, B6) |
| `GET /v1/live-offering/{ex}/{q}/{y}/carriers` | `GET /v1/offering-carriers?exchange=&quarter=&planYear=&include=planCount` (`id` replaces `carrierId`, B7) |
| `GET /v1/live-offering/{ex}/{q}/{y}/config/{path}` | `GET /v1/{path}?exchange=&quarter=&planYear=` |

Unchanged for the UI: renewal windows; the setup list and create; going-away POST, PATCH and DELETE (same URLs); bpl-carriers; validation runs; benefit types GET and POST; offering-carrier POST and PATCH; availability POST and DELETE; configuration POST, PATCH, DELETE and end; the audit log.

**Assumptions:**

- **A1.** D3 to D8 are low-risk and easy to change. If one is wrong, it affects one response detail only.
- **A2.** No downstream product calls `/v1/active-plans` yet (the condition of C-6). If one does, it breaks until it moves to `GET /v1/plans?quarter=&status=ACTIVE` and reads page by page.

**Questions:**

- [Nice to know] Should `method-not-allowed` (405) go into the TDD 8.5 error catalogue?
- [Nice to know] Should the contract text for approval of a rule by its author say `approver-is-creator`, matching the code?

**Next:**

- WO-07 (frontend engineer): move the UI to the new API using the map above.
- The tech lead then restarts 8080 on the new build. During this order, 8080 (PID 27504) did not answer a read-only request within two minutes; it was not touched otherwise.
