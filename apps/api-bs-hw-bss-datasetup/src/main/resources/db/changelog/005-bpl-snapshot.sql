--liquibase formatted sql

-- D-39: the BPL response of every load and re-pull is kept in the database, not in files or S3.
-- One row per pull; the payload is stored exactly as received, so its SHA-256 can be recomputed.

--changeset bss:005-bpl-snapshot
CREATE TABLE `bpl_snapshot` (
  `id` bigint AUTO_INCREMENT PRIMARY KEY,
  `setup_request_id` bigint NOT NULL,
  `pulled_at` datetime NOT NULL,
  `payload_sha256` char(64) NOT NULL,
  `payload` ${text_type} NOT NULL
);
CREATE UNIQUE INDEX `bpl_snapshot_pull_uk` ON `bpl_snapshot` (`setup_request_id`, `pulled_at`);
ALTER TABLE `bpl_snapshot` ADD FOREIGN KEY (`setup_request_id`) REFERENCES `setup_request` (`id`);

--changeset bss:005-drop-payload-location
ALTER TABLE `setup_request` DROP COLUMN `bpl_payload_location`;
