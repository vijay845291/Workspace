--liquibase formatted sql

-- Small data set for the automated tests only (context "test"); local runs use 900-demo-seed.sql (context "demo").
-- Represents BSS today for TN-III / Q1, plan year 2026 already live.

--changeset bss:901-test-reference context:test
INSERT INTO `benefit_type` (`benefit_type_code`, `name`, `display_sequence`, `created_by`, `created_at`) VALUES
  ('MED', 'Medical', 1, 'seed', CURRENT_TIMESTAMP),
  ('DEN', 'Dental', 2, 'seed', CURRENT_TIMESTAMP),
  ('VIS', 'Vision', 3, 'seed', CURRENT_TIMESTAMP);

INSERT INTO `offering_carrier` (`id`, `name`, `bpl_carrier`, `created_by`, `created_at`) VALUES
  (1, 'Kaiser California', 'Kaiser Permanente', 'seed', CURRENT_TIMESTAMP),
  (2, 'Kaiser Colorado',   'Kaiser Permanente', 'seed', CURRENT_TIMESTAMP),
  (3, 'Aetna Texas',       'Aetna',             'seed', CURRENT_TIMESTAMP),
  (4, 'Delta Dental Texas','Delta Dental',      'seed', CURRENT_TIMESTAMP),
  (5, 'VSP Texas',         'VSP',               'seed', CURRENT_TIMESTAMP);

INSERT INTO `offering_carrier_name` (`offering_carrier_id`, `effective_date`, `name`, `created_by`, `created_at`) VALUES
  (1, '2020-01-01', 'Kaiser California', 'seed', CURRENT_TIMESTAMP),
  (2, '2020-01-01', 'Kaiser Colorado', 'seed', CURRENT_TIMESTAMP),
  (3, '2020-01-01', 'Aetna Texas', 'seed', CURRENT_TIMESTAMP),
  (4, '2020-01-01', 'Delta Dental Texas', 'seed', CURRENT_TIMESTAMP),
  (5, '2020-01-01', 'VSP Texas', 'seed', CURRENT_TIMESTAMP);

INSERT INTO `offering_carrier_availability` (`offering_carrier_id`, `postal_code`, `county`, `state_code`, `effective_date`, `created_by`, `created_at`) VALUES
  (1, '94105', 'San Francisco', 'CA', '2020-01-01', 'seed', CURRENT_TIMESTAMP),
  (2, '80202', 'Denver', 'CO', '2020-01-01', 'seed', CURRENT_TIMESTAMP);

--changeset bss:901-test-plans context:test
INSERT INTO `offering_benefit_plan` (`offering_benefit_plan_code`, `open_enrollment_quarter`, `effective_date`, `end_date`, `name`, `benefit_type_code`, `offering_carrier_id`, `situs`, `plan_category_code`, `is_widely_available`, `is_bundle_exclusive`, `created_by`, `created_at`) VALUES
  ('KP-1001', 'Q1', '2025-01-01', '9999-12-31', 'Kaiser HMO Gold',      'MED', 1, 'CA', 'HMO', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('KP-1002', 'Q1', '2025-01-01', '9999-12-31', 'Kaiser HMO Silver',    'MED', 1, 'CA', 'HMO', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('KC-2001', 'Q1', '2025-01-01', '9999-12-31', 'Kaiser Colorado PPO',  'MED', 2, 'CO', 'PPO', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('AE-3001', 'Q1', '2025-01-01', '9999-12-31', 'Aetna PPO 100',        'MED', 3, 'TX', 'PPO', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('AE-3002', 'Q1', '2025-01-01', '9999-12-31', 'Aetna HSA 2000',       'MED', 3, 'TX', 'HSA', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('AE-3999', 'Q1', '2025-01-01', '9999-12-31', 'Aetna Legacy PPO',     'MED', 3, 'TX', 'PPO', false, false, 'seed', CURRENT_TIMESTAMP),
  ('DD-4001', 'Q1', '2025-01-01', '9999-12-31', 'Delta Dental Select',  'DEN', 4, 'TX', 'DPPO', true, false, 'seed', CURRENT_TIMESTAMP),
  ('VS-5001', 'Q1', '2025-01-01', '9999-12-31', 'VSP Vision Basic',     'VIS', 5, 'TX', 'VIS', true,  false, 'seed', CURRENT_TIMESTAMP),
  ('KP-0999', 'Q1', '2023-01-01', '2024-12-31', 'Kaiser Retired HMO',   'MED', 1, 'CA', 'HMO', false, false, 'seed', CURRENT_TIMESTAMP),
  ('KP-7001', 'Q2', '2025-04-01', '9999-12-31', 'Kaiser Colorado HMO',  'MED', 2, 'CO', 'HMO', true,  false, 'seed', CURRENT_TIMESTAMP);

INSERT INTO `offering_benefit_plan_name` (`offering_benefit_plan_code`, `open_enrollment_quarter`, `effective_date`, `name`, `created_by`, `created_at`)
SELECT `offering_benefit_plan_code`, `open_enrollment_quarter`, `effective_date`, `name`, 'seed', CURRENT_TIMESTAMP FROM `offering_benefit_plan`;

INSERT INTO `offering_base_benefit_plan_mapping` (`base_benefit_plan_code`, `offering_carrier_id`, `offering_benefit_plan_code`, `base_plan_description`, `offering_plan_description`, `effective_date`, `created_by`, `created_at`)
SELECT CONCAT('B-', `offering_benefit_plan_code`), `offering_carrier_id`, `offering_benefit_plan_code`, `name`, `name`, `effective_date`, 'seed', CURRENT_TIMESTAMP
FROM `offering_benefit_plan` WHERE `open_enrollment_quarter` = 'Q1';

--changeset bss:901-test-windows context:test
INSERT INTO `cohort` (`id`, `open_enrollment_quarter`, `created_by`, `created_at`) VALUES (1, 'Q1', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `cohort_plan_year` (`cohort_id`, `start_date`, `end_date`, `created_by`, `created_at`) VALUES (1, '2026-01-01', '2026-12-31', 'seed', CURRENT_TIMESTAMP);
-- No renewal windows are seeded: an Admin opens each window explicitly (PRD FR-01).

--changeset bss:901-test-config context:test
-- Prior-year (2025/2026) configuration for cohort Q1: continues into 2027 unless a setup changes it.
INSERT INTO `offering_rule_set` (`id`, `cohort_id`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `offering_rule_flag` (`id`, `offering_rule_set_id`, `rule_key`, `rule_value`, `description`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, 'ALLOW_DEPENDENT_PLANS', true, 'Dependent plans can be offered', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (2, 1, 'REQUIRE_MEDICAL', true, 'A medical plan is required', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `offering_rule_config` (`id`, `offering_rule_set_id`, `config_key`, `config_value`, `description`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, 'MAX_EMPLOYEES', '100', 'Largest group size', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (2, 1, 'ACA_FPL_AMOUNT', '15060', 'ACA federal poverty level', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `carrier_rule` (`id`, `offering_rule_set_id`, `offering_carrier_id`, `benefit_type_code`, `effective_date`, `end_date`, `rule`, `restriction`, `is_plan_deselection_available`, `is_primary_carrier`, `hq_state_code`, `created_by`, `created_at`) VALUES
  (1, 1, 1, 'MED', '2025-01-01', '9999-12-31', 'Kaiser California only for CA employees', 'CA_ONLY', false, true, 'CA', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `bundle` (`id`, `effective_date`, `end_date`, `name`, `bundle_type`, `created_by`, `created_at`) VALUES
  (1, '2025-01-01', '9999-12-31', 'Gold Plus', 'STANDARD', 'seed', CURRENT_TIMESTAMP),
  (2, '2025-01-01', '9999-12-31', 'Silver Basic', 'STANDARD', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `cohort_bundle` (`id`, `cohort_id`, `offering_rule_set_id`, `bundle_id`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, 1, 1, '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (2, 1, 1, 2, '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `bundle_plan` (`id`, `bundle_id`, `offering_carrier_id`, `base_benefit_plan_code`, `benefit_type_code`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, 1, 'B-KP-1001', 'MED', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (2, 1, 3, 'B-AE-3001', 'MED', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (3, 1, 4, 'B-DD-4001', 'DEN', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (4, 1, 5, 'B-VS-5001', 'VIS', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (5, 2, 1, 'B-KP-1002', 'MED', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP),
  (6, 2, 3, 'B-AE-3999', 'MED', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);
INSERT INTO `naics_default_bundle` (`id`, `cohort_bundle_id`, `naics_code`, `effective_date`, `end_date`, `created_by`, `created_at`) VALUES
  (1, 1, '541511', '2025-01-01', '9999-12-31', 'seed', CURRENT_TIMESTAMP);

-- H2 does not advance identity counters after explicit ids (MySQL does)
--changeset bss:901-test-identity context:test dbms:h2
ALTER TABLE `offering_carrier` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `cohort` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `offering_rule_set` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `offering_rule_flag` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `offering_rule_config` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `carrier_rule` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `bundle` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `cohort_bundle` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `bundle_plan` ALTER COLUMN `id` RESTART WITH 100;
ALTER TABLE `naics_default_bundle` ALTER COLUMN `id` RESTART WITH 100;
