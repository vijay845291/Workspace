# Technical design (TDD): <project-name>

| Version | Date | Author | Approved by |
|---|---|---|---|

## 1. Context and goals
## 2. Architecture
```
<UI> → <API> → <DB>
          ↘ <external systems>
```
| Component | Technology | Responsibility |
|---|---|---|

## 3. Backend design
### 3.1 Packages / modules
| Package | Responsibility | Key classes |
|---|---|---|
### 3.2 Workflow and states
### 3.3 Transactions, locking and concurrency
### 3.4 Dates and versioning rules
<how records start, end and are superseded, in plain wording>
### 3.5 Error handling

## 4. API contracts
Full spec in `docs/api/openapi.yaml`.
| Method | Path | Role | Purpose | FR / BR |
|---|---|---|---|---|

## 5. Integration contracts
For each external system: endpoint, payload, auth, timeouts, retries, failure behaviour (E-nn).

## 6. Data model
Reference `db/<project-name>-v<N>.dbml` and the database review. List the tables each module writes.

## 7. Validation framework
How rules run (stages, severity, storage of runs). Rules are listed in `06-validation-rules.yml`.

## 8. Security
Authentication, roles, approvals (four-eyes), audit trail.

## 9. Frontend design
Screens, navigation, state handling, API usage.

## 10. Non-functional design
Performance, scheduling, logging, monitoring, configuration.

## 11. Deployment and environments
## 12. Traceability
| BR / FR | Design section | Component / endpoint | Validation rule |
|---|---|---|---|

## 13. Risks and open items
