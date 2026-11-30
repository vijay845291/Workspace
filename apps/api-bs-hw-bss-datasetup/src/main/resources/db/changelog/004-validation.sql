--liquibase formatted sql

-- Validation rule library (PRD section 8 / Appendix B, TDD 8.1.7).
-- Rules are data: a new rule or a changed rule is a new version, approved by a second Admin before it runs.

--changeset bss:004-validation-rule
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
  `sql_text` ${text_type},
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

--changeset bss:004-validation-run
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

--changeset bss:004-validation-result
CREATE TABLE `validation_result` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `run_id` bigint NOT NULL,
  `rule_id` varchar(10) NOT NULL,
  `rule_version` int NOT NULL,
  `severity` varchar(10) NOT NULL,
  `result` varchar(8) NOT NULL,
  `row_count` int NOT NULL DEFAULT 0,
  `sample_rows` ${json_type},
  `message` varchar(1000),
  `duration_ms` int
);
CREATE INDEX `validation_result_run_ix` ON `validation_result` (`run_id`);
ALTER TABLE `validation_result` ADD FOREIGN KEY (`run_id`) REFERENCES `validation_run` (`id`);
