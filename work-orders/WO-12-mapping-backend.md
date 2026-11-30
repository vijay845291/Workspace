# Work order WO-12: Backend for the Phase 02 and 03 redesign (slices B1 to B5)

| Field | Value |
|---|---|
| Agent | backend-engineer |
| Skill | build-backend (feature), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 29-Nov-2026 |

## Goal
Implement contract v1.1 (`docs/api/openapi.yaml`, 44 operations) and the rule library changes in `docs/design/Benefit types, carriers and plan mapping.md`: sections 5 (API changes and backend behaviour), 6 (exit checks), 7 (slice plan) and 9 (rule library). The decisions are D-27 and D-28 in `decisions.md`.

## Slices, in order
- **B1. Bulk going away:**
  - `PATCH /v1/setup-requests/{id}/going-away` (decideGoingAwayPlans): one request for many plans, all or nothing; PENDING resets a decision; a reason is required for KEPT.
  - `POST …/going-away` takes `planCodes[]`.
  - Confirmed plans end on the last day of the current plan year (D-27, unchanged rule).
- **B2. Exit checks and rule library:**
  - Completing Phase 03 re-runs FND-01 to FND-06 (DD-4).
  - PLN-03 is rewritten per design 9.1, with the new engine parameter `:other_q` in `SqlGuard.PARAMETERS` and `ValidationServiceImpl.context()`.
  - FND-07 phases follow the design.
  - Plain wording replaces the "on S" shorthand in every rule title and description (design 9.2, about 22 places).
  - The checks report (A5) is documented and served as the contract says.
  - **W-1, decided (option a), getting these changes into existing databases:**
    - update `rules.yml`, so fresh databases get the new versions;
    - write a re-runnable script, `tools/apply-rule-changes.ps1` or `.sh`, that applies the changed rules to a running server through the rule library API: a new version from one Admin user, then approval by a **second, different** Admin user (FR-42);
    - try it on a scratch copy. The tech lead runs it on 8080.
- **B3. Bulk base plans (DD-10 b):**
  - `POST /v1/uploads?target=base-mappings` takes CSV columns `plan_code`, `base_plan_code` and `base_plan_description`. It applies to the setup's new plans only, matches plan codes ignoring case and outer spaces, and returns per-row ACCEPTED, SKIPPED or REJECTED with a reason. It is audited.
  - `PATCH /v1/plans` bulk accepts `changes.baseMapping { basePlanCode, basePlanDescription }`, all or nothing.
- **B4. Benefit type and carrier:**
  - Benefit type create as a mapping target (DD-2): code and name required, `setupRequestId` required, audited.
  - `DELETE /v1/offering-carriers/{id}` (DD-9): allowed only while nothing refers to the carrier on any date; otherwise 409 `carrier-in-use` with `Problem.references`.
- **B5. Carrier change warning (DD-5 a):**
  - The load records issue `CARRIER_CHANGED` when a continuing plan's BPL carrier differs from its offering carrier's BPL carrier.
  - BPL-05 reports it.
  - Plans expose `previousBplCarrier`, worked out when read, as design assumption A1 says.
  - Also fix the BPL-05 message, so it lists only the attributes that actually changed (today it prints "situs IL→IL").
  - No row ending yet: that is DD-5 b, which needs a data-model review first.

## Constraints
- Layering (D-24): controller → service → DAO → repository; SQL only in repositories (validation-engine exception).
- No N+1; bulk writes are batched; DTOs are records. Lombok and lean code.
- Do not change the schema. If one of the slices truly needs a table change, stop and report it.
- The existing tests and ArchUnit pass. Update `Phase01LoadTest` where contracts changed, and add one test each for the bulk going-away PATCH and the base-mapping CSV if cheap.
- **Machine:**
  - Windows, 4 GB RAM.
  - Build offline with small heaps and `-Dspring-boot.repackage.skip=true`: 8080 (PID 17440) runs the user's setup #1 and holds the jar. Do not stop it.
  - Make GET requests only on 8080.
  - Smoke-test on 8082 with a fresh scratch H2 folder. The demo seed loads TN-III Q1 2026, with 1,039 plans. Create a window and a Q1 2027 setup there; the load uses the 2027 mock BPL. Then exercise every slice and stop the copy.
- Do not change the UI or Word files. Do not commit.

## Done when
- [ ] B1 to B5 are implemented, and the springdoc output on 8082 matches `openapi.yaml`: 44 operations, no extras.
- [ ] Smoke test on 8082:
  - bulk Confirm of 50 going-away plans in one request, plus Keep with a reason, plus the reason-required error;
  - Phase 03 completion is refused while FND rules fail;
  - PLN-03 with `:other_q` passes the guard;
  - the CSV upload with accepted, skipped and rejected rows;
  - bulk base PATCH;
  - create a benefit type and map to it;
  - delete an unused carrier (204) and a used one (409 `carrier-in-use`);
  - CARRIER_CHANGED on the 10 scenario plans.
- [ ] The rule-change script works on 8082, with two Admins and the new versions in effect.
- [ ] `mvnw -o verify -Dspring-boot.repackage.skip=true` passes; check-standards shows no MUST violations.
- [ ] The handover lists the changes, the exact command for the tech lead to run the rule script on 8080, and the API notes for the UI engineer (WO-13).

## Handover

**Urgent, read first: the user's server on 8080 (PID 17440) stopped answering during this work, and my build caused it.**
- **What happened.** I built with the agreed command (`mvnw -o verify -Dspring-boot.repackage.skip=true`). That skip turns off only the Spring Boot repackage step. The plain `jar:jar` step still ran and wrote over `target/api-bs-hw-bss-datasetup-0.1.0-SNAPSHOT.jar` at 13:28, while 8080 was running from that jar.
- **What you see now.** Every request to 8080 hangs. `target/app.log` shows `NoClassDefFoundError: ch/qos/logback/classic/spi/ThrowableProxy` from 13:35 onwards.
- **Data.** The H2 database `target/localdb` is not touched, so setup #1 is safe.
- **What I did and did not do.** I did not stop PID 17440, because the rules say not to. I made no request to it other than the health checks and GETs. After I found the cause, my last build used `test spotless:check` instead of `verify`, so it did not write the jar again.
- **Recovery (tech lead, and the user must agree first).** Step 1 below.
- **Fix for the future.** Build with `./mvnw -o test spotless:check …` while 8080 is running from `target/`, or run 8080 from a copy of the jar. Please also update the build note in future work orders.

```
Done:   B1 to B5 built as decided in contract v1.1 and design sections 5, 6 and 9:
        - bulk going-away PATCH and POST with a list of plans;
        - Phase 03 also runs the Phase 02 rules; PLN-03 uses :other_q; plain wording in place of "S";
        - base-mappings CSV upload and baseMapping in the bulk plan PATCH;
        - stricter benefit-type create and offering-carrier DELETE;
        - CARRIER_CHANGED issue, BPL-05 reports it, and plans carry previousBplCarrier.
        Rule-change script written and tried on 8082. Build, ArchUnit, Spotless and the 6 Phase01LoadTest
        tests (with the new bulk going-away and base CSV steps) pass. springdoc on 8082 = 44 operations,
        none extra and none missing.

Outputs:
  Backend (apps/api-bs-hw-bss-datasetup/src/main/java/com/trinet/hw/bss/datasetup/):
  - controller/SetupRequestController.java - new PATCH /{id}/going-away (decideGoingAwayPlans); POST takes GoingAwayCreate
  - controller/PlanController.java - unchanged; PlanBulkChange now takes baseMapping
  - controller/CarrierController.java - new DELETE /v1/offering-carriers/{id}?setupRequestId=
  - controller/BenefitTypeController.java - setupRequestId now required on POST
  - dto/GoingAwayCreate, GoingAwayBulkDecision, BaseMappingBulkChange, BasePlanUpdate, RowOutcome (new); PlanBulkChange,
    DecisionRequest, NewBenefitType (code ^[A-Z0-9]{2,10}$, name required, displaySequence >= 0), PlanView (+previousBplCarrier),
    ExistingPlan (+offeringCarrierId); ManualGoingAway removed
  - service/PlanMappingService + impl/PlanMappingServiceImpl - bulk decide (PENDING resets), bulk add, bulk base plans,
    uploadBasePlans (row rules); all or nothing; set-based reads; batched writes and audit
  - service/support/UploadHandler (Strategy) + BundlePlanUploadHandler, CarrierAvailabilityUploadHandler,
    BaseMappingUploadHandler; service/impl/UploadServiceImpl now picks the handler from an EnumMap
  - model/UploadTarget - BASE_MAPPINGS("base-mappings", "offering_base_benefit_plan_mapping")
  - service/support/CarrierChanges - the single BR-15 comparison used by the load and by the plan list
  - service/impl/LoadServiceImpl - CARRIER_CHANGED issues (also in LOAD_ISSUES); the ATTRIBUTE_CHANGED message lists only the attributes that changed
  - service/impl/PlanQueryServiceImpl - previousBplCarrier for each page (one carrier query)
  - service/CarrierService + impl - removeCarrier (409 carrier-in-use with references; carrier and names deleted; audited DELETE)
  - service/impl/BenefitTypeServiceImpl - Phase 02 edit rule always applied
  - model/Stage - P03 runs the P02 and P03 rules (DD-4)
  - service/support/SqlGuard, service/impl/ValidationServiceImpl - parameter :other_q
  - service/support/BuiltInRules - BPL-05 = ATTRIBUTE_CHANGED and CARRIER_CHANGED; each row has plan_code, code, issue
  - service/AuditService.recordAll, dao/AuditLogDao.appendAll, repository/AuditLogRepository.insertAll - batched audit (new); model/AuditChange (new)
  - dao/PlanDao.updateBasePlans (batch); dao/CarrierDao.references, delete, bplCarriersOf (+ repositories)
  - exception/ErrorCode - CARRIER_IN_USE (409 carrier-in-use)
  - repository/CarrierRepository.nameTaken - now compares trimmed stored names (see A4)
  Other files:
  - src/main/resources/validation/rules.yml - header comment, BPL-05, PLN-03, plain wording (FND-05, NAM-01, REG-01,
    BAS-01, COH-02, RUL-01, RUL-02, RUL-04, BUN-02, NAI-01, DIS-03, DAT-03, REC-02, REC-03); no stand-alone "S" remains
  - src/test/java/.../Phase01LoadTest.java - completes Phase 02, then tests bulk going-away and the base-mappings CSV and bulk PATCH
  - tools/apply-rule-changes.sh - re-runnable rule-library update (W-1 a); bash with embedded `python -I`, no extra packages
  - Smoke evidence: C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\wo12\
    (smoke1.sh/.out, smoke2.sh/.out, data\, apidocs.json, build*.log)

How to check:
  Build without touching a running jar:
    cd apps/api-bs-hw-bss-datasetup; MAVEN_OPTS="-Xmx256m -XX:TieredStopAtLevel=1" ./mvnw -o test spotless:check \
      "-DargLine=-Xmx320m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k"
    Result: 23 tests, BUILD SUCCESS.

  Smoke test on 8082 (fresh scratch H2; window 29 Nov 2026 to 31 Jan 2027; Q1 2027 setup; the copy is now stopped).
  Output in smoke1.out and smoke2.out:
  - Load: NEW 124, CONTINUING 949, RENAMED 40, GOING_AWAY 50. CARRIER_CHANGED on exactly the 10 scenario plans
    (EM-1008, EM-1018, EM-1029, EM-1030, EM-1057, GD-1002, GD-1006, GD-1008, GD-1031, GD-1041), with the message
    "BPL carrier changed from EyeMed to VSP; the plan keeps its offering carrier (BR-15)". ATTRIBUTE_CHANGED now lists
    only the attributes that changed ("situs CO→WA", "category HMO→POS").
  - previousBplCarrier: set on exactly those 10 of 1,163 plans (EyeMed→VSP, Guardian→MetLife).
  - B4, benefit type:
    - create without setupRequestId: 400;
    - code "vi": 400;
    - VISP: 201; a second VISP: 409 duplicate;
    - VIS2 mapped to VISP: VS-1082 to VS-1085 now have type VISP.
  - B4, carrier delete:
    - unused "aetna": 204, then 404;
    - Kaiser California: 409 carrier-in-use with references {offering_benefit_plan 58, offering_base_benefit_plan_mapping 58,
      offering_carrier_availability 5, carrier_rule 1, bundle_plan 84};
    - without setupRequestId: 400.
  - Phase 02 completion: 422 FND-02; after creating Oscar Health, 200 and the setup moves to P03.
  - checks?phase=P03 (1.6 s):
    - lists FND-01 to FND-07 together with the P03 rules;
    - PLN-03 runs (PASS) with the new title;
    - BPL-05 WARN with 20 rows, ATTRIBUTE_CHANGED and CARRIER_CHANGED;
    - no title has a stand-alone "S".
  - B1, going away:
    - KEPT without a reason: 400 reason-required;
    - an unknown code: 404 with plans [NO-0001];
    - CONFIRMED for all 50 in one request: 200 in 236 ms;
    - KEPT for 2 with a reason: 200;
    - item PATCH to PENDING: reason and decidedBy cleared;
    - POST 3 continuing plans: 3 MANUAL entries, all CONFIRMED;
    - a duplicate: 409 with plans [AE-1001];
    - a new plan: 400 with plans [AE-1102];
    - one audit entry per plan.
  - B3, bulk base PATCH:
    - AE-1102 and AE-1103: both changed, and the offering plan description stays;
    - with a continuing plan: 400 with plans [AE-1001], and AE-1104 is unchanged;
    - an unknown plan: 404 with plans;
    - empty changes: 400.
  - B3, CSV (8 rows): 3 accepted (including " BS-1056 " and "bs-1057", and a quoted description with a comma), 1 skipped
    ("No change"), 4 rejected (not a plan of this setup; not a new plan; already on line 2; base_plan_code is empty).
    Uploading the same file again: 0 accepted, 4 skipped, 4 rejected. `Accept: text/csv` returns the CSV. A missing column: 400 upload-rejected.
  - Phase 03 completion while an FND rule fails: 422 with BAS-01 (7), FND-04 (1) and PLN-01 (7). FND-04 was set up with the
    carriers "Zeta Test " and "zeta test", which also exposed the bug fixed in A4.
  - Rule script on 8082:
    - PLN-03, BPL-05 and FND-05 were first put back to their old definitions;
    - the dry run listed the 3 changes;
    - the run wrote each one as admin-a and admin-b approved it, so PLN-03 with :other_q passed the SQL guard;
    - a REG-01 draft with other content was reported and left alone (exit 1);
    - a matching draft was approved on the next run;
    - the third run said "up to date" for all 16 rules (exit 0);
    - the same author and approver is refused.
    The live PLN-03 is version 3 (created by admin-a, approved by admin-b) and runs (PASS).

  Tech lead: rule changes on 8080, in order. The user must agree to step 1, which restarts the live server.
    1. Stop PID 17440 (already broken, see the top). Then, in apps/api-bs-hw-bss-datasetup, with JAVA_HOME from project.yml:
         MAVEN_OPTS="-Xmx256m" ./mvnw -o -q package -DskipTests
         ./mvnw -q -o spring-boot:run -Dspring-boot.run.profiles=local      (port 8080; data in target/localdb is kept)
       The new code must be running first: the old SqlGuard refuses :other_q, and the old engine has no :other_q value.
    2. From the workspace root C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS, check first, then apply:
         bash tools/apply-rule-changes.sh --dry-run
         bash tools/apply-rule-changes.sh --author <admin-user-1> --approver <admin-user-2>
       Default base is http://localhost:8080/api-bs-hw-bss-datasetup; the defaults are --author rule-admin-1 --approver rule-admin-2.
       Expected on setup #1: 16 rules get a new version, each approved by the second Admin. A second run reports
       "already up to date" for every rule. Exit code 1 means a rule needs attention (a draft with other content, or a refusal).
       My dry run against 8080 could not finish because 8080 was not answering.

Not done:
  - The springdoc output and contract check were done on 8082 only. 8080 still runs the old code and is not answering.
  - Not smoke-tested on 8082, because they were made after the copy was stopped (the build and tests pass):
    the trimmed carrier-name check (A4) and the wording of the carrier-in-use detail ("58 offering_benefit_plan, …").

Assumptions:
  A1  Bulk PATCH /v1/plans with baseMapping returns the plans with baseMapping included (the contract only says "the changed plans").
      Impact if wrong: small; the UI can ignore the field.
  A2  POST going-away keeps the reason trimmed. CONFIRMED keeps a reason when one is sent; PENDING clears it.
  A3  previousBplCarrier is set only for CONTINUING and CONTINUING_RENAMED plans that have an offering carrier. A manual
      going-away plan has classification GOING_AWAY, so it does not show it.
  A4  An offering-carrier name now counts as taken when it equals an existing name, ignoring case and outer spaces (the same
      rule as FND-04). Before, "Zeta Test " and "zeta test" could both be created and then blocked FND-04.
      This is a small bug fix outside the slices.
  A5  The bulk-PATCH validation error for empty `changes` has the key `changes.offeringCarrierIdOrBaseMapping`.

Questions:
  [Assumption] Setup #1 on 8080 will not get CARRIER_CHANGED issues in its stored load summary.
    - Why: the issues are written at load. A RE_PULL with the same mock BPL file stops early, because the SHA-256 is
      unchanged (LoadServiceImpl.doRePull).
    - What still works: previousBplCarrier (the Carrier changed tile and column) is worked out when read, so it appears at once.
    - What is missing: BPL-05 in the Phase 03 panel will list only ATTRIBUTE_CHANGED for setup #1.
    - Impact: only setups loaded before WO-12; a new setup gets the issues.

Decisions needed:
  - How setup #1 gets the carrier-change warning in BPL-05.
    - Options:
      (a) accept it as it is (the tile still shows the 10 plans);
      (b) BPL-05 works out CARRIER_CHANGED on read through CarrierChanges, instead of reading the stored issue;
      (c) allow a forced re-pull.
    - Recommendation: (b). It is small, and the rule then always matches the plan list. The design says "the load records
      the issue", so this needs the solution-architect's agreement.

API notes for the UI engineer (WO-13):
  - PATCH /v1/setup-requests/{id}/going-away
    - Body { planCodes[], decision: CONFIRMED|KEPT|PENDING, reason? }. Answers 200 with the whole list.
    - Errors: 400 reason-required (KEPT without a reason); 404 with `plans` (codes not in the list).
    - PENDING clears reason, decidedBy and decidedAt (those fields are then missing from the JSON).
    - The item PATCH .../going-away/{code} now accepts PENDING too.
  - POST /v1/setup-requests/{id}/going-away
    - Body { planCodes[], reason }; the old { planCode } is gone. Answers 201 with the whole list.
    - Errors: 400 validation-failed with `plans` (new plan, or not an active open-ended plan); 409 duplicate with `plans`.
  - PATCH /v1/plans?setupRequestId=
    - Body { planCodes, changes: { offeringCarrierId?, baseMapping?: { basePlanCode, basePlanDescription } } }; at least one is required.
    - Errors: 404 with `plans` for codes not in the setup; 400 with `plans` for plans that are not new.
    - With baseMapping, the response includes baseMapping.
  - POST /v1/uploads?target=base-mappings&setupRequestId=
    - Multipart `file` (.csv) with the header plan_code, base_plan_code, base_plan_description.
    - Response: UploadResult with accepted, skipped, rejected and rows[{ line, result, reason, values }].
    - `Accept: text/csv` returns the results as a file. Needs Phase 03 to be editable.
  - POST /v1/benefit-types?setupRequestId= (now required)
    - code ^[A-Z0-9]{2,10}$, name required, displaySequence optional (>= 0).
    - Errors: 409 duplicate; 423 while locked; 409 phase-out-of-order before Phase 02.
  - DELETE /v1/offering-carriers/{id}?setupRequestId=
    - 204 when removed.
    - 409 carrier-in-use, with `references` { table: count }, for example
      { offering_benefit_plan, offering_base_benefit_plan_mapping, offering_carrier_availability, carrier_rule, bundle_plan }.
  - Plan JSON has `previousBplCarrier` (setup scope) only when set. Treat a missing value as null.
  - GET .../reports/checks?phase=P03 also returns FND-01 to FND-07.
    - BPL-05 is a P03 warning now; its rows have `planCode`, `code` (ATTRIBUTE_CHANGED or CARRIER_CHANGED) and `issue`.
    - Rule titles are in plain wording (the blocker panel shows `description`).
  - Problem `plans` is present on every all-or-nothing refusal listed above.

Next:
  - Tech lead: with the user's agreement, restart 8080 on the new build (step 1), then run the rule script (step 2).
  - ui-engineer: WO-13 (U2 to U6).
  - solution-architect: the BPL-05 decision above.
```
