CREATE TABLE `bundle` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `bundle_type` ENUM ('STATIC', 'CUSTOM', 'FULL_EXCHANGE') NOT NULL COMMENT 'Existing bundles migrate as FULL_EXCHANGE; STATIC and CUSTOM are for new bundles',
  `code` varchar(10) UNIQUE,
  `name` varchar(255) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `cohort` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `open_enrollment_quarter` varchar(8) UNIQUE NOT NULL COMMENT 'The quarter indicator: AC, SM, SY, Q1..Q4, 8Y, AL. Never shared between exchanges',
  `sequence` int NOT NULL COMMENT 'Order of the quarter within its exchange; the previous quarter has sequence - 1',
  `name` varchar(100),
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `cohort_plan_year` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_id` bigint NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_set` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_id` bigint NOT NULL,
  `name` varchar(100) NOT NULL COMMENT 'e.g. Exchange rules, Custom bundle rules',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_flag` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_rule_set_id` bigint NOT NULL,
  `rule_key` varchar(255) NOT NULL,
  `rule_value` boolean NOT NULL DEFAULT false,
  `description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_config` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_rule_set_id` bigint NOT NULL,
  `config_key` varchar(255) NOT NULL,
  `config_value` varchar(255),
  `value_type` varchar(10) NOT NULL DEFAULT 'STRING' COMMENT 'STRING, NUMBER, BOOLEAN, DATE',
  `description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `carrier_rule` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_rule_set_id` bigint NOT NULL,
  `offering_carrier_id` bigint NOT NULL,
  `benefit_type_id` bigint NOT NULL,
  `rule` varchar(255),
  `restriction` varchar(16),
  `is_plan_deselection_available` boolean NOT NULL DEFAULT false,
  `is_primary_carrier` boolean NOT NULL DEFAULT false COMMENT 'Marks a primary carrier; not every carrier is primary. carrier_rule_primary may only point to a rule with this flag (RUL-06)',
  `hq_state_id` bigint,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `carrier_rule_primary` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `carrier_rule_id` bigint NOT NULL,
  `primary_carrier_rule_id` bigint NOT NULL COMMENT 'A rule flagged is_primary_carrier, in the same rule set as carrier_rule_id (rule RUL-06)',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `cohort_bundle` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_id` bigint NOT NULL COMMENT 'The quarter the bundle belongs to',
  `bundle_id` bigint NOT NULL,
  `offering_rule_set_id` bigint NOT NULL COMMENT 'The rule set applied to this bundle in this quarter; must be a rule set of the same cohort (composite key)',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `base_benefit_plan_id` bigint NOT NULL COMMENT 'Carrier and benefit type come from the base plan (columns removed)',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_default_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `benefit_plan_id` bigint NOT NULL COMMENT 'The plan across quarters, as today; benefit type comes from the plan (column removed)',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_disability_option` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `disability_option_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `naics_default_bundle` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `naics_code` varchar(6) NOT NULL COMMENT '2-6 digit NAICS code (rule NAI-02)',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_supplement_excess_option` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `option_code` varchar(20) NOT NULL,
  `excess_option_description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_supplement_voluntary_plan_type` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `cohort_bundle_id` bigint NOT NULL,
  `benefit_type_id` bigint,
  `description` varchar(255),
  `display_order` int NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `disability_option` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `description` varchar(255) NOT NULL,
  `region_id` bigint,
  `is_standalone` boolean NOT NULL DEFAULT false,
  `offered_group_type_code` varchar(10),
  `display_order` int,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `disability_option_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `disability_option_id` bigint NOT NULL,
  `benefit_plan_id` bigint NOT NULL COMMENT 'The plan across quarters, as today',
  `description` varchar(255),
  `short_description` varchar(255),
  `is_employee_paid` boolean NOT NULL DEFAULT false,
  `is_primary_plan` boolean NOT NULL DEFAULT false,
  `is_tax_free` boolean NOT NULL DEFAULT false,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `base_benefit_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `base_plan_code` varchar(32) NOT NULL,
  `offering_carrier_id` bigint NOT NULL,
  `description` varchar(255) COMMENT 'Changed in place when it changes (every few years); the audit log keeps the old value',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'Set to S - 1 when the base plan retires',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `base_benefit_plan_member` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `base_benefit_plan_id` bigint NOT NULL,
  `benefit_plan_id` bigint NOT NULL COMMENT 'Across all quarters',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `plan_code` varchar(24) UNIQUE NOT NULL COMMENT 'Legacy plan ID sent by BPL',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_benefit_plan` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `benefit_plan_id` bigint NOT NULL,
  `cohort_id` bigint NOT NULL COMMENT 'The quarter of the plan',
  `name` varchar(255) NOT NULL COMMENT 'Latest name; the name history with dates is in offering_benefit_plan_name (kept in step by the service)',
  `benefit_type_id` bigint NOT NULL,
  `plan_category_code` varchar(10) COMMENT 'CHECK: HMO, PPO, EPO, POS, HSA, DPPO, DHMO ... (HSA is a category)',
  `offering_carrier_id` bigint COMMENT 'Empty until a carrier is assigned',
  `situs_state_id` bigint NOT NULL,
  `associated_plan_id` bigint COMMENT 'Dependent or HSA partner, same cohort',
  `is_widely_available` boolean NOT NULL DEFAULT false,
  `is_bundle_exclusive` boolean NOT NULL DEFAULT false,
  `setup_request_id` bigint COMMENT 'Set on plans created by a setup; active once the setup is activated',
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_benefit_plan_name` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_benefit_plan_id` bigint NOT NULL,
  `name` varchar(255) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_benefit_plan_region` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `benefit_plan_id` bigint NOT NULL COMMENT 'Across all quarters',
  `region_id` bigint NOT NULL COMMENT 'A region or sub-region (from BPL)',
  `is_mandatory` boolean NOT NULL DEFAULT false,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bpl_carrier` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `name` varchar(255) UNIQUE NOT NULL COMMENT 'Company-level carrier in BPL, e.g. Kaiser Permanente',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_carrier` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT COMMENT 'The legacy portfolio id, kept as is; new carriers get ids above the highest legacy id',
  `bpl_carrier_id` bigint NOT NULL,
  `name` varchar(255) NOT NULL COMMENT 'Latest name; the name history with dates is in offering_carrier_name (kept in step by the service)',
  `excl_med_plan` varchar(4),
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_carrier_name` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_carrier_id` bigint NOT NULL,
  `name` varchar(255) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_carrier_availability` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `offering_carrier_id` bigint NOT NULL,
  `state_id` bigint NOT NULL,
  `county` varchar(50),
  `postal_code` varchar(10),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31' COMMENT 'CHECK end_date >= effective_date',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_type` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `code` varchar(10) UNIQUE NOT NULL COMMENT 'Plan type: MED, DEN, VIS, LIFE, STD, LTD, DEP (dependent is a plan type) ...',
  `name` varchar(100) NOT NULL,
  `display_order` int,
  `mapped_benefit_type_id` bigint COMMENT 'BPL type -> BSS type when they differ (BR-08)',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `state` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `code` char(2) UNIQUE NOT NULL COMMENT '2-letter state code, e.g. CA',
  `name` varchar(60) NOT NULL,
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `region` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `state_id` bigint NOT NULL,
  `parent_region_id` bigint COMMENT 'Set for a sub-region: the region it belongs to',
  `code` varchar(10) NOT NULL COMMENT 'From BPL, e.g. CA-N; a sub-region such as SF has CA-N as parent',
  `name` varchar(100),
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `renewal_window` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `exchange_bundle_id` bigint NOT NULL COMMENT 'The FULL_EXCHANGE bundle',
  `cohort_id` bigint NOT NULL COMMENT 'The quarter',
  `plan_year` smallint NOT NULL,
  `open_date` date NOT NULL,
  `close_date` date NOT NULL,
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `setup_request` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `exchange_bundle_id` bigint NOT NULL COMMENT 'The FULL_EXCHANGE bundle',
  `cohort_id` bigint NOT NULL COMMENT 'The quarter',
  `plan_year` smallint NOT NULL,
  `plan_year_start_date` date NOT NULL COMMENT 'S',
  `plan_year_end_date` date NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `current_phase` varchar(3) NOT NULL DEFAULT 'P01',
  `status_reason` varchar(1000) COMMENT 'Why the setup is RETURNED or FAILED; earlier reasons are in audit_log',
  `going_away_plans` json,
  `load_summary` json,
  `approved_by` varchar(25),
  `approved_at` datetime,
  `approved_fingerprint` char(64),
  `activated_at` datetime,
  `completed_at` datetime,
  `open_key` varchar(40) UNIQUE,
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bpl_snapshot` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `setup_request_id` bigint NOT NULL,
  `pulled_at` datetime NOT NULL,
  `payload_sha256` char(64) NOT NULL,
  `payload` text NOT NULL COMMENT 'The BPL response exactly as received, so its SHA-256 can be recomputed'
);

CREATE TABLE `audit_log` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `setup_request_id` bigint,
  `entity_table` varchar(64) NOT NULL,
  `entity_key` varchar(255) NOT NULL,
  `action` varchar(12) NOT NULL,
  `old_value` json,
  `new_value` json,
  `actor` varchar(25) NOT NULL,
  `actor_role` varchar(20) NOT NULL,
  `acted_at` datetime NOT NULL
);

CREATE TABLE `validation_rule` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `rule_id` varchar(10) NOT NULL,
  `version` int NOT NULL,
  `area` varchar(20) NOT NULL,
  `title` varchar(255) NOT NULL,
  `fix_hint` varchar(500),
  `severity` varchar(10) NOT NULL COMMENT 'BLOCKING, WARNING, INFO',
  `stages` varchar(80) NOT NULL,
  `kind` varchar(10) NOT NULL COMMENT 'SQL, BUILT_IN',
  `sql_text` text,
  `owner` varchar(60),
  `status` varchar(10) NOT NULL COMMENT 'DRAFT, APPROVED, RETIRED',
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `approved_by` varchar(25),
  `approved_at` datetime
);

CREATE TABLE `validation_run` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `setup_request_id` bigint,
  `trigger_type` varchar(12) NOT NULL,
  `stage` varchar(8) NOT NULL,
  `area` varchar(20),
  `started_by` varchar(25) NOT NULL,
  `started_at` datetime NOT NULL,
  `finished_at` datetime,
  `outcome` varchar(8),
  `blocking_failures` int NOT NULL DEFAULT 0,
  `warnings` int NOT NULL DEFAULT 0,
  `passed` int NOT NULL DEFAULT 0
);

CREATE TABLE `validation_result` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `run_id` bigint NOT NULL,
  `validation_rule_id` bigint NOT NULL COMMENT 'The exact rule version that ran',
  `severity` varchar(10) NOT NULL,
  `result` varchar(8) NOT NULL,
  `row_count` int NOT NULL DEFAULT 0,
  `sample_rows` json,
  `expected` varchar(1000) COMMENT 'JSON value, so a stored run is a complete report',
  `actual` varchar(1000),
  `message` varchar(1000),
  `duration_ms` int
);

CREATE UNIQUE INDEX `bundle_index_0` ON `bundle` (`name`, `effective_date`);

CREATE INDEX `bundle_index_1` ON `bundle` (`bundle_type`);

CREATE UNIQUE INDEX `cohort_plan_year_index_2` ON `cohort_plan_year` (`cohort_id`, `start_date`);

CREATE UNIQUE INDEX `offering_rule_set_index_3` ON `offering_rule_set` (`cohort_id`, `name`, `effective_date`);

CREATE UNIQUE INDEX `offering_rule_set_index_4` ON `offering_rule_set` (`id`, `cohort_id`);

CREATE UNIQUE INDEX `offering_rule_flag_index_5` ON `offering_rule_flag` (`offering_rule_set_id`, `rule_key`, `effective_date`);

CREATE UNIQUE INDEX `offering_rule_config_index_6` ON `offering_rule_config` (`offering_rule_set_id`, `config_key`, `effective_date`);

CREATE UNIQUE INDEX `carrier_rule_index_7` ON `carrier_rule` (`offering_rule_set_id`, `offering_carrier_id`, `benefit_type_id`, `effective_date`);

CREATE UNIQUE INDEX `carrier_rule_primary_index_8` ON `carrier_rule_primary` (`carrier_rule_id`, `primary_carrier_rule_id`, `effective_date`);

CREATE UNIQUE INDEX `cohort_bundle_index_9` ON `cohort_bundle` (`cohort_id`, `bundle_id`, `effective_date`);

CREATE UNIQUE INDEX `bundle_plan_index_10` ON `bundle_plan` (`cohort_bundle_id`, `base_benefit_plan_id`, `effective_date`);

CREATE UNIQUE INDEX `bundle_default_plan_index_11` ON `bundle_default_plan` (`cohort_bundle_id`, `benefit_plan_id`, `effective_date`);

CREATE UNIQUE INDEX `bundle_disability_option_index_12` ON `bundle_disability_option` (`cohort_bundle_id`, `disability_option_id`, `effective_date`);

CREATE UNIQUE INDEX `naics_default_bundle_index_13` ON `naics_default_bundle` (`cohort_bundle_id`, `naics_code`, `effective_date`);

CREATE UNIQUE INDEX `benefit_supplement_excess_option_index_14` ON `benefit_supplement_excess_option` (`cohort_bundle_id`, `option_code`, `effective_date`);

CREATE UNIQUE INDEX `benefit_supplement_voluntary_plan_type_index_15` ON `benefit_supplement_voluntary_plan_type` (`cohort_bundle_id`, `display_order`, `effective_date`);

CREATE UNIQUE INDEX `disability_option_plan_index_16` ON `disability_option_plan` (`disability_option_id`, `benefit_plan_id`, `effective_date`);

CREATE UNIQUE INDEX `base_benefit_plan_index_17` ON `base_benefit_plan` (`base_plan_code`, `offering_carrier_id`, `effective_date`);

CREATE UNIQUE INDEX `base_benefit_plan_member_index_18` ON `base_benefit_plan_member` (`base_benefit_plan_id`, `benefit_plan_id`, `effective_date`);

CREATE INDEX `base_benefit_plan_member_index_19` ON `base_benefit_plan_member` (`benefit_plan_id`, `effective_date`);

CREATE UNIQUE INDEX `offering_benefit_plan_index_20` ON `offering_benefit_plan` (`benefit_plan_id`, `cohort_id`);

CREATE INDEX `offering_benefit_plan_index_21` ON `offering_benefit_plan` (`cohort_id`, `effective_date`, `end_date`);

CREATE UNIQUE INDEX `offering_benefit_plan_name_index_22` ON `offering_benefit_plan_name` (`offering_benefit_plan_id`, `effective_date`);

CREATE UNIQUE INDEX `offering_benefit_plan_region_index_23` ON `offering_benefit_plan_region` (`benefit_plan_id`, `region_id`, `effective_date`);

CREATE UNIQUE INDEX `offering_carrier_name_index_24` ON `offering_carrier_name` (`offering_carrier_id`, `effective_date`);

CREATE UNIQUE INDEX `offering_carrier_availability_index_25` ON `offering_carrier_availability` (`offering_carrier_id`, `state_id`, `postal_code`, `county`, `effective_date`);

CREATE UNIQUE INDEX `region_index_26` ON `region` (`state_id`, `code`);

CREATE UNIQUE INDEX `renewal_window_index_27` ON `renewal_window` (`exchange_bundle_id`, `cohort_id`, `plan_year`);

CREATE UNIQUE INDEX `bpl_snapshot_index_28` ON `bpl_snapshot` (`setup_request_id`, `pulled_at`);

CREATE INDEX `audit_log_index_29` ON `audit_log` (`entity_table`, `entity_key`);

CREATE INDEX `audit_log_index_30` ON `audit_log` (`setup_request_id`, `acted_at`);

CREATE UNIQUE INDEX `validation_rule_index_31` ON `validation_rule` (`rule_id`, `version`);

ALTER TABLE `bundle` COMMENT = 'Everything offered is a bundle: STATIC, CUSTOM or FULL_EXCHANGE';

ALTER TABLE `cohort` COMMENT = 'Cohort = open enrollment quarter. Its exchange is the FULL_EXCHANGE bundle offered in it (cohort_bundle).';

ALTER TABLE `offering_rule_set` COMMENT = 'A quarter can have several rule sets: one for the exchange bundle, another for custom bundles, and so on';

ALTER TABLE `cohort_bundle` COMMENT = 'A bundle in a quarter under one rule set. Bundle plans, life and disability, defaults, NAICS and supplement tables hang off this table.';

ALTER TABLE `bundle_default_plan` COMMENT = 'Life and disability default plans (was bundle_life_disability_default_plan); one default per cohort bundle and benefit type (rule DIS-04)';

ALTER TABLE `disability_option_plan` COMMENT = 'Dates added: option plans change per plan year';

ALTER TABLE `base_benefit_plan` COMMENT = 'A base plan is its code plus the carrier; bundles offer base plans. It keeps its id for life (bundle plans point to it); it retires by its end date.';

ALTER TABLE `base_benefit_plan_member` COMMENT = 'was offering_base_benefit_plan_mapping; description and carrier copies removed';

ALTER TABLE `benefit_plan` COMMENT = 'The plan across all quarters. Regions, base plan membership, bundle defaults and disability option plans belong here, so they are shared by every quarter that offers the plan.';

ALTER TABLE `offering_benefit_plan` COMMENT = 'name is the latest name; offering_benefit_plan_name holds every name with its dates. For the name on a given date, read the history.';

ALTER TABLE `offering_benefit_plan_name` COMMENT = 'end_date added, like every other history table';

ALTER TABLE `offering_benefit_plan_region` COMMENT = 'was offering_benefit_plan_regions (keyed by plan code only)';

ALTER TABLE `offering_carrier` COMMENT = 'name is the latest name; offering_carrier_name holds every name with its dates';

ALTER TABLE `state` COMMENT = 'Loaded once (50 states, DC and territories); used for plan situs, carrier rule HQ state and carrier availability';

ALTER TABLE `region` COMMENT = 'BPL is the source: the BPL load adds any region it has not seen before, like new benefit types';

ALTER TABLE `bpl_snapshot` COMMENT = 'One row per BPL load or re-pull (D-39). Kept in the database, not in files or S3; insert-only';

ALTER TABLE `cohort_plan_year` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `offering_rule_set` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `offering_rule_flag` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `offering_rule_config` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`benefit_type_id`) REFERENCES `benefit_type` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`hq_state_id`) REFERENCES `state` (`id`);

ALTER TABLE `carrier_rule_primary` ADD FOREIGN KEY (`carrier_rule_id`) REFERENCES `carrier_rule` (`id`);

ALTER TABLE `carrier_rule_primary` ADD FOREIGN KEY (`primary_carrier_rule_id`) REFERENCES `carrier_rule` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`offering_rule_set_id`, `cohort_id`) REFERENCES `offering_rule_set` (`id`, `cohort_id`);

ALTER TABLE `bundle_plan` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `bundle_plan` ADD FOREIGN KEY (`base_benefit_plan_id`) REFERENCES `base_benefit_plan` (`id`);

ALTER TABLE `naics_default_bundle` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `bundle_default_plan` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `bundle_default_plan` ADD FOREIGN KEY (`benefit_plan_id`) REFERENCES `benefit_plan` (`id`);

ALTER TABLE `bundle_disability_option` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `bundle_disability_option` ADD FOREIGN KEY (`disability_option_id`) REFERENCES `disability_option` (`id`);

ALTER TABLE `benefit_supplement_excess_option` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `benefit_supplement_voluntary_plan_type` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `benefit_supplement_voluntary_plan_type` ADD FOREIGN KEY (`benefit_type_id`) REFERENCES `benefit_type` (`id`);

ALTER TABLE `disability_option` ADD FOREIGN KEY (`region_id`) REFERENCES `region` (`id`);

ALTER TABLE `disability_option_plan` ADD FOREIGN KEY (`disability_option_id`) REFERENCES `disability_option` (`id`);

ALTER TABLE `disability_option_plan` ADD FOREIGN KEY (`benefit_plan_id`) REFERENCES `benefit_plan` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`benefit_plan_id`) REFERENCES `benefit_plan` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`benefit_type_id`) REFERENCES `benefit_type` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`associated_plan_id`) REFERENCES `offering_benefit_plan` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`situs_state_id`) REFERENCES `state` (`id`);

ALTER TABLE `offering_benefit_plan_name` ADD FOREIGN KEY (`offering_benefit_plan_id`) REFERENCES `offering_benefit_plan` (`id`);

ALTER TABLE `offering_benefit_plan_region` ADD FOREIGN KEY (`benefit_plan_id`) REFERENCES `benefit_plan` (`id`);

ALTER TABLE `offering_benefit_plan_region` ADD FOREIGN KEY (`region_id`) REFERENCES `region` (`id`);

ALTER TABLE `base_benefit_plan` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `base_benefit_plan_member` ADD FOREIGN KEY (`base_benefit_plan_id`) REFERENCES `base_benefit_plan` (`id`);

ALTER TABLE `base_benefit_plan_member` ADD FOREIGN KEY (`benefit_plan_id`) REFERENCES `benefit_plan` (`id`);

ALTER TABLE `offering_carrier` ADD FOREIGN KEY (`bpl_carrier_id`) REFERENCES `bpl_carrier` (`id`);

ALTER TABLE `offering_carrier_name` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_carrier_availability` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_carrier_availability` ADD FOREIGN KEY (`state_id`) REFERENCES `state` (`id`);

ALTER TABLE `region` ADD FOREIGN KEY (`state_id`) REFERENCES `state` (`id`);

ALTER TABLE `region` ADD FOREIGN KEY (`parent_region_id`) REFERENCES `region` (`id`);

ALTER TABLE `benefit_type` ADD FOREIGN KEY (`mapped_benefit_type_id`) REFERENCES `benefit_type` (`id`);

ALTER TABLE `renewal_window` ADD FOREIGN KEY (`exchange_bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `renewal_window` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `setup_request` ADD FOREIGN KEY (`exchange_bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `setup_request` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `bpl_snapshot` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

ALTER TABLE `audit_log` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

ALTER TABLE `validation_run` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

ALTER TABLE `validation_result` ADD FOREIGN KEY (`run_id`) REFERENCES `validation_run` (`id`);

ALTER TABLE `validation_result` ADD FOREIGN KEY (`validation_rule_id`) REFERENCES `validation_rule` (`id`);
