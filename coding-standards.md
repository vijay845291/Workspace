# Coding standards

**Prerequisite for every code change.** Read this file before writing or reviewing code. A change that breaks a MUST rule is not done.

MUST = always. SHOULD = the default; deviate only with a reason in the PR or summary.

---

## 1. Principles

| # | Rule |
|---|---|
| P1 | MUST: one reason to change per class. Controller = HTTP only; service = business logic; DAO = data access for one aggregate; repository = queries only. |
| P2 | MUST: names explain intent (`endBeforeNext`, `sharedWithOtherQuarter`). Comments say *why*, never *what*. |
| P3 | SHOULD: methods stay at one level of abstraction and fit on one screen (about 30 lines). |
| P4 | MUST: immutable by default: records for DTOs, `final` fields, constructor injection. |
| P5 | MUST: fail fast at the boundary with a specific exception. Never swallow an exception, never return `null` to mean "error". |
| P6 | MUST: no speculative code (YAGNI). Leave room in the design, not unused code. |
| P7 | MUST: business logic does not depend on frameworks or external systems. Integrations sit behind an interface. |
| P8 | MUST: no dummy, placeholder or TODO logic, no commented-out code, no boilerplate that Lombok or the framework provides. |
| P9 | MUST: latest stable versions of the language, framework and libraries at project start. |
| P10 | MUST: SOLID. Single responsibility; open for extension through new implementations (Strategy), not growing `if`/`switch` chains; implementations honour their interface's contract; small, intent-revealing interfaces; depend on interfaces through constructor injection. |
| P11 | MUST: choose data structures and algorithms by complexity. `HashMap`/`HashSet` for lookups, `EnumMap`/`EnumSet` for enums, `ArrayDeque` for queues, `TreeMap` for ranges. No O(n²) loops over large sets where a map or sort-and-merge works. |
| P12 | MUST: no N+1 queries. Fetch what a use case needs in one or a few queries, batch writes, and bound or page large reads. |

## 2. Architecture

| # | Rule |
|---|---|
| A1 | MUST: package by layer under the base package: `controller/` (REST only) · `service/` (interfaces) · `service/impl/` (`*ServiceImpl`, business logic, transactions) · `service/support/` (components used by services, e.g. rule engines, suggesters) · `dao/` (interfaces, one per aggregate) · `dao/impl/` (`*DaoImpl`, data access) · `repository/` (all SQL: Spring Data interfaces and JDBC query classes) · `entity/` (JPA entities; `entity/converter/`) · `model/` (enums and values shared across layers) · `dto/` (request/response records) · `client/` (external systems: port + adapters) · `helper/` (catalogs) · `util/` (pure functions, no dependencies) · `exception/` · `config/` · `security/` · `scheduler/` (scheduled and startup jobs) · `event/`. |
| A2 | MUST: one call chain: controller → service interface → `*ServiceImpl` → DAO interface → `*DaoImpl` → repository. A controller calls only service interfaces. A service calls DAO interfaces, other service interfaces and clients, never a repository, `JdbcTemplate` or `EntityManager`. Only `*DaoImpl` classes call repositories. Callers depend on interfaces, never on `service/impl` or `dao/impl`. Lower layers (dao, repository, entity, model, dto, util, helper, client) never depend on controller, service or scheduler. Exception: the validation engine (`ValidationServiceImpl`, `BuiltInRules`) and the configuration catalog validators run SQL themselves, because running SQL rules is their job. |
| A3 | MUST: every external system (BPL, plan mapping service, bundle service) behind a port interface with a real adapter and a mock adapter chosen by configuration (ports and adapters). |
| A4 | MUST: shared building blocks (dates, errors, audit, security) live in `common/` and are reused, never copied. |
| A5 | MUST: no cycles between top-level packages. |

## 3. Patterns to use

| Pattern | Use it for | BSS example |
|---|---|---|
| State machine | Workflows with phases and guards; all allowed transitions in one place | Setup phases P01–P06 (`WorkflowService`) |
| Interface + implementation | Every service: callers depend on the interface, the `*ServiceImpl` holds the logic | `service/SetupRequestService` + `service/impl/SetupRequestServiceImpl` |
| Strategy | Choosing between algorithms instead of `if/else` or `switch` chains | Rule kinds SQL / BUILT_IN; carrier suggestion sources |
| Pipeline / template method | Fixed sequences with variable steps | BPL load: fetch → parse → reconcile → validate |
| Rules as data (specification) | Business checks that change without a release | `validation/rules.yml` |
| DAO (data access object) | The service's only gateway to data for one aggregate: combines repositories, applies effective dating, maps entities to and from models; no persistence types leak out | `dao/PlanDao` + `dao/impl/PlanDaoImpl` |
| Repository | Queries only, one per table or query family; called only by DAOs | `PlanRepository`, `CarrierRepository` |
| Ports and adapters | External systems | `BplClient` + `MockBplClient` |
| Single effective-dating helper | "End the old row the day before the new plan year starts, start the new row on the plan year start date" | `util/EffectiveDates`, never re-implemented |

Avoid: deep inheritance (prefer composition), hand-written singletons, factory-of-factories, abstract classes with one implementation, Visitor.

## 4. Java / Spring Boot

| # | Rule |
|---|---|
| J1 | MUST: constructor injection via `@RequiredArgsConstructor` + `private final`. No field `@Autowired`. |
| J2 | MUST: DTOs and value objects are `record`s. Lombok `@Builder` / `@Getter` / `@Value` for richer classes. No `@Data` on entities. |
| J3 | MUST: settings via `@ConfigurationProperties` records with validation. No scattered `@Value`. |
| J4 | MUST: `@Transactional` on service methods only (never on controllers, DAOs or repositories); read-only use cases marked `readOnly = true`. |
| J5 | MUST: one error shape: `ProblemDetail` (RFC 7807) from a single `@RestControllerAdvice`. Domain exceptions carry a code. |
| J6 | MUST: Bean Validation (`@Valid`, `@NotNull`, `@Size`) on every request body and parameter. |
| J7 | MUST: lookups return `Optional`; never accept `Optional` as a parameter or field. |
| J8 | MUST: every write that can be retried is idempotent (unique key or idempotency key). Long or scheduled runs hold a lock (ShedLock). |
| J9 | MUST: SQL uses named parameters; no string-concatenated values. User-supplied SQL (rule library) passes the SQL guard. |
| J10 | MUST: schema changes only through migrations (Liquibase/Flyway), generated from the approved DBML. |
| J11 | MUST: log with SLF4J placeholders; no `System.out`; never log personal data or secrets. |
| J12 | SHOULD: use `java.time` (`LocalDate` for business dates); no `Date`/`Calendar`. Compare dates without time-zone shifts. |
| J13 | SHOULD: streams for transformations, plain loops when clearer; no side effects inside streams. |

## 5. Angular

| # | Rule |
|---|---|
| N1 | MUST: standalone components, signals for state, `inject()` for dependencies, `ChangeDetectionStrategy.OnPush`. |
| N2 | MUST: smart components (load data, handle actions) are separate from presentational components (inputs/outputs only). |
| N3 | MUST: one typed API service per backend area. Components never use `HttpClient` directly. |
| N4 | MUST: errors, auth headers and loading state handled in interceptors, not in each component. |
| N5 | MUST: TypeScript strict mode; no `any`; models typed from the OpenAPI. |
| N6 | MUST: effects never write signals they read (use `untracked()`); no subscriptions without cleanup (`takeUntilDestroyed`). |
| N7 | MUST: confirmation for destructive and approval actions; buttons reflect workflow guards (disabled with a reason). |
| N8 | SHOULD: light, calm palette and consistent spacing tokens; accessible labels and contrast. |
| N9 | MUST: one call chain: page (smart) component → feature facade (signals state, workflow guards) → typed API service → `HttpClient` with interceptors. Presentational components use inputs/outputs only; components never call API services or `HttpClient` directly. |

## 6. Data and SQL

| # | Rule |
|---|---|
| D1 | MUST: numeric `id` primary key on every table; foreign keys are numeric ids; no text foreign keys. |
| D2 | MUST: a unique key for every natural key; `CHECK end_date >= effective_date` on dated tables; open end date `9999-12-31`. |
| D3 | MUST: the data model lives in DBML only; no generated diagram images. |
| D4 | MUST: every query that can return many rows is bounded or paged. |

## 7. Security

| # | Rule |
|---|---|
| S1 | MUST: every endpoint declares its role; approvals need a second person (four-eyes) where the PRD says so. |
| S2 | MUST: every change to business data writes an audit entry (who, when, old, new). |
| S3 | MUST: no secrets in code or config files committed to git. |
| S4 | MUST: uploaded files are type- and size-checked before parsing. |

## 8. Testing

Follow `project.yml > testing`. When unit/integration tests are off, quality comes from:
- ArchUnit rules for A1, A2 (the full controller → service → DAO → repository chain), A5, J1 and J4 (cheap, run with the build; use the `archunit` core library with plain JUnit 5 `@Test` methods),
- the validation rule library on real data,
- the end-to-end verification (phase 10).

## 9. Tooling (set up once per repo)

| Tool | Enforces |
|---|---|
| Spotless (Java), Prettier (Angular) | formatting |
| Checkstyle or PMD, angular-eslint | naming, complexity, banned patterns |
| Error Prone + NullAway | bug patterns and null safety at compile time |
| ArchUnit | architecture rules A1, A2, A5, J1 |
| SonarLint / SonarQube | smells, duplication, security hotspots |
| OWASP Dependency-Check or Renovate | vulnerable / outdated libraries |
| CI pull-request checks | all of the above pass before merge, plus one human review |

## 10. Review checklist

Before saying a change is done, check:
1. It does what the FR/BR says, including edge cases and exception paths (E-nn).
2. Each class does one thing, in the right layer and package; calls follow controller → service → DAO → repository.
3. SOLID holds; patterns are used where they remove complexity; data structures and queries fit the data size (no O(n²), no N+1).
4. Names are clear without comments.
5. No duplicated logic that belongs in a shared helper.
6. Errors are handled, not swallowed; transactions, locking and retries are considered.
7. Nothing hard-coded that belongs in configuration or the rule library.
8. No dead code, commented-out code, TODO or placeholder logic.
9. It builds, starts, and the affected screen or endpoint works.
