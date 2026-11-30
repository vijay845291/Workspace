-- =====================================================================
-- BSS NexGen Data Setup - yearly setup workflow additions (V3)
-- Runs AFTER "BSS Master Setup Final.sql".
--
-- Design:
--   * BPL data (benefit types, carriers, plans) is written DIRECTLY to the
--     live tables and changed from the UI. No staging tables.
--   * Isolation is by effective dating: new rows start on the next
--     plan-year start date; going-away plans end on the current plan-year
--     end date (still in the future). Nothing downstream reads the next
--     plan year before the setup is approved.
--   * Prior-year configuration with end_date 9999-12-31 simply continues.
--     A setup only adds rows or end-dates rows.
--   * Plans created by a setup carry setup_request_id. Their child rows
--     (names, regions, base mapping) are found through the plan.
--   * Activation gate: a plan is ACTIVE when setup_request_id is NULL
--     (existing or migrated plans) or its setup request is activated
--     (setup_request.activated_at is set). Activation is one update on the
--     request row, so all plans of a setup become active together.
--     Downstream reads plans through v_offering_benefit_plan_active.
--   * Going-away plans confirmed in Phase 03 are held on the request and
--     end-dated during activation.
--   * Open-ended end date is always 9999-12-31.
--
-- Adds 3 tables, 2 columns on existing tables and 1 view.
-- =====================================================================


-- ---------------------------------------------------------------------
-- 1. Renewal window
-- ---------------------------------------------------------------------

CREATE TABLE `renewal_window` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `exchange_code` varchar(10) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `plan_year` smallint NOT NULL,
  `open_date` date NOT NULL,
  `close_date` date NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime,
  CONSTRAINT `renewal_window_dates_chk` CHECK (`close_date` >= `open_date`)
);

CREATE UNIQUE INDEX `renewal_window_uk` ON `renewal_window` (`exchange_code`, `open_enrollment_quarter`, `plan_year`);


-- ---------------------------------------------------------------------
-- 2. Setup request
-- ---------------------------------------------------------------------

CREATE TABLE `setup_request` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `renewal_window_id` bigint NOT NULL,
  `exchange_code` varchar(10) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `plan_year` smallint NOT NULL,
  -- effective date entered on Create Setup = first day of the new plan year.
  -- New rows start on this date; going-away and replaced rows end the day before.
  `plan_year_start_date` date NOT NULL,
  `plan_year_end_date` date NOT NULL,

  -- PENDING, IN_PROGRESS, MAPPING, CONFIGURING, AWAITING_APPROVAL,
  -- ACTIVATING, COMPLETED, RETURNED, FAILED, CANCELLED
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  -- P01 Pull & load, P02 Foundation setup, P03 Plan mapping,
  -- P04 Plan-year setup, P05 Review & approve, P06 Activate & reconcile
  `current_phase` varchar(3) NOT NULL DEFAULT 'P01',
  `returned_to_phase` varchar(3),
  `return_reason` varchar(1000),
  `failure_cause` varchar(1000),
  `attempt_no` int NOT NULL DEFAULT 1,

  -- BPL snapshot of the last pull (payload kept in object storage)
  `bpl_pulled_at` datetime,
  `bpl_payload_sha256` char(64),
  `bpl_payload_location` varchar(500),

  -- going-away plans: [{plan_code, source: MISSING_FROM_BPL|MANUAL,
  --   decision: PENDING|CONFIRMED|KEPT, reason, decided_by, decided_at}]
  -- CONFIRMED plans are end-dated to plan_year_start_date - 1 day during activation
  `going_away_plans` json,
  -- Phase 01 load summary: {classification, carrierSuggestion, bplCarrierOf, renamedTo, newBenefitTypes,
  --   unmappedBplCarriers, unresolvedPlans, issues[{code, planCode, message}]}; rebuilt by a re-pull
  `load_summary` json,

  `approved_by` varchar(25),
  `approved_at` datetime,
  -- SHA-256 of the setup data shown in the approved preview; activation refuses if it differs
  `approved_fingerprint` char(64),
  -- set by activation: from this moment every plan of the setup is active
  `activated_at` datetime,
  `completed_at` datetime,
  -- results of full validation (Phase 05) and reconciliation (Phase 06)
  `validation_report` json,
  `reconciliation_report` json,

  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime,

  -- one live request per exchange, OE quarter and plan year.
  -- A FAILED request is retried in place, so it still blocks a new one.
  `open_key` varchar(40) GENERATED ALWAYS AS (
    IF(`status` = 'CANCELLED', NULL,
       CONCAT(`exchange_code`, '|', `open_enrollment_quarter`, '|', `plan_year`))
  ) STORED
);

CREATE UNIQUE INDEX `setup_request_open_uk` ON `setup_request` (`open_key`);
CREATE INDEX `setup_request_status_ix` ON `setup_request` (`status`, `created_at`);


-- ---------------------------------------------------------------------
-- 3. Audit log
--    Every change with old and new values: setup status changes, phase
--    completions, returns, retries, activation, uploads (row results in
--    new_value), and UI edits, with old values.
-- ---------------------------------------------------------------------

CREATE TABLE `audit_log` (
  `id` bigint PRIMARY KEY AUTO_INCREMENT,
  `setup_request_id` bigint,
  `entity_table` varchar(64) NOT NULL,
  `entity_key` varchar(255) NOT NULL,
  -- CREATE, UPDATE, DELETE, STATUS, PHASE, UPLOAD
  `action` varchar(12) NOT NULL,
  `old_value` json,
  `new_value` json,
  `actor` varchar(25) NOT NULL,
  `actor_role` varchar(20) NOT NULL,
  `acted_at` datetime NOT NULL
);

CREATE INDEX `audit_log_entity_ix`  ON `audit_log` (`entity_table`, `entity_key`);
CREATE INDEX `audit_log_request_ix` ON `audit_log` (`setup_request_id`, `acted_at`);


-- ---------------------------------------------------------------------
-- 4. New columns on existing tables
-- ---------------------------------------------------------------------

-- Plans created by a setup. This is also the activation key: the plan is
-- active once its setup request is activated. Not overwritten when a later
-- setup end-dates the plan, so it always means "created by this setup".
ALTER TABLE `offering_benefit_plan`
  ADD `setup_request_id` bigint NULL AFTER `is_bundle_exclusive`;

CREATE INDEX `offering_benefit_plan_setup_ix` ON `offering_benefit_plan` (`setup_request_id`);

-- BPL benefit types are copied into benefit_type as-is. When BSS should use
-- a different benefit type, mapped_benefit_type_code points to it, and plans
-- loaded from BPL use the mapped code.
ALTER TABLE `benefit_type`
  ADD `mapped_benefit_type_code` varchar(10) NULL AFTER `display_sequence`;


-- ---------------------------------------------------------------------
-- 5. Foreign keys and comments
-- ---------------------------------------------------------------------

ALTER TABLE `setup_request` ADD FOREIGN KEY (`renewal_window_id`) REFERENCES `renewal_window` (`id`);
ALTER TABLE `audit_log` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);
ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);
ALTER TABLE `benefit_type` ADD FOREIGN KEY (`mapped_benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `renewal_window` COMMENT = 'Admin-set open and close dates per exchange, OE quarter and plan year. Create Setup is allowed only inside the window (server-side check).';
ALTER TABLE `setup_request` COMMENT = 'One yearly setup for one exchange, OE quarter and plan year. Status and phase drive the workflow. A Failed request is retried in place (attempt_no).';
ALTER TABLE `audit_log` COMMENT = 'Immutable record of every change with old and new values. Holds setup status history, phase completions, activation and uploads.';


-- ---------------------------------------------------------------------
-- 6. Active plans view (the activation gate)
--    Downstream services read plans through this view only.
--    Child rows (names, regions, base mapping) are joined through the plan.
-- ---------------------------------------------------------------------

CREATE VIEW `v_offering_benefit_plan_active` AS
SELECT p.*
FROM `offering_benefit_plan` p
LEFT JOIN `setup_request` r ON r.`id` = p.`setup_request_id`
WHERE p.`setup_request_id` IS NULL
   OR r.`activated_at` IS NOT NULL;

-- ---------------------------------------------------------------------------------------------
-- Validation rule library, runs and results (PRD section 8 / Appendix B, TDD 8.1.7).
-- Rules are data: every change is a new version approved by a second Admin before it runs.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE `validation_rule` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `rule_id` varchar(10) NOT NULL,
  `version` int NOT NULL,
  `area` varchar(20) NOT NULL,
  `title` varchar(255) NOT NULL,
  `fix_hint` varchar(500),
  `severity` varchar(10) NOT NULL,
  `stages` varchar(80) NOT NULL,
  `kind` varchar(10) NOT NULL,
  `sql_text` text,
  `owner` varchar(60),
  `status` varchar(10) NOT NULL,
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `approved_by` varchar(25),
  `approved_at` datetime,
  CONSTRAINT `validation_rule_severity_chk` CHECK (`severity` IN ('BLOCKING', 'WARNING', 'INFO')),
  CONSTRAINT `validation_rule_kind_chk` CHECK (`kind` IN ('SQL', 'BUILT_IN')),
  CONSTRAINT `validation_rule_status_chk` CHECK (`status` IN ('DRAFT', 'APPROVED', 'RETIRED'))
);
CREATE UNIQUE INDEX `validation_rule_version_uk` ON `validation_rule` (`rule_id`, `version`);

CREATE TABLE `validation_run` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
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
CREATE INDEX `validation_run_setup_ix` ON `validation_run` (`setup_request_id`, `started_at`);
ALTER TABLE `validation_run` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

CREATE TABLE `validation_result` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `run_id` bigint NOT NULL,
  `rule_id` varchar(10) NOT NULL,
  `rule_version` int NOT NULL,
  `severity` varchar(10) NOT NULL,
  `result` varchar(8) NOT NULL,
  `row_count` int NOT NULL DEFAULT 0,
  `sample_rows` json,
  `message` varchar(1000),
  `duration_ms` int
);
CREATE INDEX `validation_result_run_ix` ON `validation_result` (`run_id`);
ALTER TABLE `validation_result` ADD FOREIGN KEY (`run_id`) REFERENCES `validation_run` (`id`);
