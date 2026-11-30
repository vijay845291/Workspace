# Work order WO-03: Plan-year setup screen — cohort card and section tabs

| Field | Value |
|---|---|
| Agent | ui-engineer |
| Skill | build-ui (screen change), check-standards |
| Project folder | `C:\Users\Test\Downloads\project-bolt-sb1-jy3cxb7g\BSS` |
| Requested by / date | user (tech lead session), 27-Nov-2026 |

## Goal
The Phase 04 plan-year setup screen starts from the cohort. The left side no longer lists all 17 configuration tables. It shows the setup's **cohort card**. Selecting the cohort opens the configuration **sections as tabs** across the top, and each section's tables become **sub-tabs**. Only one table is visible at a time, so the page stays short. The user chose this layout over a step-by-step wizard.

## Layout (agreed with the user)
```
┌ Cohort ─────────┐ ┌──────────────────────────────────────────────┐
│ ● Q1  TN-III    │ │ Cohort Q1 · plan year 1 Jan 2027 – 31 Dec 2027│
│   1 Jan 2027 –  │ ├──────────────────────────────────────────────┤
│   31 Dec 2027   │ │ Plan year | Rules ② | Bundles | Disability |  │
│   ✓ plan year   │ │           Supplemental                       │
└─────────────────┘ ├──────────────────────────────────────────────┤
                    │ Rule sets 1 · Flags 12 · Configs 8 ·         │
                    │ Carrier rules 5 · Primary links 2            │
                    │ ──────────────────────────────────────────── │
                    │ [New plan year | Current year]        [Add]  │
                    │ ID  Key            Value  Effective  Ends    │
                    └──────────────────────────────────────────────┘
```

## Behaviour
1. **Cohort card(s), left:**
   - one card per cohort row of the setup's quarter (normally one);
   - each card shows the quarter, the exchange and the new plan year's dates;
   - status: "Plan year added" (a cohort plan year is in effect on the plan-year start date) or "Plan year missing";
   - selecting a card makes it the active cohort; the card is highlighted.
2. **Section tabs, top:**
   - Plan year (cohorts, cohort plan years) · Rules · Bundles · Disability & life · Supplemental, from `RESOURCE_GROUPS` (rename the "Cohort" group to "Plan year");
   - every section except Plan year is disabled until the active cohort's new plan year exists (FR-16 comes before FR-17 to FR-19 and rule COH-02);
   - a disabled tab says why in its tooltip and aria text: "Add the cohort's new plan year first".
3. **Table sub-tabs inside a section:**
   - one per table, each with its record count in effect for the new plan year;
   - an issue badge on each section tab with the number of failing or warning rules of that area in the latest stored validation run of the setup: Plan year COH, Rules RUL, Bundles BUN + NAI, Disability & life DIS, Supplemental SUP;
   - no badge when there are no issues or no run yet.
4. **Table area:** keep everything that works today:
   - the New plan year / Current year switch;
   - Add, Change, End and Delete with their confirmations;
   - the bundle plans CSV upload and its results;
   - the add and change modal and the foreign-key option lists.
5. **Remember the place:** the selected section and table live in the URL query parameters, so refresh and back keep them.
6. **Plain wording:**
   - remove the "S" / "S − 1" shorthand from this screen (modal notice, hints, toasts);
   - write "the day before the new plan year starts" and "the start of the new plan year" instead;
   - also check the rest of the UI for the shorthand and fix any you find.

## Inputs
| Key | Path | Notes |
|---|---|---|
| `frontend` | `apps/ui-hw-bss-datasetup` | screen: `src/app/pages/setup/plan-year.ts` + `plan-year.facade.ts`; labels in `src/app/core/labels.ts` |
| standards | `coding-standards.md` | N1 to N9 and the section 10 checklist |
| `prd` | `docs/text/BSS Data Setup - PRD.md` | FR-15 to FR-20, COH, RUL, BUN, NAI, DIS and SUP rules |
| Validation data | `core/api/validation.api.ts` | stored runs and their results by rule ID and area |

## Constraints
- Layering N9: page → facade → API service. The plan-year facade may use the validation API for the badges.
- OnPush, signals, no `any`, keep the light and calm look. No new libraries.
- Do not change the backend. The backend on port 8080 is the pre-DAO build with the same API; do not start, stop or restart it. The dev server is already running on 4200 (PID 17800); reuse it.
- Memory is tight on this machine (4 GB, three Java processes running). If `ng build` runs out of memory, wait and retry rather than killing processes.
- Do not commit.

## Done when
- [ ] The left side shows cohort card(s) only; the sections are tabs and the tables sub-tabs, with counts.
- [ ] Sections after Plan year are disabled, with a reason, until the cohort's new plan year exists.
- [ ] Issue badges come from the latest stored validation run.
- [ ] The section and table survive a page refresh (URL).
- [ ] Every action that worked before still works (add, change, end, delete, CSV upload, view switch).
- [ ] No "S" or "S − 1" shorthand left in the UI.
- [ ] `check-standards ui` reports no MUST violations, and `npx ng build` passes.
- [ ] A browser check on setup #1 (or the setup on 8080) shows the new layout. Screenshots go in the scratchpad.

## Handover

**Done** (ui-engineer, 28-Nov-2026)
- The plan-year setup screen now starts from the cohort card. The sections are tabs and the tables are sub-tabs with record counts. Sections after Plan year stay locked, with a reason, until the cohort's new plan year exists. Issue badges come from the latest stored validation run, and the section and table are kept in the URL.
- Everything that worked before still works. The "S" / "S − 1" shorthand is gone from the whole UI (14 strings in 9 files).

**Outputs**
- `apps/ui-hw-bss-datasetup/src/app/pages/setup/plan-year.ts`: page (smart) component. It holds the layout, reads the `section` and `table` query parameters through router input binding, and keeps the add and change modal, the confirmations and the CSV upload. It adds a prefilled "Add the new plan year" action (cohort, start date and end date of the setup's new plan year).
- `apps/ui-hw-bss-datasetup/src/app/pages/setup/plan-year.facade.ts`: facade, rewritten. On each change it loads the rows of every table in effect on the first day of the new plan year in one `forkJoin`. That one load gives the counts, the cohort status, the foreign-key options and the "New plan year" rows. The "Current year" rows are loaded only when that view is open. It also holds the cohort, section and table selection, the lock, and the latest-run issues (`runs` → `switchMap` → `detail`).
- `apps/ui-hw-bss-datasetup/src/app/pages/setup/cohort-cards.ts`: new presentational component for the cohort cards (inputs and outputs only).
- `apps/ui-hw-bss-datasetup/src/app/pages/setup/section-tabs.ts`: new presentational component for the section tabs. A locked tab uses `aria-disabled`, stays focusable, and gives its reason in a `title` tooltip and in screen-reader text. Badges are red when a rule fails and amber when there are only warnings.
- `apps/ui-hw-bss-datasetup/src/app/core/labels.ts`: `RESOURCE_GROUPS` now has `key`, title "Plan year" and `rulePrefixes` (COH; RUL; BUN + NAI; DIS; SUP). Also new: `SectionKey` and `ResourceGroup`. The `dayBefore` comment is reworded.
- `apps/ui-hw-bss-datasetup/src/styles.css`: the unused `.subnav` styles are replaced by button tabs, `.badge`, `.eyebrow` and `.cohort` card styles, with visible focus outlines.
- Wording ("the day before the new plan year starts" / "the start of the new plan year"): `foundation.facade.ts`, `foundation.ts`, `overview.ts`, `plan-mapping.facade.ts`, `plan-mapping.ts`, `review.ts`, `setup-list.ts` ("Plan year start (S)" is now "First day of the new plan year"), plus the plan-year screen.
- Browser check scripts in the scratchpad `ui-check` folder: `planyear.js` (full action pass, undoes its own data changes) and `badges.js` (badge rendering with a stubbed run detail).
- Screenshots in the same folder: `plan-year-locked.png`, `plan-year-add-modal.png`, `plan-year-rules.png`, `plan-year-bundles-upload.png`, `plan-year-badges-stub.png`.

**How to check**
- `npx ng build` in `apps/ui-hw-bss-datasetup` passes with no errors or warnings.
- Open http://localhost:4200/setups/1/plan-year. Setup #1 has no 2027 cohort plan year, so only Plan year is open. Then try `?section=rules&table=rule-flags`: it falls back to Plan year while the plan year is missing.
- Browser check on setup #1 (`node planyear.js`), against the backend on 8080 and the dev server on 4200 (PID 17800). Both were checked first; neither was started or stopped. Results:
  - The cohort card shows "Plan year missing". Rules, Bundles, Disability & life and Supplemental are locked with the reason "Add the cohort's new plan year first", and clicking one does nothing. The old side list of 17 tables is gone.
  - "Add the new plan year" opens the modal prefilled with cohort 1, 2027-01-01 and 2027-12-31. Saving it unlocks all the sections and the card shows "Plan year added".
  - Rules › Rule flags is in the URL and survives a refresh. Counts: rule sets 1, flags 2, configs 2, carrier rules 1, primaries 0. The view switch shows records in effect on 31 Dec 2026.
  - A rule flag was added, changed and deleted (delete confirmation shown). The End confirmation opened and was cancelled.
  - A bundle plans CSV with an unknown bundle came back as 1 rejected row, with its reason.
  - Back returns to the previous section. No page errors.
- `badges.js`: the real latest run (#3, stage P03) has no COH, RUL, BUN, NAI, DIS or SUP results, so no badges show. With a stubbed run detail (COH-02 fail, RUL-01 warn, BUN-02 warn, NAI-01 fail), the badges show Plan year 1 (red), Rules 1 (amber) and Bundles 2 (red).
- check-standards ui:
  - no `any`;
  - no `HttpClient` or API service in components;
  - every component uses `OnPush`;
  - the only `subscribe` is in `core/calls.ts`, with `takeUntilDestroyed`;
  - effects write only through `untracked`;
  - no TODO or commented-out code.
  No MUST violations.

**Assumptions**
- A1: "Plan year added" means a cohort plan year of the active cohort whose start date is on or before the plan-year start date and whose end date is on or after it, as the work order says. COH-02 in the PRD is stricter: the plan year must run from the plan-year start date to its end. Impact: a plan year that started earlier and runs past the start date unlocks the sections, but COH-02 still fails at phase exit.
- A2: Cohorts are matched to the setup by `openEnrollmentQuarter` only, because the cohort table has no exchange column. The exchange on the card is the setup's exchange. Impact: if cohorts ever become per exchange, the card could show the wrong cohort.
- A3: "Latest stored run" means the run with the latest `startedAt`, whatever its stage or area. A later run limited to another area (for example PLANS) hides the badges. Impact: badges can disappear after an unrelated run.
- A4: Record counts are the rows the "New plan year" view shows. Tables without dates count all their rows; for example, cohort plan years counts 2026 as well. Impact: wording only.
- A5: The active cohort is not kept in the URL (normally there is one cohort). Impact: with two cohorts, a refresh selects the first one again.

**Questions**
- [Nice to know] Should a setup with no cohort for its quarter (COH-01) also get a primary "Add cohort" action like the plan year has? For now the card says "No cohort for Q1 yet. Add it under Plan year › Cohorts." Impact: small.

**Found outside this task (not fixed)**
- UX, shared toasts: the bottom-right toast covers the Change and Delete buttons of the last table row for a few seconds after a save. In the browser check a mouse click landed on the toast instead of the button (found by the script; a person would have to wait). Suggested fix: move toasts to the top right, or reserve space at the bottom.
- Setup shell, "Go to the first issue" (`setup-shell.ts` `goFix` → `tabOfRule`): it opens the plan-year tab but not the section of the rule. It could pass `?section=` (COH → plan-year, RUL → rules, and so on) now that the screen reads it.
- API gap (low priority, for the backend-engineer): there is no endpoint that returns record counts per configuration table, so the screen loads all 17 tables' rows to count them (17 small GETs per change). A `GET /config-resources/counts?setupRequestId=&asOf=` would make that one call.

**Data note**
The browser check added and then deleted, on setup #1 in local H2: two cohort plan years (ids 2 and 3) and two rule flags (ids 100 and 101). The final state matches the start (`cohort-plan-years` has only the 2026 row; no WO03_CHECK flag). Audit entries for those changes remain, and the ids are used up. No validation run was stored.

**Patterns used**
Facade (signals state, workflow guard for the section lock), smart and presentational split (CohortCards, SectionTabs), Adapter (API rows to `CohortCard`, `SectionTab` and `TableTab` view models), URL as the single source of truth for the place (router input binding), and `switchMap` for the latest-run lookup.

**Next**
1. Tech lead: record A1 to A5 and the "Add cohort" question in `questions.md`.
2. ui-engineer: the `goFix` deep link to the rule's section, and moving the toasts.
3. backend-engineer (optional): the counts endpoint.
