# <Project name> – Complex E2E Solution

TriNet house pattern (Confluence "Complex E2E Solution" page). Keep the section order and table columns below; the examples in `paths.house_style_examples` show finished pages (Census to Quote V2 is the fullest).
Sections are not numbered. Fill every cell from the PRD and confirmed facts; write "To be added" where a name or ID is not known, never a guess.

| Page Version | YYYY.MM.DD (what changed) |
|---|---|
| Primary Author | |
| Document Contributors | |
| Related documents | <PRD> · <TDD> |

Table of Contents (Word TOC field, levels 1–2)

# Overview
| | |
|---|---|
| Problem Statement | What is wrong today, for whom, how often; the legacy constraints that force the change |
| Impact | The measurable targets (copy the PRD success measures; a target not yet agreed says so with its open item) |
| Solution Hypothesis | "If <change>, then <measurable result>" |
| Solution | The solution in one paragraph: components, data source, how users work, how it goes live |
| Roadmap | Numbered increments, pilot, rollout, retirement of legacy |
| Project Tracking | Jira epics |
| Target Platform | Runtime, UI, API, database, messaging, storage, auth, monitoring |
| ServiceNow PRJ # | |

# Team
| Role | Name |
|---|---|
| Value Stream Lead · Sub-stream Lead · Product Leader · Engineering Leader / Manager · Design Leader · Enterprise Architect · Product Legal Counsel · Business Advisory · Agile Release Train Engineer / Domain Coach · Program / Project Manager · Product Manager / Product Owner · Technical Lead / Solution Architect · Scrum Lead · Scrum Dev Team · UX Researcher · UX Writer · UX Designer · Primary Author (one row each) | |

# Solution Approach
## Approvers
| Approver role | Name |
|---|---|
Optionally above the table: "End to End Approver: <name>" and "End to End Acknowledgers: <names>".

## Non-Functional Requirements
One line each: Security · Scale · Resiliency · Extensibility · Maintainability · Manageability · Audit · Disaster Recovery · SLA.
For a larger solution, group them as Census to Quote does: Performance and scalability · Quality and user experience · Reliability and recovery · Security, privacy and audit · Maintainability and operations.

## Business, Platform, and Technical Capabilities
| Capability | How the capability changes |
|---|---|

## Conceptual Solution
One paragraph: who uses it, what it does, where the data lives. Then the conceptual diagram, then:
| Component | Responsibility |
|---|---|

## Alternative Analysis
One intro sentence naming the decisions. One table per decision:
| Criterion | A · <option> | B · <option> | C · <option> |
|---|---|---|---|
| … criteria rows … | | | |
| Disposition | RECOMMENDED. <reason> | Rejected. <reason> | Rejected. <reason> |

## Logical Solution
For each flow (current state, future state, and any flow worth its own view): a one-line lead-in, the diagram, and its numbered steps explained under it.
Process content from the E2E skill (phases P-nn, states, exception paths E-nn) goes here as sub-sections when the project keeps no separate process document.
Then:
| Logical component | APM name / # | Data service exception | Team owner | Sourcing option | Usage |
|---|---|---|---|---|---|

Optional sub-sections used by recent pages: Data Ownership · Automated Validation · Transition / Legacy Exit · Risks and Mitigations (Risk | Impact | Likelihood | Mitigation | Owner).

# Resources
- <PRD>, <TDD>, key source files
- Value Stream Ways of Working / Requirements Artifact Standards
- AI-ML Intake Questionnaire (say "not applicable" when there is no AI/ML)
- Business Relationship Management Engagement for New Software Licenses (Buy) (say "not applicable" when nothing is bought)

## Diagrams (house style)
- **Conceptual:** person icons for the user groups on top; one large rounded box with the capability boxes; an inner dashed "Automated Services" box; data stores as cylinders below; external source on the left, consumers on the right.
- **Logical current / future state:** grey title bar; dashed platform regions (DCP, PEO, …) with their names; plain white boxes with dark borders; numbered circles on the arrows (yellow = new integration, blue = existing); a key box explaining the symbols, with no "Legend" heading; numbered steps panel under the diagram.
- Plain draw.io look: no gradients or shadows, black text, Helvetica/Arial. Draw from a script (SVG, rendered to PNG at 2x) so the images can be regenerated.
