# Work order WO-08: Large demo dataset for TN-III Q1 (2026 live) and a 2027 BPL scenario

| Field | Value |
|---|---|
| Agent | backend-engineer |
| Skill | build-backend (data), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 28-Nov-2026 |

## Goal
The user wants to run a realistic 2027 setup through the UI. For that:
1. The local database starts empty. Then **one SQL insert script** loads a large, consistent **2026 plan year for TN-III Q1**: 1000+ plans, 15 offering carriers, varied rules and configs, at least 5 bundles with hundreds of bundle plans, defaults and supplements, covering every table the setup uses.
2. The **mock BPL** for TN-III Q1 **2027** contains every scenario the setup handles: unchanged plans, new plans, renamed plans, going-away plans, carrier changes, a new BPL carrier with no offering carrier yet, a new benefit type, attribute changes and new base plans. New plans then need carrier mapping and bundle mapping in the later phases.
3. A **scenario sheet** tells the user exactly what to expect at each phase.

## Part 1: The seed script (data as SQL)
- **Write a deterministic generator,** `tools/generate_demo_seed.py`, run with `python -I` and no third-party packages. It writes the insert script `apps/api-bs-hw-bss-datasetup/src/main/resources/db/changelog/900-demo-seed.sql` (Liquibase formatted SQL, context `demo`), which replaces today's small demo seed. The same seed number gives the same output.
- **Today's small seed moves to its own file** with context `test`, and `application-test.yml` uses `test`. `Phase01LoadTest` and its fixtures keep working unchanged. Point `local` at `demo`.
- **Data rules:** follow the facts and decisions in the PRD (`docs/text/BSS Data Setup - PRD.md`, BR-01 to BR-15, Appendix A) and the current schema (`db/changelog/001`–`004`).
  - **Plan codes** are unique per quarter. The digit after the dash marks the quarter, so Q1 is `1` (for example KP-1001); see `mock-bpl/README`.
  - **Plans:** every plan has a name row, regions and exactly one base mapping in effect (BAS-03). Associated plans (dependent / HSA) point to plans that exist.
  - **Dates:** the 2026 plan year runs 1 Jan 2026 to 31 Dec 2026, effective-dated as the schema expects (open end 9999-12-31). There are no overlapping versions.
  - **Size:** 1000+ plans across MED, DEN and VIS. Situs spreads across about 15 states. Plan names are realistic, and their descriptions repeat within the quarter only where that is natural.
  - **Carriers:** 15 offering carriers mapped to about 10 BPL carriers (for example Kaiser Permanente → Kaiser California, Kaiser Colorado and Kaiser Mid-Atlantic), with name history for a few. ZIP availability is optional, for a few carriers.
  - **Cohort Q1** has its 2026 plan year.
  - **Rules:** the rule sets, with varied rule flags and configs, carrier rules (restriction at most 16 characters) and primary carrier links within one rule set.
  - **Bundles:** at least 5, for example Q1 Low, Medium, High, a custom bundle and a full-exchange bundle. Cohort bundles, **hundreds of bundle plans** (carrier + base plan + benefit type), and NAICS default bundles.
  - **Disability and life:** disability options and option plans, bundle disability options, and life and disability default plans.
  - **Supplements:** excess options and voluntary plan types.
  - **Audit and setups:** no setup requests and no renewal windows (an Admin opens windows explicitly). Plans are migrated and active, with no `setup_request_id`. No audit rows are needed.
- **The seeded 2026 data must pass the validation rules** that apply to live data (nightly scope). The only issues in the 2027 setup should be the ones the scenario creates. Check this by running a manual or nightly validation run and listing any rule that fails on the seed.

## Part 2: Wipe and reload
- Prove the script loads on a **fresh** local database: start a copy on port 8082 with a new scratch H2 folder, then check the row counts per table.
- **Do not stop or restart 8080.** The tech lead will move `target/localdb` aside and restart 8080 on the new seed afterwards.

## Part 3: Mock BPL for TN-III Q1 2027
Generate the 2027 fixture with the same tool, in `mock-bpl/` under the existing file naming. The proportions are guidance:

| Scenario | About | What the user should see |
|---|---|---|
| Unchanged | ~85% of the 2026 plans | Continuing, nothing to do |
| Renamed | ~40 | Continuing – renamed; new name from 1 Jan 2027, old name in history |
| Going away (missing from BPL) | ~50 | Going-away proposals to confirm or keep, with a reason |
| New, existing BPL carrier with one offering carrier | ~80 | New; carrier suggested (SINGLE_MAPPING or OTHER_QUARTER) |
| New, BPL carrier with several offering carriers | ~25 | New; suggestion by availability state, or unresolved |
| New, brand-new BPL carrier | ~15 (one carrier) | Phase 02 asks for a new offering carrier (FND-02) |
| New benefit type | 1 type, a few plans | Phase 02 benefit type "new"; map or keep |
| Carrier change on a continuing plan | ~10 | Behaviour per BR-15. **Report what the current load does**; if it only warns (BPL-05) instead of ending the row and adding a new one, list it as a gap, and do not change the classification logic in this order |
| Attribute change (situs / category) | ~10 | BPL-05 warnings |
| New base plans | some of the new plans | Base mapping in Phase 03, and bundle plans needed in Phase 04 (BUN-08 warning until added) |

- The total is 1000+ plans. The response must pass the BPL rules BPL-01 to BPL-04.
- **Also write `mock-bpl/SCENARIO-Q1-2027.md`,** a plain-English sheet for the user:
  - the counts per scenario;
  - 3–5 example plan codes for each;
  - the step-by-step path through the six phases, with what to do and what to expect at each one (which checks fail first, and how to fix them);
  - first steps: open a renewal window for TN-III Q1 2027 as Admin, at most 3 months long, then create the setup with start date 1 Jan 2027.

## Constraints
- Do not change the schema, the API or the UI. Lean generator code; no dummy data that breaks facts.
- The existing tests and ArchUnit must pass: `mvnw -o verify -Dspring-boot.repackage.skip=true` with the small-heap options from earlier work orders (8080 holds the jar).
- Windows, 4 GB RAM: keep the script fast to load. Use batched multi-row INSERTs; avoid one statement per row where the dialect allows.
- Do not commit.

## Done when
- [ ] `tools/generate_demo_seed.py` regenerates the seed and the 2027 fixture deterministically.
- [ ] A fresh database loads the seed, and the row counts per table are in the handover. Plans for Q1 2026: 1000+. Offering carriers: 15. Bundles: 5 or more. Bundle plans: in the hundreds.
- [ ] A validation run on the 2026 data finds no blocking failures, or each one is explained.
- [ ] Dry run on 8082: create a window and a Q1 2027 setup, and let the load run. The load summary matches the scenario sheet (counts per classification, unmapped BPL carrier, new benefit type, unresolved plans).
- [ ] The tests and ArchUnit pass, using the separate test seed.
- [ ] The handover gives the counts, the dry-run results, any gaps (for example the carrier-change behaviour) and how the tech lead resets 8080.

## Handover
Done:              A deterministic generator now writes the large TN-III Q1 2026 seed (context `demo`), the 2027 mock BPL file (1113 plans) and the scenario sheet. The old small seed moved to its own file (context `test`), and the tests read their own BPL fixture. Build, ArchUnit and Phase01LoadTest pass. On 8082 the dry run's load summary matched the sheet exactly; the nightly-scope validation passes on the seed.

Outputs:
- tools/generate_demo_seed.py - generator: `python -I tools/generate_demo_seed.py [--seed N]` (default 2027). Same seed, byte-identical output (checked with sha256 over two runs)
- apps/api-bs-hw-bss-datasetup/src/main/resources/db/changelog/900-demo-seed.sql - GENERATED; 6 changesets `bss:900-demo-*`, context `demo`, multi-row INSERTs of 200 rows, H2 identity restarts
- apps/api-bs-hw-bss-datasetup/src/main/resources/db/changelog/901-test-seed.sql - the previous small seed with its data unchanged; changesets `bss:901-test-*`, context `test`
- apps/api-bs-hw-bss-datasetup/src/main/resources/db/changelog/db.changelog-master.yaml - includes 901 after 900
- apps/api-bs-hw-bss-datasetup/src/main/resources/application.yml - base `spring.liquibase.contexts: demo` (so a run with no profile does not load both seeds); `local` and `mysql` stay on `demo`
- apps/api-bs-hw-bss-datasetup/src/test/resources/application-test.yml - contexts `test`; `bss.setup.bpl.mock-fixture-location: classpath:mock-bpl-test/`
- apps/api-bs-hw-bss-datasetup/src/test/resources/mock-bpl-test/TN-III_Q1.json - the previous 14-plan fixture, unchanged, for Phase01LoadTest
- apps/api-bs-hw-bss-datasetup/src/main/resources/mock-bpl/TN-III_Q1.json - GENERATED 2027 BPL response
- apps/api-bs-hw-bss-datasetup/src/main/resources/mock-bpl/SCENARIO-Q1-2027.md - GENERATED scenario sheet: counts, examples, phase-by-phase path, BUN-06 list, BR-15 gap
- apps/api-bs-hw-bss-datasetup/src/main/resources/mock-bpl/README.md - describes both seeds, the generator, and how the other fixtures behave against the demo seed

Row counts on a fresh database (H2 shell on the 8082 scratch DB, straight after Liquibase):

| Table | Rows | Table | Rows |
|---|---|---|---|
| benefit_type | 9 | cohort / cohort_plan_year | 1 / 2 (2025, 2026) |
| offering_carrier | 15 (10 BPL carriers) | offering_rule_set | 1 |
| offering_carrier_name | 18 (3 carriers with history) | offering_rule_flag / offering_rule_config | 10 / 9 (with 2025 to 2026 versions) |
| offering_carrier_availability | 19 (3 Kaiser carriers, UHC NY, UHC NJ) | carrier_rule / carrier_rule_primary | 18 / 7 |
| offering_benefit_plan | 1051 = 1039 active (MED 720, DEN 175, VIS 135, LIFE/STD/LTD 9) + 12 ended 31 Dec 2025; situs in 15 states | bundle / cohort_bundle | 5 / 5 |
| offering_benefit_plan_name | 1066 (15 plans with 2025 name history) | bundle_plan | 919 (907 in effect, 12 ended 2025) |
| offering_benefit_plan_regions | 1280 | naics_default_bundle | 18 |
| offering_base_benefit_plan_mapping | 1051 (522 base plans) | disability_option / disability_option_plan | 8 / 12 |
| renewal_window / setup_request / audit_log | 0 / 0 / 0 | bundle_disability_option / bundle_life_disability_default_plan | 23 / 14 |
| validation_rule | 69 (rule seeder) | excess options / voluntary plan types | 4 / 4 |

The seed loads in about 1.6 s and the service starts in 12-14 s. `GET /v1/offerings?planYear=2026` shows the TN-III Q1 tile as LIVE: plans 1039, carriers 15, bundles 5, rules 35.

Dry run on 8082 (fresh scratch H2, stopped afterwards; 8080 / PID 29336 untouched):
- Window longer than 3 months: 400 with the closeDate error. Window 28 Nov 2026 to 28 Feb 2027: 201. Setup TN-III Q1 2027, start 1 Jan 2027: 201. The scheduler loaded it in under 1 s.
- Load summary = sheet: NEW 124, CONTINUING 949, CONTINUING_RENAMED 40, GOING_AWAY 50 (all PENDING); newBenefitTypes [VIS2]; unmappedBplCarriers [Oscar Health]; 22 unresolved; suggestions SINGLE_MAPPING 84, AVAILABILITY_STATE 18, UNRESOLVED 22; issues ATTRIBUTE_CHANGED 10. The LOAD-stage run gave WARN (BPL-05 only); BPL-08 passed (+7.1%).
- NIGHTLY run on the seed: 6/6 PASS (BAS-03, PLN-07, DAT-01, DAT-02, DAT-04, REC-05). P04 and P05 runs right after the load: every blocking failure comes from the scenario (FND-02, PLN-01 and BAS-01 x22, PLN-05 x50, COH-02). All rule, bundle, NAICS, disability, supplement and date rules pass on the seed. Warnings: BPL-05 x10, BUN-08 x75. RUL-03 is not run (OI-30), and neither are CMP-02/03/05/06.
- Further along: Phase 02 completion is refused on FND-02. After "Oscar Health" was created (id 16, so the identity restart works), 7 plans stayed unresolved and Phase 02 completed. Phase 03 was first refused (BAS-01 7, PLN-01 7, PLN-05 50); a carrier from another BPL carrier was refused (400 carrier-not-allowed). After 7 carriers were assigned and the 50 going-away plans confirmed, Phase 03 completed. Phase 04 is refused on COH-02 and on exactly the 9 BUN-06 bundle plans listed in the sheet.

How to check:      `python -I tools/generate_demo_seed.py` (prints the row counts and scenario totals); read mock-bpl/SCENARIO-Q1-2027.md; build with the small-heap `./mvnw -o verify -Dspring-boot.repackage.skip=true ...` command (ArchitectureTest 17/17, Phase01LoadTest 6/6). Dry-run logs and run JSONs: C:\Users\Test\AppData\Local\Temp\claude\3b0c60f27e07188f\4403c5de-26a5-48ab-be34-fc15606cf2aa\scratchpad\wo08\

How to reset 8080 (tech lead):
1. Stop 8080 (PID 29336).
2. Move `apps/api-bs-hw-bss-datasetup/target/localdb` aside, for example to `target/localdb-before-wo08`.
3. Start from the new classes, not the old jar. The jar in `target/` predates this change and still contains the old seed. Use `./mvnw -q -o spring-boot:run -Dspring-boot.run.profiles=local` (it uses target/classes, which verify already rebuilt), or first rebuild the jar with `./mvnw -o -q package -DskipTests`.
4. Check that the TN-III Q1 tile shows 1039 plans; the user then follows the sheet's "First steps".

Not done:
- BR-15 carrier change is not implemented (the order says report only). The 10 plans whose BPL carrier changed (5 Guardian to MetLife DEN, 5 EyeMed to VSP VIS) load as CONTINUING with no warning at all: `LoadServiceImpl.continuing` compares only benefit type, situs and category. They keep their 2026 offering carrier and base-mapping carrier. No row is ended, no new row is added, and BPL-05 does not flag them.
- The scenario has no OTHER_QUARTER suggestions. Only Q1 is seeded (as the order asks), so new plans with a single carrier get SINGLE_MAPPING.

Assumptions:
- A1 9 MetLife LIFE/STD/LTD plans were added beyond MED/DEN/VIS. Disability option plans and life/disability defaults must point to Q1 plans of their own benefit type (DIS-01, DIS-02). Impact if wrong: drop them along with the disability and life rows.
- A2 These values are realistic but invented, because no document lists them: benefit types ACC/CI/HI (for the voluntary plan types), the rule flag and config keys (except MAX_EMPLOYEES 100, from the PRD example, and ACA_FPL_AMOUNT), the excess option codes, disability option names, NAICS-to-bundle defaults, carrier HQ states and restriction texts. Impact: names only; change them in the generator.
- A3 bundle_type uses STATIC / CUSTOM / FULL_EXCHANGE, as in DB review decision 7. The live schema is free text, and the old seed used STANDARD.
- A4 There is one rule set (from 1 Jan 2025, open-ended). History is shown by versioned flags and configs (REQUIRE_LTD and ACA_FPL_AMOUNT end 31 Dec 2025, with a new version from 1 Jan 2026), not by several rule sets.
- A5 12 plans that ended on 31 Dec 2025 (with ended bundle plans in Q1 Medium) are included as history. Plan effective dates are 1 Jan 2025 or 1 Jan 2026. created_by = 'migration'.
- A6 Two new Kaiser plans in Georgia stay unresolved, because no Kaiser offering carrier has GA availability. 10 bundle-exclusive plans exist only in the custom bundle.
- A7 The test fixture moved to src/test/resources/mock-bpl-test/ through a test-only property. This was the only way to keep Phase01LoadTest and its data unchanged while TN-III_Q1.json becomes the 2027 file.

Questions:
- [Assumption] PRD BR-15 (a carrier change ends the row and adds a new one) conflicts with TDD 8.1.3 and OI-19 (only benefit type, situs and category are compared, and they warn only). The current code follows the TDD. For the solution-architect: should the TDD add carrier change to the classification, and add at least a BPL-05-style warning?
- [Nice to know] PRD Appendix A says Q1 is compared with Q4 of the previous plan year, but CMP-02 returns NOT_RUN for TN-III Q1 ("No previous quarter"; `Exchanges.previous` only looks back within the same year). This is a code gap outside this order.
- [Nice to know] The BPL-05 message lists unchanged attributes too (for example "situs IL→IL"). Cosmetic.

Other findings (pre-existing, not caused by this order):
- Restarting the service on an existing H2 file database fails in Liquibase with `Table "databasechangelog" already exists`. It happened on my scratch DB, and earlier in scratchpad/run8082b.log (16:01, before this order). The likely cause is H2 `DATABASE_TO_LOWER=TRUE` with Liquibase's table lookup. This is why localdb has to be moved aside before every restart.

Next:              The user runs the scenario in the UI after the 8080 reset. The solution-architect resolves the BR-15 vs TDD 8.1.3 conflict, then backend-engineer implements the carrier-change handling and the Q1 to Q4 CMP-02 comparison. Also backend-engineer: look at the H2 restart issue.
