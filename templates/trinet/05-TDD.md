# <Project name> – Technical Design Document (TDD)

TriNet house pattern (Confluence TDD page). Keep the section order, names and table columns below; the examples in `paths.house_style_examples` show finished pages (Benefit Plan Bundles and Prospect Flow are the fullest).
Numbering the sections (1., 7.1, 7.1.1) is allowed when other documents refer to TDD sections; keep the template names after the number.
A section with nothing to say keeps its heading and says why ("Not applicable. No AI/ML component.").

| Page Version | YYYY.MM.DD (what changed) |
|---|---|
| Primary Author | |
| Document Contributors | |
| Related documents | <PRD> · <E2E> |

Table of Contents (levels 1–2)

# Overview
What is built, for which APM, and why (one paragraph).
# Team
| Role | Name |
# Approvers
(template name: "Technical Design Document - To Be Completed During Design"): solution architect(s), enterprise architect, engineering manager, security, SRE, DCP architect.
| Approver role | Name |
# System Overview and Operational Considerations
# User Stories
| User story | Feature | Description |
# DCP and WAF Checklist
Link to the DCP Go To Production checklist.
# System Components
## Component Responsibilities
| Component | Behaviors and Responsibilities | Sourcing Option | Responsibilities |
### Component Diagrams
### APM Impact
| APM # | APM Name | Component Name | Purpose | Data Usage | Outbound Interfaces | Inbound Interfaces |
### Logging/Monitoring
AppDynamics, Sentry, OpenSearch; correlation IDs; metrics and alerts.
## Component Collaboration
| Source Component | Target Component | Action | Collaboration format |
### Use Cases & Sequence Diagrams
Intro naming which sequence diagram shows which use case, and that paths are relative to the base path in the API section. The sequence diagrams, then:
| # | Use Case | Detailed Description | Sequence Diagram |
Paths in the descriptions must exist in the OpenAPI spec (method and path).
### DCP - Strangle
| System | Component | Strangle Process |
# Data Model
(Optional, before the API: schema objects, state machine, processing rules.)
## API Endpoint Request/Response Signatures
Base path, spec location, conventions, then:
| Sr. No | Endpoint Path | HTTP Verb | Endpoint Description | Validation / behaviour |
## Event Specifications
| Event Name | Topic Name | Event Specification |
(Optional: request/response examples, error catalogue.)
# DCP Data Object/Service Dependencies
| # | Data Service Dependency | Data Service Endpoint | Exception Requested | Additional Comments |
# User Interface
Design link, or | Screen | Phase | Main actions |
# Environments
| Application | Environment | Users |
# Compliance Service Requirements
# Infrastructure Requirements
| Resource | Resource Type |
## Database Schemas & Data Structures
## Microservice Container Orchestration Requirements
## Queues and Topics
| Topic Name | Producer App | Consumer App | Use case |
## Storage
# Security & Privacy
## Security
| Security Team Questions | Product/Engineering Response | (the standard ten questions)
## Privacy
| Compliance | Description | Is Applicable? | (rows: N/A, SOC, HIPAA, SOX, Privacy (state laws), NACHA)
## Legal/Compliance
(Further sub-sections such as Roles and Permissions come after Legal/Compliance.)
# Development Plan
## Software Stack / DCP ADR Compliance
### Software Stack
| Tier | Software | Component | New? |
### DCP ADR Compliance
| Key DCP ADRs that impact the design | Impacted System Components |
## Test & QA Plan
| Component | Test Approach |
# Failure Mode Effects Analysis
| Process Step | Potential Failure | Potential Effect | SEV | Potential Cause | Probability | Current Controls | Improvements Required |
# AI Addendum
# Launch Plan
# Appendix
## References
## Documentation Artifacts
Where the OpenAPI spec, data model, rule library, diagrams and coding standards live.

## Diagrams (house style)
- **Component diagram:** users box on the left; dashed DCP region (and PEO or other platforms) with the components; an Auth Sidecar on the API; databases as cylinders; arrows labelled "Step n: …" in red (request / write), green (response / read), blue (publish), purple (subscribe), black (user I/O); a key box explaining the arrow colours, with no "Legend" heading.
- **Sequence diagrams:** title with a rule under it; yellow participant headers with underlined names; dashed lifelines; white activation bars; messages numbered "[n] …" (solid for calls, dashed with open arrow for returns); self-calls as loops; alt / opt frames with guard text in [brackets]; a grey dotted group around the participants of one service.
- One sequence diagram per main use case; minor use cases are described in the table only.
