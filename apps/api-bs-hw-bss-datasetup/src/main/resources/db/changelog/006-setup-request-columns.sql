--liquibase formatted sql

-- setup_request keeps only what is not stored elsewhere:
--   one status_reason replaces return_reason and failure_cause (the audit log keeps every earlier reason);
--   returned_to_phase always equalled current_phase while RETURNED;
--   bpl_pulled_at and bpl_payload_sha256 are the latest bpl_snapshot row;
--   validation_report and reconciliation_report are the latest FULL and ACTIVATION runs in validation_run;
--   renewal_window_id was never read (exchange, quarter and plan year identify the window);
--   attempt_no is in the phase history.
-- validation_result gains expected and actual, so a stored run is a complete report.

--changeset bss:006-status-reason
ALTER TABLE `setup_request` ADD `status_reason` varchar(1000);
UPDATE `setup_request` SET `status_reason` = CASE WHEN `status` = 'RETURNED' THEN `return_reason`
                                                  WHEN `status` = 'FAILED' THEN `failure_cause` END;

--changeset bss:006-result-values
ALTER TABLE `validation_result` ADD `expected` varchar(1000);
ALTER TABLE `validation_result` ADD `actual` varchar(1000);

--changeset bss:006-drop-window-fk dbms:mysql
ALTER TABLE `setup_request` DROP FOREIGN KEY `setup_request_ibfk_1`;

--changeset bss:006-drop-columns
ALTER TABLE `setup_request` DROP COLUMN `renewal_window_id`;
ALTER TABLE `setup_request` DROP COLUMN `returned_to_phase`;
ALTER TABLE `setup_request` DROP COLUMN `return_reason`;
ALTER TABLE `setup_request` DROP COLUMN `failure_cause`;
ALTER TABLE `setup_request` DROP COLUMN `attempt_no`;
ALTER TABLE `setup_request` DROP COLUMN `bpl_pulled_at`;
ALTER TABLE `setup_request` DROP COLUMN `bpl_payload_sha256`;
ALTER TABLE `setup_request` DROP COLUMN `validation_report`;
ALTER TABLE `setup_request` DROP COLUMN `reconciliation_report`;
