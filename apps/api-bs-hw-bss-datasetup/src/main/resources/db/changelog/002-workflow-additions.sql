--liquibase formatted sql

-- Source: "BSS Setup Workflow Additions V3.sql" (TDD 8.1.1).
-- Portable to H2 (local/test) and MySQL: JSON columns use ${json_type};
-- open_key is a virtual generated column (MySQL InnoDB allows a unique index on it).

--changeset bss:002-renewal-window
CREATE TABLE `renewal_window` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `exchange_code` varchar(10) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `plan_year` smallint NOT NULL,
  `open_date` date NOT NULL,
  `close_date` date NOT NULL,
  `created_by` varchar(25), `created_at` datetime, `updated_by` varchar(25), `updated_at` datetime,
  CONSTRAINT `renewal_window_dates_chk` CHECK (`close_date` >= `open_date`)
);
CREATE UNIQUE INDEX `renewal_window_uk` ON `renewal_window` (`exchange_code`, `open_enrollment_quarter`, `plan_year`);

--changeset bss:002-setup-request
CREATE TABLE `setup_request` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `renewal_window_id` bigint NOT NULL,
  `exchange_code` varchar(10) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `plan_year` smallint NOT NULL,
  `plan_year_start_date` date NOT NULL,
  `plan_year_end_date` date NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `current_phase` varchar(3) NOT NULL DEFAULT 'P01',
  `returned_to_phase` varchar(3),
  `return_reason` varchar(1000),
  `failure_cause` varchar(1000),
  `attempt_no` int NOT NULL DEFAULT 1,
  `bpl_pulled_at` datetime,
  `bpl_payload_sha256` char(64),
  `bpl_payload_location` varchar(500),
  `going_away_plans` ${json_type},
  `load_summary` ${json_type},
  `approved_by` varchar(25),
  `approved_at` datetime,
  `approved_fingerprint` char(64),
  `activated_at` datetime,
  `completed_at` datetime,
  `validation_report` ${json_type},
  `reconciliation_report` ${json_type},
  `created_by` varchar(25) NOT NULL,
  `created_at` datetime NOT NULL,
  `updated_by` varchar(25),
  `updated_at` datetime,
  `open_key` varchar(40) GENERATED ALWAYS AS (
    CASE WHEN `status` = 'CANCELLED' THEN NULL
         ELSE CONCAT(`exchange_code`, '|', `open_enrollment_quarter`, '|', `plan_year`) END)
);
CREATE UNIQUE INDEX `setup_request_open_uk` ON `setup_request` (`open_key`);
CREATE INDEX `setup_request_status_ix` ON `setup_request` (`status`, `created_at`);
ALTER TABLE `setup_request` ADD FOREIGN KEY (`renewal_window_id`) REFERENCES `renewal_window` (`id`);

--changeset bss:002-audit-log
CREATE TABLE `audit_log` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `setup_request_id` bigint,
  `entity_table` varchar(64) NOT NULL,
  `entity_key` varchar(255) NOT NULL,
  `action` varchar(12) NOT NULL,
  `old_value` ${json_type},
  `new_value` ${json_type},
  `actor` varchar(25) NOT NULL,
  `actor_role` varchar(20) NOT NULL,
  `acted_at` datetime NOT NULL
);
CREATE INDEX `audit_log_entity_ix` ON `audit_log` (`entity_table`, `entity_key`);
CREATE INDEX `audit_log_request_ix` ON `audit_log` (`setup_request_id`, `acted_at`);
ALTER TABLE `audit_log` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

--changeset bss:002-new-columns
ALTER TABLE `offering_benefit_plan` ADD `setup_request_id` bigint NULL;
CREATE INDEX `offering_benefit_plan_setup_ix` ON `offering_benefit_plan` (`setup_request_id`);
ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);
ALTER TABLE `benefit_type` ADD `mapped_benefit_type_code` varchar(10) NULL;
ALTER TABLE `benefit_type` ADD FOREIGN KEY (`mapped_benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

--changeset bss:002-active-view
CREATE VIEW `v_offering_benefit_plan_active` AS
SELECT p.*
FROM `offering_benefit_plan` p
LEFT JOIN `setup_request` r ON r.`id` = p.`setup_request_id`
WHERE p.`setup_request_id` IS NULL
   OR r.`activated_at` IS NOT NULL;
