# Work order WO-04: Live offering API (read-only)

| Field | Value |
|---|---|
| Agent | backend-engineer |
| Skill | build-backend (feature), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 28-Nov-2026 |

## Goal
Read-only endpoints for the new home page (PRD FR-46, AC-56). They show what is live: for a plan year, one tile per exchange and OE quarter, and for a live quarter its plans, carriers and configuration. Nothing of a setup in progress may appear (BR-06).

## Contract (TDD 8.2 rows 22–26; base path `/api-bs-hw-bss-datasetup/v1`; all roles including VIEWER; GET only)
| # | Path | Returns |
|---|---|---|
| 22 | `/live-offering/years` | `{ years: [2026, 2027, …], defaultYear }`: plan years that have a cohort plan year, and the default, which is the year whose plan year contains today (fall back to the latest year that is LIVE) |
| 23 | `/live-offering?planYear=2027` | one tile per exchange and quarter, in PRD Appendix A order: `{ exchange, quarter, planYear, status: LIVE \| IN_SETUP \| NOT_SET_UP, planYearStartDate, planYearEndDate, counts: { plans, carriers, bundles, rules }, activation: { setupRequestId, approvedBy, approvedAt, activatedAt } \| null }` |
| 24 | `/live-offering/{exchange}/{quarter}/{planYear}/plans?search=&page=&size=` | live plans on the plan-year start date: code, name in effect, benefit type, carrier (id and name), situs, category, regions, base plan code. Paged |
| 25 | `/live-offering/{exchange}/{quarter}/{planYear}/carriers` | offering carriers used by those plans, each with its plan count |
| 26 | `/live-offering/{exchange}/{quarter}/{planYear}/config/{path}` | one configuration table (paths as in the configuration catalog), in effect on the plan-year start date for the quarter's cohort; same row shape as the setup configuration endpoint |

**Status rules**
- **LIVE:** the quarter's cohort has a plan year starting in `planYear`, and either a setup for that exchange, quarter and plan year has been activated, or no setup exists for it at all (migrated or legacy data).
- **IN_SETUP:** a setup for that scope exists, is not cancelled and is not yet activated. The tile shows no counts.
- **NOT_SET_UP:** neither of the above.

**Data rules**
- Plans come only from `v_offering_benefit_plan_active`. Configuration comes only for LIVE quarters. Rows 24–26 return 404 (`not-found`) when the quarter is not LIVE.
- **Counts:**
  - plans: live plans;
  - carriers: distinct carriers of those plans;
  - bundles: cohort bundles in effect;
  - rules: rule flags + rule configs + carrier rules in effect.

  Each count is computed in a few set-based queries, not one query per tile or per row (P12).
- Validate `exchange` and `quarter` with the existing `Exchanges` helper (400 when invalid) and `planYear` as a 4-digit year.

## Constraints
- Follow the layering: `LiveOfferingController` → `LiveOfferingService` (interface + impl, `@Transactional(readOnly = true)`) → DAO(s) → repository. Reuse the existing DAOs and the configuration catalog where they fit, and add DAO methods and repository queries where needed. No SQL outside repositories. DTOs are records.
- Do not change existing endpoints, the schema or the seed. The other ArchUnit rules must keep passing.
- Tests follow `project.yml > testing` (none required). You may extend `Phase01LoadTest` with one AC-56-style check if that is cheap.
- **Running processes:**
  - The old build is on port 8080 and a test copy is on 8081 (PID 24436). The 8081 copy keeps `target/*.jar` open, so run the build with `-Dspring-boot.repackage.skip=true`.
  - For the smoke test, start your own copy with `spring-boot:run` on port 8082, using a small heap and a scratch H2 database under the scratchpad. Stop it when you are done.
  - Do not stop or restart 8080 or 8081.
- Memory is tight (4 GB). Use the small-heap Maven options from WO-01.
- Do not commit.

## Done when
- [ ] The 5 endpoints answer as specified. Smoke test on 8082 with the demo data: plan year 2026 shows TN-III Q1 as LIVE with its counts, and the other quarters as NOT_SET_UP. A setup created for Q1 2027 makes the 2027 Q1 tile IN_SETUP with no counts, and row 24 for it returns 404.
- [ ] VIEWER can call every endpoint. An invalid exchange or quarter gives 400.
- [ ] `mvnw -o verify -Dspring-boot.repackage.skip=true` passes (ArchUnit, tests, Spotless).
- [ ] `check-standards` on the changed code shows no MUST violations.
- [ ] The handover lists the endpoints, sample responses (shortened) and the queries added.

## Handover
