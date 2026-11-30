# SME brief: BSS Data Setup

Summary of what the team has told us. Full detail: `docs/text/BSS Data Setup - PRD.md` (sections 1–2) and `input/reference/`.

## 1. What the application does today
Every plan year, BSS plans, plan mappings, carriers and bundles are set up for 5 exchanges and 8 open-enrollment quarters. Engineers do it by hand with spreadsheets, a code generator and hand-edited SQL, then check it with about 50 manual queries.

## 2. Why we are migrating
Slow, error-prone, engineer-dependent; checks are manual; no audit trail; the data model lacks proper keys.

## 3. What the migration must achieve
A guided six-phase workflow in the BSS UI run by business users once per exchange, quarter and plan year: pull plans from BPL, map carriers, change only what differs from last year, validate automatically, approve, activate the whole setup at once, reconcile against last year. No engineer, file or manual SQL.

## 4. Users and roles
Business users (setup), a second person for approval (four-eyes), Admins (windows, rule library). See PRD roles.

## 5. Process
See the E2E document; phases P01–P06.

## 6. Systems it talks to
BPL (plans and attributes), plan mapping service, bundle service.

## 7. Data
Plans per quarter with their own codes (questions.md Q-01 to Q-10), carriers, bundles, regions, rule sets. Records are dated: a new record starts on the first day of the new plan year; a stopping record ends the day before; open end 31-Dec-9999.

## 8. Business rules
PRD business rules plus the facts in `questions.md`.

## 9. Future scope
On-the-fly customer bundles, all-exchange bundles, base plans across quarters (Q-10, Q-12).

## 10. Constraints
Java 17 / Spring Boot 3.5, Angular 20, MySQL 8.
