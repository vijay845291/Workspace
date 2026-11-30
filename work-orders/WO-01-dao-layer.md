# Work order WO-01: Add the DAO layer to the backend

| Field | Value |
|---|---|
| Agent | backend-engineer |
| Skill | build-backend (refactor), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 27-Nov-2026 |

## Goal
The backend follows the call chain **controller → service interface → `*ServiceImpl` → DAO interface → `*DaoImpl` → repository**, as described in TDD section 15.3 and coding standards A1/A2. Behaviour, URLs and JSON shapes stay exactly the same.

## Scope
- In:
  - add `dao/` (interfaces, one per aggregate) and `dao/impl/` (`*DaoImpl`);
  - move every repository call out of `service/impl` and `service/support` into DAOs;
  - services call only DAO interfaces, other service interfaces and clients;
  - extend `ArchitectureTest` so the build enforces the full chain;
  - fix anything else the extended `check-standards` reports as a MUST.
- Out:
  - changes to API contracts, database schema (Liquibase), data model, rules.yml content, mock BPL fixtures or the UI;
  - the documented exception: the validation engine (`ValidationServiceImpl`, `BuiltInRules`) and the config catalog validators may keep running rule SQL themselves (coding standards A2). If they also use ordinary repositories, route those calls through DAOs.

## Inputs
| Key | Path | Notes |
|---|---|---|
| `tdd` | `docs/text/BSS Data Setup - Technical Design Document (TDD).md` §15.3 | generated from the Word file; read only |
| standards | `coding-standards.md` | P10–P12, A1, A2, J4, section 10 checklist |
| `backend` | `apps/api-bs-hw-bss-datasetup` | base package `com.trinet.hw.bss.datasetup` |
| `run` | `project.yml > run` | JAVA_HOME and run command |

## Constraints
- Lombok and modern Java, no boilerplate; DAOs are real (combine repositories, own the effective-dating writes, mapping) — not pass-through copies of every repository method. Group by aggregate (e.g. plans, carriers, setup requests, validation runs), not one DAO per repository by reflex.
- `@Transactional` stays on service methods only.
- No unit/integration tests beyond the existing ones (`project.yml > testing`); keep `ArchitectureTest` and `Phase01LoadTest` passing.
- Do not commit; this folder sits inside a git repo at the user's home folder.

## Expected outputs
- `dao/*.java`, `dao/impl/*DaoImpl.java`; updated services; extended `ArchitectureTest`.

## Done when
- [ ] No class in `service` (including `service/impl`, `service/support`) or `controller` imports a `repository` class, `JdbcTemplate`, `NamedParameterJdbcTemplate` or `EntityManager` (except the stated validation-engine exception).
- [ ] Repositories are used only from `dao.impl`.
- [ ] `ArchitectureTest` has rules for the chain and they pass.
- [ ] `./mvnw verify` succeeds (offline `-o`), with Spotless.
- [ ] The app starts on 8080 (local profile) and these answer as before: `GET /api-bs-hw-bss-datasetup/v1/setup-requests`, a setup detail and its plans, `GET .../v1/benefit-types`, `GET .../v1/carriers`, `GET .../v1/validation/rules` (or the equivalents in the controllers), plus one 400 error case.
- [ ] Handover lists every DAO, which repositories it wraps, patterns used, and anything left.

## Handover
Done:              Added the DAO layer: 9 DAO interfaces plus `*DaoImpl`, one per aggregate. Every service, scheduler and controller now follows controller → service interface → `*ServiceImpl` → DAO interface → `*DaoImpl` → repository, and 17 ArchUnit rules enforce the chain. `./mvnw -o verify` passes: 22 tests and Spotless. URLs and JSON shapes are unchanged (compared against the old build).
Outputs:
  (all paths under apps/api-bs-hw-bss-datasetup/src/main/java/com/trinet/hw/bss/datasetup/ unless stated)
  dao/SetupRequestDao + dao/impl/SetupRequestDaoImpl - setups, cohort reference data, activation inputs (FR-29). Uses SetupRequestRepository, CohortRepository, ActivationInputRepository
  dao/RenewalWindowDao + impl - renewal windows. Uses RenewalWindowRepository
  dao/PlanDao + impl - plans, names, regions, base mapping. Owns the effective dating: creates a new plan's regions and base mapping only when none is in effect on the start date, ending them the day before the next version; updates the name row or inserts it; copies the name on activation. Uses PlanRepository
  dao/CarrierDao + impl - carriers with dated name history (create with its first name row; renameFrom ends the names in effect the day before and starts the new one), BPL mapping lookups (single and batched), availability. Uses CarrierRepository
  dao/BenefitTypeDao + impl - benefit types; addMissing works out the missing types against a HashSet. Uses BenefitTypeRepository
  dao/ConfigResourceDao + impl - Phase 04 rows; owns the dating: create from the start date, newVersion (end the day before, then insert), endBefore. Uses ConfigResourceRepository
  dao/RuleDao + impl - rule library versions. Uses RuleRepository
  dao/ValidationRunDao + impl - stored runs; computes the totals and the FAIL/WARN/PASS outcome, then inserts the results in one batch. Uses ValidationRunRepository
  dao/AuditLogDao + impl - audit log; maps old and new values to JSON. Uses AuditLogRepository
  model/BenefitType - record that replaces the repository's nested BenefitTypeRow, so DAO signatures expose no repository type
  repository/* - queries only. Plan effective-dating logic moved to PlanDaoImpl. Carrier SQL moved from PlanRepository to CarrierRepository, plus batched idsByBplCarrier and refsByBplCarrier. Benefit-type SQL moved to BenefitTypeRepository. Region and validation-result inserts are batched. The run-outcome calculation moved to ValidationRunDaoImpl. New queries: CohortRepository.idOf and SetupRequestRepository.findLatestLoadedPerScope
  service/impl/* and service/support/{CarrierSuggester,BuiltInRules} - use DAO interfaces only. ValidationServiceImpl keeps only its read-only rule-SQL template (the A2 exception); its cohort lookup now goes through SetupRequestDao
  service/ConfigResourceService.catalog() + controller/ConfigResourceCatalogController - the controller had built the catalog from the helper itself; it now calls the service (A2)
  service/ValidationService.runNightly() + scheduler/NightlyValidation - the business logic and @Transactional moved out of the scheduler (P1, J4). The unbounded findAll() over setups became one query (D4)
  service/RuleService.seedMissing() + scheduler/RuleSeeder - the start-up seeder no longer calls RuleRepository (A2)
  src/test/java/com/trinet/hw/bss/datasetup/ArchitectureTest.java - 17 rules. Controllers call only service interfaces. Services never use repositories or the EntityManager. In services, only the engine (ValidationServiceImpl, BuiltInRules, RuleContext) uses org.springframework.jdbc. dao/ holds only *Dao interfaces; dao/impl holds only *DaoImpl classes that implement them. DAOs are called only from services. Repositories are called only from dao.impl. Callers use DAO and service interfaces, never the implementations. Schedulers call only services. @Transactional appears only in service.impl. dao/ is a lower layer. No package cycles. Constructor injection only.
How to check:
  - Build (this machine has 4 GB and the default test JVM crashed with native out-of-memory, so pass small heaps):
    cd apps/api-bs-hw-bss-datasetup; export JAVA_HOME=<project.yml run.java_home>; MAVEN_OPTS="-Xmx256m -XX:TieredStopAtLevel=1" ./mvnw -o verify "-DargLine=-Xmx320m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k"
    Result: BUILD SUCCESS; ArchitectureTest 17/17, Phase01LoadTest 5/5; spotless:check passes.
  - Smoke test on the new build (port 8081, see "Running now"), with headers X-User-Id and X-User-Role (ADMIN or CDM):
    health 200; GET /v1/setup-requests 200; GET /v1/setup-requests/1 200; GET /v1/setup-requests/1/plans 200; /bpl-carriers 200; /validation-runs 200; GET /v1/validation-runs/1 200; GET /v1/benefit-types 200; GET /v1/offering-carriers 200; GET /v1/validation-rules 200; GET /v1/config-resources 200; GET /v1/renewal-windows 200.
    Error cases: POST /v1/renewal-windows with closeDate before openDate gives 400 validation-failed. GET /v1/setup-requests/999999 gives 404. Assigning a carrier that is not mapped gives 400 carrier-not-allowed. Completing P02 while a BPL carrier is unmapped gives 422 exit-checks-failed (FND-02).
    Write paths exercised: create setup, then the scheduled load to MAPPING (PlanDao.createNewPlan, BenefitTypeDao.addMissing, stored LOAD run); carrier rename (old name ends 31-Dec-2026, new name from 01-Jan-2027); carrier create plus re-suggestion; complete P02; assign carrier; plan correction with regions (base mapping description and carrier updated, region audit entry written).
  - Compared with the old build still on 8080: the /v1/config-resources body and the 400 error body are byte-identical. Status codes and JSON key sets match for setup-requests, benefit-types, offering-carriers, validation-rules, renewal-windows and the 404 case.
Running now:
  - NEW build: port 8081, PID 24436, started with
    "<JAVA_HOME>/bin/java.exe" -Xmx320m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -jar target/api-bs-hw-bss-datasetup-0.1.0-SNAPSHOT.jar --spring.profiles.active=local --server.port=8081 "--spring.datasource.url=jdbc:h2:file:C:/Users/Test/AppData/Local/Temp/claude/3b0c60f27e07188f/4403c5de-26a5-48ab-be34-fc15606cf2aa/scratchpad/localdb-wo01-smoke/bss;MODE=MySQL;DATABASE_TO_LOWER=TRUE"
    Log: C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\app-8081.log. It uses its own scratch H2 database (seed plus my smoke-test data: setup 1, carrier 100 "HighMark Texas", carrier 3 renamed); target/localdb was not touched.
  - OLD build (pre-change code) is STILL on 8080: app PID 28452, Maven parent PID 22444, started 18:52 with mvnw spring-boot:run -Dspring-boot.run.profiles=local. It was not stopped as stated in the work notes. My attempt to stop it was denied by the permission system, so I left it running and used 8081.
Not done:
  - The new build is not on 8080, because the old copy holds the port (see above). To switch: stop PIDs 28452, 22444 and 24436, then run project.yml run.backend. If Liquibase then fails with "databasechangelog already exists", move target/localdb to the backup folder named in the work notes.
  - Remaining P12 (N+1) MUST items, not fixed because each needs a batch redesign of behaviour-sensitive logic, beyond this layering work:
    (a) service/support/CarrierSuggester.suggest runs up to 3 queries per NEW plan during load and re-suggest (same plan in another quarter, BPL mapping, availability by state);
    (b) BuiltInRules REC-04 reads one name row per renamed plan;
    (c) ConfigResourceServiceImpl cascade end and delete read each child row one at a time.
    I removed the cheap N+1s: unmapped BPL carriers on load, the carrier-assignment check and its before-values, the BPL-carrier list, unmapped carriers on re-suggest, FND-02 and PLN-02.
  - Pre-existing SHOULD items in files I touched, left as they were: orphan Javadoc lines in ValidationServiceImpl (two) and PlanMappingServiceImpl (one); some public *ServiceImpl methods without @Override; unbounded findAll for renewal windows and carriers (small reference data, D4).
Assumptions:
  A1 SetupRequestDao and RenewalWindowDao return the managed JPA entity, so services keep changing setups in place inside their transaction, as before. Mapping them to separate models would be a large change for no behaviour gain. If the standard requires no entity types above the DAO: a new work order to introduce setup models.
  A2 Cohort reads live in SetupRequestDao (a setup is scoped by cohort) rather than a separate CohortDao. Easy to split later.
  A3 RuleContext, the engine's parameter record, which uses MapSqlParameterSource, counts as part of the validation engine exception in ArchitectureTest. Impact if wrong: move the parameter building behind an engine interface.
  A4 Rule seeding now runs in one transaction. Before, each insert committed on its own. If a rules.yml SQL fails the SQL guard, start-up still fails, but now nothing is seeded rather than a partial set.
  A5 The nightly run now selects "the newest loaded, not cancelled setup per exchange, quarter and plan year" in one JPQL query, with the same rules and the same order (by id).
Questions:
  [Nice to know] Coding standards A2 and TDD 15.3 name only ValidationServiceImpl and BuiltInRules (plus the catalog validators) as allowed to use SQL directly. Should RuleContext be named too? Current assumption: A3. Impact: wording only.
Next:
  - Tech lead: stop the old 8080 copy (PIDs 28452 and 22444) and the 8081 copy (PID 24436), then start the new build on 8080.
  - backend-engineer: a follow-up work order for the three remaining N+1 items. The main one is a batched CarrierSuggester: preload the BPL-carrier mapping, availability by state and other-quarter carriers once per load.
