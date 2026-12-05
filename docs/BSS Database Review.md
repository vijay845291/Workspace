# BSS setup database: v29 → v4 changes

| | |
|---|---|
| **Current model** | v29 (`BSS Master Setup Final.sql` / the v29 DBML): 25 tables |
| **Proposed model** | `BSS Master Setup v4.dbml`: 37 tables (30 business tables + 7 setup-workflow tables). `BSS Master Setup v4.sql` is the same model as MySQL DDL. |
| **Status** | Proposal. All design decisions are taken (section 3); four column details need a yes/no (section 12). Nothing changes in the database until the model is confirmed. |
| **Last updated** | 2026-12-05 (D-39: BPL snapshots in the database, table `bpl_snapshot`; D-40: setup_request trimmed to 21 columns) |

---

## 1. Summary of the changes

| Change | Count | Tables |
|---|---|---|
| Unchanged name, columns or keys changed | 22 | all other existing tables (section 7) |
| Renamed | 2 | `offering_benefit_plan_regions` → `offering_benefit_plan_region`; `bundle_life_disability_default_plan` → `bundle_default_plan` |
| Split / replaced | 1 | `offering_base_benefit_plan_mapping` → `base_benefit_plan` + `base_benefit_plan_member` |
| New business tables | 6 | `benefit_plan`, `base_benefit_plan`, `base_benefit_plan_member`, `bpl_carrier`, `state`, `region` |
| New setup-workflow tables | 7 | `renewal_window`, `setup_request`, `bpl_snapshot`, `audit_log`, `validation_rule`, `validation_run`, `validation_result` |
| Removed without replacement | 0 | — |

**Rules that now hold for every table**
- **Primary key:** each table has a numeric `id`. Every `id` is generated (AUTO_INCREMENT); migrated rows keep their existing ids.
- **Foreign keys:** every foreign key is a numeric `<table>_id`. No foreign key uses a text code any more.
- **Audit columns:** `created_by` and `created_at` are NOT NULL.
- **Dates:** every dated table has `effective_date` and `end_date` (default 9999-12-31), with the rule `end_date >= effective_date`.
- **Flags:** `is_*` flags are NOT NULL with default `false`.

**Why:** in v29 the plan tables were keyed by text, so five tables that point to a plan had no foreign key. "Base plan" had no table of its own, and several facts were stored twice, which the application had to keep in step. Section 11 lists the problems.

---

## 2. How the model fits together

```
bundle (STATIC | CUSTOM | FULL_EXCHANGE)        cohort (= quarter) ─ cohort_plan_year
      \                                          │
       \                       offering_rule_set (several per quarter) ─ flags · configs · carrier rules ─ primaries
        \                                       │
         └──────────────── cohort_bundle (bundle + quarter + rule set)
                              ├─ bundle_plan ─ base_benefit_plan ─ base_benefit_plan_member ─ benefit_plan
                              ├─ bundle_default_plan (life / disability defaults) ─ benefit_plan
                              ├─ bundle_disability_option ─ disability_option ─ disability_option_plan ─ benefit_plan
                              ├─ naics_default_bundle
                              └─ benefit_supplement_excess_option · benefit_supplement_voluntary_plan_type

benefit_plan (plan code, all quarters) ─ offering_benefit_plan_region · base_benefit_plan_member
   └─ offering_benefit_plan (the plan in one cohort) ─ offering_benefit_plan_name
offering_carrier ─ bpl_carrier · offering_carrier_name · offering_carrier_availability
renewal_window / setup_request ─ exchange bundle + cohort + plan year
```

**Reading the flow**
- **Bundle:** everything offered is a bundle. An exchange such as TN-III is a `FULL_EXCHANGE` bundle.
- **Cohort:** the cohort is the open enrollment quarter.
- **Rule sets:** a quarter has several rule sets, for example one for the exchange bundle and one for custom bundles.
- **Cohort bundle:** "this bundle, in this quarter, under this rule set".
- **Everything else hangs off the cohort bundle:** bundle plans, life and disability, defaults, NAICS and supplements.

---

## 3. Decisions taken

| # | Topic | Decision |
|---|---|---|
| 1 | Plan and carrier names | Keep `name` on `offering_benefit_plan` and `offering_carrier` as the latest name. The history tables keep every name with its dates (option B). |
| 2 | Primary carrier | `carrier_rule.is_primary_carrier` marks a primary carrier, and not every carrier is primary. `carrier_rule_primary` links a secondary rule to a primary one. |
| 3 | Regions and base plans across quarters | Shared across all quarters, through `benefit_plan` (the plan code). They are not linked to a quarter for now. |
| 4 | Dependent and HSA | Dependent (`DEP`) is a plan type and stays in `benefit_type`. HSA is a plan category (`plan_category_code`) and is removed from `benefit_type`. |
| 5 | Carrier id | `offering_carrier.id` stays the legacy portfolio id. New carriers are numbered above it. |
| 6 | Names | Keep the `benefit_supplement_` prefix and `carrier_rule.rule`. Rename `offering_benefit_plan_regions` → `offering_benefit_plan_region` and `bundle_life_disability_default_plan` → `bundle_default_plan`. |
| 7 | Bundle types | `bundle_type` is `STATIC`, `CUSTOM` or `FULL_EXCHANGE`. Every existing bundle migrates as `FULL_EXCHANGE`. |
| 8 | Quarters | Quarter codes are never shared between exchanges, so the cohort is keyed by quarter alone. No exchange or quarter table. |
| 9 | Lookup tables | `benefit_type`, `bpl_carrier`, `state` and `region`. State is loaded once; regions are added automatically by the BPL load (BPL stays the source). NAICS and plan category stay plain columns with a fixed type and a check. |
| 10 | Bundle content | Bundle plans, life/disability defaults, bundle disability options, NAICS defaults and both supplement tables point to `cohort_bundle`. |
| 11 | Base plans | Split into `base_benefit_plan` and `base_benefit_plan_member`. A base plan has dates (it can retire), and its description is changed in place (rarely, every few years). |
| 12 | BPL snapshots (D-39, 2026-12-05) | The BPL response of every load and re-pull is kept in the database in `bpl_snapshot`, stored exactly as received with its SHA-256, in the same transaction as the load. No files and no S3. `setup_request.bpl_payload_location` is removed; `bpl_pulled_at` and `bpl_payload_sha256` stay on the setup as the latest pull. |
| 13 | setup_request columns (D-40, 2026-12-05) | Only what is not stored elsewhere stays. One `status_reason` replaces `return_reason` and `failure_cause` (earlier reasons are in `audit_log`). Removed: `returned_to_phase` (equals `current_phase` while RETURNED), `bpl_pulled_at` and `bpl_payload_sha256` (the latest `bpl_snapshot` row), `validation_report` and `reconciliation_report` (the latest FULL and ACTIVATION runs), `renewal_window_id` (never read; the scope identifies the window) and `attempt_no` (in the phase history). `validation_result` gains `expected` and `actual`, so a stored run is a complete report. 29 columns → 21. |

---

## 4. Table map: v29 → v4

| v29 table | v4 table | What happened |
|---|---|---|
| `cohort` | `cohort` | Columns added (`sequence`, `name`); quarter made unique |
| `cohort_plan_year` | `cohort_plan_year` | Unique key added |
| `offering_rule_set` | `offering_rule_set` | `name` added; several rule sets per quarter |
| `offering_rule_flag` | `offering_rule_flag` | `rule_value` NOT NULL; unique key added |
| `offering_rule_config` | `offering_rule_config` | `value_type` added; unique key added |
| `carrier_rule` | `carrier_rule` | Benefit type and HQ state now by id; flags NOT NULL |
| `carrier_rule_primary` | `carrier_rule_primary` | Audit columns only |
| `benefit_supplement_excess_option` | `benefit_supplement_excess_option` | **Re-pointed:** rule set → cohort bundle |
| `benefit_supplement_voluntary_plan_type` | `benefit_supplement_voluntary_plan_type` | **Re-pointed:** rule set → cohort bundle; benefit type now by id |
| `bundle` | `bundle` | `bundle_type` becomes an enum; `code` added |
| `cohort_bundle` | `cohort_bundle` | Unique key added (one rule set per bundle per quarter) |
| `bundle_plan` | `bundle_plan` | **Re-pointed:** bundle → cohort bundle; base plan code → `base_benefit_plan_id`; carrier and benefit type removed |
| `bundle_life_disability_default_plan` | **`bundle_default_plan`** | **Renamed and re-pointed:** bundle → cohort bundle; plan code → `benefit_plan_id`; benefit type removed |
| `bundle_disability_option` | `bundle_disability_option` | **Re-pointed:** bundle → cohort bundle |
| `naics_default_bundle` | `naics_default_bundle` | `naics_code` `varchar(6)`; unique key added |
| `disability_option` | `disability_option` | Region now by id; `display_sequence` → `display_order`; flags NOT NULL |
| `disability_option_plan` | `disability_option_plan` | Plan code → `benefit_plan_id`; benefit type removed; dates added |
| `offering_carrier` | `offering_carrier` | `bpl_carrier` text → `bpl_carrier_id` |
| `offering_carrier_name` | `offering_carrier_name` | `id` added (was a composite key) |
| `offering_carrier_availability` | `offering_carrier_availability` | State now by id; unique key added |
| `offering_benefit_plan` | `offering_benefit_plan` | **Re-keyed:** `id` instead of code + quarter; plan code → `benefit_plan_id`; quarter → `cohort_id`; situs → `situs_state_id` |
| `offering_benefit_plan_name` | `offering_benefit_plan_name` | **Re-keyed:** `id`; points to the plan by id; `end_date` added |
| `offering_benefit_plan_regions` | **`offering_benefit_plan_region`** | **Renamed and re-pointed:** plan code → `benefit_plan_id`; region and sub-region text → `region_id` |
| `offering_base_benefit_plan_mapping` | **`base_benefit_plan` + `base_benefit_plan_member`** | **Split** (section 5.2) |
| `benefit_type` | `benefit_type` | **Re-keyed:** `id`; code becomes `code` (unique); `mapped_benefit_type_id` added |
| — | **`benefit_plan`** | New (section 5.1) |
| — | **`bpl_carrier`** | New (section 5.3) |
| — | **`state`**, **`region`** | New (section 5.4) |
| — | **`renewal_window`, `setup_request`, `audit_log`, `validation_rule`, `validation_run`, `validation_result`** | New setup-workflow tables (section 8) |

---

## 5. How tables were split

### 5.1 The plan: `offering_benefit_plan` → `benefit_plan` + `offering_benefit_plan`
**v29:** one table keyed by (`offering_benefit_plan_code`, `open_enrollment_quarter`), two text columns. Regions, base mappings, bundle defaults and disability option plans held only the plan code, so they could not have a foreign key. A plan code alone isn't unique, because two quarters can share it.

**v4:**

| Table | One row per | Holds |
|---|---|---|
| `benefit_plan` (new) | plan code (all quarters) | `id`, `plan_code` (unique) |
| `offering_benefit_plan` | plan code **in one cohort** | `id`, `benefit_plan_id`, `cohort_id`, `name` (latest), benefit type, category, carrier, situs, associated plan, flags, `setup_request_id`, dates; unique (`benefit_plan_id`, `cohort_id`) |

**What points where now**

| Points to `benefit_plan` (shared by all quarters) | Points to `offering_benefit_plan` (per quarter) |
|---|---|
| `offering_benefit_plan_region` | `offering_benefit_plan_name` |
| `base_benefit_plan_member` | `offering_benefit_plan.associated_plan_id` (self) |
| `bundle_default_plan` | |
| `disability_option_plan` | |

### 5.2 The base plan mapping: `offering_base_benefit_plan_mapping` → `base_benefit_plan` + `base_benefit_plan_member`
**v29:** each row mixed three things:
- **the base plan:** base code, carrier, base description
- **its membership:** which regional plan belongs to it, with dates
- **a copy of the regional plan's name** (`offering_plan_description`)

There was no row per base plan, so `bundle_plan` pointed to the base plan by text (code + carrier) with no foreign key.

**v4:**

| v29 column | Goes to |
|---|---|
| `base_benefit_plan_code` | `base_benefit_plan.base_plan_code` |
| `offering_carrier_id` | `base_benefit_plan.offering_carrier_id` |
| `base_plan_description` | `base_benefit_plan.description` (once per base plan) |
| `offering_benefit_plan_code` | `base_benefit_plan_member.benefit_plan_id` (foreign key) |
| `offering_plan_description` | dropped: it is the plan's name, already in `offering_benefit_plan.name` |
| `effective_date`, `end_date` | `base_benefit_plan_member` (membership dates) |
| PK (base code, plan code, date) | `id` on both tables; unique (`base_benefit_plan_id`, `benefit_plan_id`, `effective_date`) |

- **`base_benefit_plan` also has its own dates:** a base plan can retire (end date S − 1). Its description is changed on the same row (every few years), so it keeps its `id` and bundle plans stay linked. The audit log keeps the old description.
- **The unique key is (`base_plan_code`, `offering_carrier_id`, `effective_date`)**, so a retired base code can return later as a new row.
- **`bundle_plan.base_benefit_plan_id` is now a real foreign key.**

### 5.3 The BPL carrier: `offering_carrier.bpl_carrier` → `bpl_carrier`
**v29:** `offering_carrier.bpl_carrier` held the company-level BPL carrier as free text (e.g. "Kaiser Permanente" on each Kaiser region). Offering carriers were matched to BPL by that text.

**v4:**
- **New table `bpl_carrier`** (`id`, `name` unique).
- **`offering_carrier.bpl_carrier_id`** points to it.
- **Benefit:** a BPL rename changes one row, and a typo can't create a second "Kaiser".

### 5.4 State and region: text columns → `state` and `region` tables
**v29:** states were text in three tables, with three different lengths:
- `offering_benefit_plan.situs` `varchar(8)`
- `carrier_rule.hq_state_code` `varchar(4)`
- `offering_carrier_availability.state_code` `varchar(6)`

Regions were two loose text columns (`region`, `sub_region`) on the plan-region table, plus `disability_option.region`. Nothing linked a region to its state or a sub-region to its region.

**v4:**

| Table | Columns | Notes |
|---|---|---|
| `state` (new) | `id`, `code char(2)` unique, `name` | Loaded once: 50 states, DC and territories. Screens can show "California (CA)". |
| `region` (new) | `id`, `state_id` → state, `parent_region_id` → region, `code`, `name`; unique (`state_id`, `code`) | A sub-region is a region with a parent (e.g. SF under CA-N). **BPL stays the source:** the BPL load adds any region it hasn't seen, like new benefit types, so nobody maintains the list by hand. |

**Pointing**

| v29 column | v4 column |
|---|---|
| `offering_benefit_plan.situs` | `situs_state_id` → `state` |
| `carrier_rule.hq_state_code` | `hq_state_id` → `state` |
| `offering_carrier_availability.state_code` | `state_id` → `state` |
| `offering_benefit_plan_regions.region`, `.sub_region` | `offering_benefit_plan_region.region_id` → `region` (the sub-region if there is one; its parent is the region) |
| `disability_option.region` | `region_id` → `region` |

**What this makes possible:**
- **No bad codes:** an unknown state or region code is refused.
- **New checks become possible**, for example that a plan's regions belong to its situs state.

---

## 6. Foreign keys: old pointing → new pointing

| Table.column (v4) | v29 pointed to | v4 points to |
|---|---|---|
| `benefit_supplement_excess_option.cohort_bundle_id` | `offering_rule_set.id` (via `offering_rule_set_id`) | `cohort_bundle.id` |
| `benefit_supplement_voluntary_plan_type.cohort_bundle_id` | `offering_rule_set.id` (via `offering_rule_set_id`) | `cohort_bundle.id` |
| `benefit_supplement_voluntary_plan_type.benefit_type_id` | `benefit_type.benefit_type_code` (text) | `benefit_type.id` |
| `carrier_rule.benefit_type_id` | `benefit_type.benefit_type_code` (text) | `benefit_type.id` |
| `carrier_rule.hq_state_id` | no FK (text `hq_state_code`) | `state.id` |
| `bundle_plan.cohort_bundle_id` | `bundle.id` (via `bundle_id`) | `cohort_bundle.id` |
| `bundle_plan.base_benefit_plan_id` | no FK (free-text `base_benefit_plan_code`) | `base_benefit_plan.id` |
| `bundle_default_plan.cohort_bundle_id` | `bundle.id` (via `bundle_id`) | `cohort_bundle.id` |
| `bundle_default_plan.benefit_plan_id` | no FK (text `offering_benefit_plan_code`) | `benefit_plan.id` |
| `bundle_disability_option.cohort_bundle_id` | `bundle.id` (via `bundle_id`) | `cohort_bundle.id` |
| `disability_option_plan.benefit_plan_id` | no FK (text `offering_benefit_plan_code`) | `benefit_plan.id` |
| `disability_option.region_id` | no FK (text `region`) | `region.id` |
| `offering_carrier.bpl_carrier_id` | no FK (free-text `bpl_carrier`) | `bpl_carrier.id` |
| `offering_carrier_availability.state_id` | no FK (text `state_code`) | `state.id` |
| `offering_benefit_plan.benefit_plan_id` | — (plan code was part of the key) | `benefit_plan.id` |
| `offering_benefit_plan.cohort_id` | no FK (text `open_enrollment_quarter`) | `cohort.id` |
| `offering_benefit_plan.benefit_type_id` | `benefit_type.benefit_type_code` (text) | `benefit_type.id` |
| `offering_benefit_plan.associated_plan_id` | (code + quarter) → `offering_benefit_plan` (text pair) | `offering_benefit_plan.id` |
| `offering_benefit_plan.setup_request_id` | — | `setup_request.id` (new) |
| `offering_benefit_plan.situs_state_id` | no FK (text `situs`) | `state.id` |
| `offering_benefit_plan_name.offering_benefit_plan_id` | (code + quarter) → `offering_benefit_plan` (text pair) | `offering_benefit_plan.id` |
| `offering_benefit_plan_region.benefit_plan_id` | no FK (text `offering_benefit_plan_code`) | `benefit_plan.id` |
| `offering_benefit_plan_region.region_id` | no FK (text `region`, `sub_region`) | `region.id` |
| `base_benefit_plan.offering_carrier_id` | (was on the mapping row) | `offering_carrier.id` |
| `base_benefit_plan_member.base_benefit_plan_id` | — | `base_benefit_plan.id` |
| `base_benefit_plan_member.benefit_plan_id` | no FK (text `offering_benefit_plan_code`) | `benefit_plan.id` |
| `benefit_type.mapped_benefit_type_id` | — | `benefit_type.id` (BPL type → BSS type) |
| `region.state_id` | — | `state.id` (new table) |
| `region.parent_region_id` | — | `region.id` (sub-region → region) |

**Unchanged foreign keys:**
- `cohort_plan_year.cohort_id`
- `offering_rule_set.cohort_id`
- `offering_rule_flag.offering_rule_set_id`
- `offering_rule_config.offering_rule_set_id`
- `carrier_rule.offering_rule_set_id`
- `carrier_rule.offering_carrier_id`
- `carrier_rule_primary.carrier_rule_id`
- `carrier_rule_primary.primary_carrier_rule_id`
- `cohort_bundle.cohort_id`
- `cohort_bundle.bundle_id`
- the composite `cohort_bundle (offering_rule_set_id, cohort_id) → offering_rule_set (id, cohort_id)`. It is kept, so a bundle's rule set must belong to the same quarter.
- `naics_default_bundle.cohort_bundle_id`
- `disability_option_plan.disability_option_id`
- `bundle_disability_option.disability_option_id`
- `offering_carrier_name.offering_carrier_id`
- `offering_carrier_availability.offering_carrier_id`
- `offering_benefit_plan.offering_carrier_id`

---

## 7. Column changes, table by table

Two changes apply to every table and are not repeated below:
- **Generated ids:** `id` becomes AUTO_INCREMENT.
- **Required audit columns:** `created_by` and `created_at` become NOT NULL.

| Table | Added | Removed | Changed | Unique key added |
|---|---|---|---|---|
| `cohort` | `sequence int NOT NULL` (order of quarters in the exchange), `name varchar(100)` | — | `open_enrollment_quarter` now UNIQUE | (`open_enrollment_quarter`) |
| `cohort_plan_year` | — | — | — | (`cohort_id`, `start_date`) |
| `offering_rule_set` | `name varchar(100) NOT NULL` (e.g. "Exchange rules") | — | — | (`cohort_id`, `name`, `effective_date`) |
| `offering_rule_flag` | — | — | `rule_value` NOT NULL DEFAULT false | (`offering_rule_set_id`, `rule_key`, `effective_date`) |
| `offering_rule_config` | `value_type varchar(10) NOT NULL DEFAULT 'STRING'` (STRING, NUMBER, BOOLEAN, DATE) | — | — | (`offering_rule_set_id`, `config_key`, `effective_date`) |
| `carrier_rule` | `benefit_type_id bigint NOT NULL`, `hq_state_id bigint` | `benefit_type_code`, `hq_state_code` | `is_plan_deselection_available`, `is_primary_carrier` NOT NULL DEFAULT false | (`offering_rule_set_id`, `offering_carrier_id`, `benefit_type_id`, `effective_date`) |
| `carrier_rule_primary` | — | — | — | (existing key kept) |
| `benefit_supplement_excess_option` | `cohort_bundle_id bigint NOT NULL` | `offering_rule_set_id` | `option_code` NOT NULL | (`cohort_bundle_id`, `option_code`, `effective_date`) |
| `benefit_supplement_voluntary_plan_type` | `cohort_bundle_id bigint NOT NULL`, `benefit_type_id bigint` | `offering_rule_set_id`, `benefit_type_code` | — | (`cohort_bundle_id`, `display_order`, `effective_date`) |
| `bundle` | `code varchar(10) UNIQUE` (exchange code on FULL_EXCHANGE bundles) | — | `bundle_type` `varchar(255)` → enum STATIC / CUSTOM / FULL_EXCHANGE, NOT NULL | (`code`), (`name`, `effective_date`) |
| `cohort_bundle` | — | — | — | (`cohort_id`, `bundle_id`, `effective_date`) |
| `bundle_plan` | `cohort_bundle_id bigint NOT NULL`, `base_benefit_plan_id bigint NOT NULL` | `bundle_id`, `offering_carrier_id`, `base_benefit_plan_code`, `benefit_type_code` (carrier and type come from the base plan) | — | (`cohort_bundle_id`, `base_benefit_plan_id`, `effective_date`) |
| `bundle_default_plan` (was `bundle_life_disability_default_plan`) | `cohort_bundle_id bigint NOT NULL`, `benefit_plan_id bigint NOT NULL` | `bundle_id`, `benefit_type_code` (from the plan), `offering_benefit_plan_code` | — | (`cohort_bundle_id`, `benefit_plan_id`, `effective_date`) |
| `bundle_disability_option` | `cohort_bundle_id bigint NOT NULL` | `bundle_id` | — | (`cohort_bundle_id`, `disability_option_id`, `effective_date`) replaces (`bundle_id`, …) |
| `naics_default_bundle` | — | — | `naics_code` `varchar(80)` → `varchar(6)` | (`cohort_bundle_id`, `naics_code`, `effective_date`) |
| `disability_option` | `region_id bigint`, `display_order int` | `region`, `display_sequence bigint` (renamed) | `description` NOT NULL; `is_standalone` NOT NULL DEFAULT false | — |
| `disability_option_plan` | `benefit_plan_id bigint NOT NULL`, `effective_date`, `end_date` | `benefit_type_code` (from the plan), `offering_benefit_plan_code` | `is_employee_paid`, `is_primary_plan`, `is_tax_free` NOT NULL DEFAULT false | (`disability_option_id`, `benefit_plan_id`, `effective_date`) |
| `offering_carrier` | `bpl_carrier_id bigint NOT NULL` | `bpl_carrier varchar(255)` (moved to `bpl_carrier`) | — | — |
| `offering_carrier_name` | `id bigint PK` | — | PK (`offering_carrier_id`, `effective_date`) → `id` | (`offering_carrier_id`, `effective_date`) |
| `offering_carrier_availability` | `state_id bigint NOT NULL` | `state_code` | `postal_code` `varchar(12)` → `varchar(10)` and nullable; `county` nullable (see 12.1) | (`offering_carrier_id`, `state_id`, `postal_code`, `county`, `effective_date`) |
| `offering_benefit_plan` | `id bigint PK`, `benefit_plan_id`, `cohort_id`, `benefit_type_id`, `situs_state_id` (all NOT NULL), `associated_plan_id`, `setup_request_id` | `offering_benefit_plan_code` (→ `benefit_plan.plan_code`), `open_enrollment_quarter` (→ `cohort_id`), `benefit_type_code`, `associated_offering_benefit_plan_code`, `situs` | PK (code, quarter) → `id`; `is_widely_available`, `is_bundle_exclusive` NOT NULL DEFAULT false; `name` kept (latest name) | (`benefit_plan_id`, `cohort_id`) |
| `offering_benefit_plan_name` | `id bigint PK`, `offering_benefit_plan_id bigint NOT NULL`, `end_date` | `offering_benefit_plan_code`, `open_enrollment_quarter` | PK (code, quarter, date) → `id` | (`offering_benefit_plan_id`, `effective_date`) |
| `offering_benefit_plan_region` (was `…_regions`) | `benefit_plan_id bigint NOT NULL`, `region_id bigint NOT NULL` | `offering_benefit_plan_code`, `region`, `sub_region` | `is_mandatory` DEFAULT false | (`benefit_plan_id`, `region_id`, `effective_date`) |
| `benefit_type` | `id bigint PK`, `code varchar(10) NOT NULL UNIQUE`, `display_order int`, `mapped_benefit_type_id` | `benefit_type_code` (→ `code`), `display_sequence` (→ `display_order`) | PK code → `id` | (`code`) |

---

## 8. New tables

| Table | Columns (besides audit) | Keys |
|---|---|---|
| `benefit_plan` | `id`, `plan_code varchar(24)` | PK `id`; unique `plan_code` |
| `base_benefit_plan` | `id`, `base_plan_code varchar(32)`, `offering_carrier_id`, `description`, `effective_date`, `end_date` | PK `id`; FK carrier; unique (`base_plan_code`, `offering_carrier_id`, `effective_date`) |
| `base_benefit_plan_member` | `id`, `base_benefit_plan_id`, `benefit_plan_id`, `effective_date`, `end_date` | PK `id`; FK base plan, FK benefit plan; unique (`base_benefit_plan_id`, `benefit_plan_id`, `effective_date`) |
| `bpl_carrier` | `id`, `name varchar(255)` | PK `id`; unique `name` |
| `state` | `id`, `code char(2)`, `name` | PK `id`; unique `code` |
| `region` | `id`, `state_id`, `parent_region_id`, `code`, `name` | PK `id`; FK state, FK parent region; unique (`state_id`, `code`) |
| `renewal_window` | `id`, `exchange_bundle_id`, `cohort_id`, `plan_year`, `open_date`, `close_date` | FK bundle, FK cohort; unique (`exchange_bundle_id`, `cohort_id`, `plan_year`) |
| `setup_request` | `id`, `exchange_bundle_id`, `cohort_id`, plan year, plan-year start and end dates, status, phase, `status_reason`, going-away list and load summary (JSON), approval stamps and fingerprint, activation and completion times, `open_key` | FK bundle, cohort; unique `open_key` (one open setup per scope) |
| `bpl_snapshot` | `id`, `setup_request_id`, `pulled_at`, `payload_sha256`, `payload` (text, as received) | FK setup request; unique (`setup_request_id`, `pulled_at`); insert-only (D-39) |
| `audit_log` | `id`, `setup_request_id`, table, key, action, old and new value (JSON), actor, role, time | FK setup request |
| `validation_rule` | `id`, `rule_id`, `version`, area, title, fix hint, severity, stages, kind, `sql_text`, owner, status, approval stamps | unique (`rule_id`, `version`) |
| `validation_run` | `id`, `setup_request_id`, trigger, stage, area, who, when, outcome, counts | FK setup request |
| `validation_result` | `id`, `run_id`, `validation_rule_id`, severity, result, row count, sample rows (JSON), expected, actual, message, duration | FK run, FK the exact rule version |

The six workflow tables came from `BSS Setup Workflow Additions V3.sql`; `bpl_snapshot` was added by D-39. In v4 they point to the exchange bundle and the cohort, not to text exchange and quarter codes.

---

## 9. Where removed data goes

| Removed column | Now held in |
|---|---|
| `offering_benefit_plan.offering_benefit_plan_code` | `benefit_plan.plan_code` (via `benefit_plan_id`) |
| `open_enrollment_quarter` on the plan and plan-name tables | `cohort.open_enrollment_quarter` (via `cohort_id` / the plan) |
| every `benefit_type_code` foreign key | `benefit_type.code` (via `benefit_type_id`) |
| `bundle_plan.offering_carrier_id`, `bundle_plan.benefit_type_code` | the base plan (`base_benefit_plan.offering_carrier_id`) and the plans of its members |
| `bundle_plan.base_benefit_plan_code` | `base_benefit_plan.base_plan_code` (via `base_benefit_plan_id`) |
| `bundle_default_plan.benefit_type_code`, `disability_option_plan.benefit_type_code` | the plan's benefit type |
| `offering_base_benefit_plan_mapping.offering_plan_description` | `offering_benefit_plan.name` |
| `offering_carrier.bpl_carrier` | `bpl_carrier.name` (via `bpl_carrier_id`) |
| `bundle_id` on bundle plans, defaults, disability options | `cohort_bundle.bundle_id` (via `cohort_bundle_id`) |
| `offering_rule_set_id` on the two supplement tables | `cohort_bundle.offering_rule_set_id` (via `cohort_bundle_id`) |
| `display_sequence` | `display_order` (renamed) |
| `offering_benefit_plan.situs`, `carrier_rule.hq_state_code`, `offering_carrier_availability.state_code` | `state.code` (via `situs_state_id`, `hq_state_id`, `state_id`) |
| `offering_benefit_plan_regions.region`, `.sub_region`, `disability_option.region` | `region.code` (via `region_id`; a sub-region's parent is its region) |

---

## 10. Plain columns instead of lookup tables

State and region now have tables (5.4). These stay plain columns:

| Column | Type in v4 | Checked by |
|---|---|---|
| `naics_code` | `varchar(6)` | rule NAI-02 (2–6 digits) |
| `plan_category_code` | `varchar(10)` | allowed list: HMO, PPO, EPO, POS, HSA, DPPO, DHMO … |
| `offered_group_type_code`, `restriction` | `varchar` | list to be confirmed |

---

## 11. Problems in v29 that these changes fix

| # | Problem in v29 | Severity | Fixed by |
|---|---|---|---|
| 1 | Plans keyed by two text columns; five plan references without a foreign key | High | 5.1, section 6 |
| 2 | No base plan table; bundle plans point to free text ("the app checks the base plan") | High | 5.2 |
| 3 | Bundle content attached to the bundle, so it can't differ per quarter or rule set | High | `cohort_bundle_id` (section 6) |
| 4 | Missing unique constraints: duplicate cohorts, rule keys, carrier rules, bundle names, NAICS defaults allowed | High | section 7, last column |
| 5 | Ids not generated | Medium | AUTO_INCREMENT |
| 6 | Facts stored twice (carrier and type on bundle plans and mappings; plan name on the mapping) | Medium | columns removed (section 9) |
| 7 | BPL carrier matched by free text | Medium | 5.3 |
| 8 | Inconsistent dates: plan names without `end_date`, disability option plans without dates | Medium | dates added |
| 9 | Types: states of 4, 6 and 8 characters; regions as loose text; NAICS of 80; nullable flags and audit columns | Low | `state` and `region` tables (5.4), section 7 |
| 10 | Naming: plural `…_regions`; `display_sequence` vs `display_order` | Low | renames |

**Effect on the validation rules:**
- **No longer needed:** BAS-02, BUN-03, BUN-04 and DIS-02. The database now prevents what they catch. FND-04 (carrier names unique) stays: the name isn't a unique key.
- **Rewritten:** RUL-01 ("one rule set per quarter") becomes "every cohort bundle has a rule set of its quarter", which the composite key already guarantees.
- **Re-pointed:** the BUN, DIS, NAI and SUP rules join through `cohort_bundle_id`.

---

## 12. Details to confirm

These came out of the column-by-column comparison and were not discussed explicitly.

| # | Item | v29 | v4 now | Question |
|---|---|---|---|---|
| 12.1 | `offering_carrier_availability.postal_code`, `county` | NOT NULL | nullable | Can availability be a whole state (no ZIP or county)? The setup screens allow it. If not, make them NOT NULL again. |
| 12.2 | `disability_option.description` | nullable | NOT NULL | Does every disability option have a description? |
| 12.3 | `offering_rule_flag.rule_value` | nullable | NOT NULL DEFAULT false | Is "no value" ever meaningful, or is it always true or false? |
| 12.4 | `display_sequence` → `display_order` (on `disability_option` and `benefit_type`) | two names | one name | OK to rename for consistency? |

---

## 13. Migration outline (after confirmation)

1. **Reference data.**
   - Create `bpl_carrier` from the distinct `offering_carrier.bpl_carrier` values and link every carrier.
   - Load `state`. Create `region` from the distinct region and sub-region values, linked to their state and parent region. Report any state or region code that doesn't match.
   - Convert NAICS to `varchar(6)`. Report any value that doesn't fit.
   - Fill `cohort.sequence`.
   - Set `bundle_type = FULL_EXCHANGE` on every bundle. An exchange without a bundle gets one (code = exchange code).
2. **Benefit types.** Add `id` and `code`, and fill `mapped_benefit_type_id`. Switch every `benefit_type_code` to `benefit_type_id`. Move HSA to `plan_category_code`.
3. **Plans.**
   - Create one `benefit_plan` per distinct plan code.
   - Give `offering_benefit_plan` an `id`, `benefit_plan_id` and `cohort_id`; fill `associated_plan_id`.
   - Repoint the name history to `offering_benefit_plan_id` and fill `end_date`.
   - Repoint regions, bundle defaults and disability option plans to `benefit_plan_id`. Switch situs and regions to `situs_state_id` and `region_id`.
4. **Base plans.** Create `base_benefit_plan` from the distinct (base code, carrier) pairs, with the earliest effective date. Move mapping rows to `base_benefit_plan_member`. Point `bundle_plan` at `base_benefit_plan_id`.
5. **Cohort bundles.**
   - Bundle plans, defaults and disability options get the `cohort_bundle_id` of each cohort their bundle is offered in. One row today becomes one row per cohort bundle.
   - Supplement rows get the cohort bundles of their rule set.
6. **Keys and checks.** Add the unique keys and `end_date >= effective_date`, and convert 2099-12-31 to 9999-12-31. Duplicates and rows that can't be matched go to an exception report first.
7. **Sign-off.** Run the validation rule library on the migrated data, then sign off.
