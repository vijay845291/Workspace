CREATE TABLE `cohort` (
  `id` bigint PRIMARY KEY,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `cohort_plan_year` (
  `id` bigint PRIMARY KEY,
  `cohort_id` bigint NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_set` (
  `id` bigint PRIMARY KEY,
  `cohort_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_flag` (
  `id` bigint PRIMARY KEY,
  `offering_rule_set_id` bigint NOT NULL,
  `rule_key` varchar(255) NOT NULL,
  `rule_value` boolean,
  `description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_rule_config` (
  `id` bigint PRIMARY KEY,
  `offering_rule_set_id` bigint NOT NULL,
  `config_key` varchar(255) NOT NULL,
  `config_value` varchar(255),
  `description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_supplement_excess_option` (
  `id` bigint PRIMARY KEY,
  `offering_rule_set_id` bigint NOT NULL,
  `option_code` varchar(20),
  `excess_option_description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `benefit_supplement_voluntary_plan_type` (
  `id` bigint PRIMARY KEY,
  `offering_rule_set_id` bigint NOT NULL,
  `benefit_type_code` varchar(10),
  `description` varchar(255),
  `display_order` int NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `carrier_rule` (
  `id` bigint PRIMARY KEY,
  `offering_rule_set_id` bigint NOT NULL,
  `offering_carrier_id` bigint NOT NULL,
  `benefit_type_code` varchar(10) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `rule` varchar(255),
  `restriction` varchar(16),
  `is_plan_deselection_available` boolean,
  `is_primary_carrier` boolean,
  `hq_state_code` varchar(4),
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `carrier_rule_primary` (
  `id` bigint PRIMARY KEY,
  `carrier_rule_id` bigint NOT NULL,
  `primary_carrier_rule_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle` (
  `id` bigint PRIMARY KEY,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `name` varchar(255) NOT NULL,
  `bundle_type` varchar(255),
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `cohort_bundle` (
  `id` bigint PRIMARY KEY,
  `cohort_id` bigint NOT NULL,
  `offering_rule_set_id` bigint NOT NULL,
  `bundle_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_plan` (
  `id` bigint PRIMARY KEY,
  `bundle_id` bigint NOT NULL,
  `offering_carrier_id` bigint NOT NULL,
  `base_benefit_plan_code` varchar(32) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `benefit_type_code` varchar(10) NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_life_disability_default_plan` (
  `id` bigint PRIMARY KEY,
  `bundle_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `benefit_type_code` varchar(10) NOT NULL,
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `bundle_disability_option` (
  `id` bigint PRIMARY KEY,
  `bundle_id` bigint NOT NULL,
  `disability_option_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `naics_default_bundle` (
  `id` bigint PRIMARY KEY,
  `cohort_bundle_id` bigint NOT NULL,
  `naics_code` varchar(80) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `disability_option` (
  `id` bigint PRIMARY KEY,
  `description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `region` varchar(10),
  `is_standalone` boolean,
  `offered_group_type_code` varchar(10),
  `display_sequence` bigint,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `disability_option_plan` (
  `id` bigint PRIMARY KEY,
  `disability_option_id` bigint NOT NULL,
  `benefit_type_code` varchar(10) NOT NULL,
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `description` varchar(255),
  `short_description` varchar(255),
  `is_employee_paid` boolean,
  `is_primary_plan` boolean,
  `is_tax_free` boolean,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_carrier` (
  `id` bigint PRIMARY KEY,
  `name` varchar(255) NOT NULL,
  `bpl_carrier` varchar(255) NOT NULL,
  `excl_med_plan` varchar(4),
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_carrier_name` (
  `offering_carrier_id` bigint NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `name` varchar(255) NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime,
  PRIMARY KEY (`offering_carrier_id`, `effective_date`)
);

CREATE TABLE `offering_carrier_availability` (
  `id` bigint PRIMARY KEY,
  `offering_carrier_id` bigint NOT NULL,
  `postal_code` varchar(12),
  `county` varchar(50),
  `state_code` varchar(6),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_benefit_plan` (
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `name` varchar(255) NOT NULL,
  `benefit_type_code` varchar(10),
  `associated_offering_benefit_plan_code` varchar(24),
  `offering_carrier_id` bigint,
  `situs` varchar(8),
  `plan_category_code` varchar(10),
  `is_widely_available` boolean,
  `is_bundle_exclusive` boolean,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime,
  PRIMARY KEY (`offering_benefit_plan_code`, `open_enrollment_quarter`)
);

CREATE TABLE `offering_benefit_plan_name` (
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `open_enrollment_quarter` varchar(8) NOT NULL,
  `effective_date` date NOT NULL,
  `name` varchar(255) NOT NULL,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime,
  PRIMARY KEY (`offering_benefit_plan_code`, `open_enrollment_quarter`, `effective_date`)
);

CREATE TABLE `offering_benefit_plan_regions` (
  `id` bigint PRIMARY KEY,
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `region` varchar(10) NOT NULL,
  `is_mandatory` boolean NOT NULL,
  `sub_region` varchar(10),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE TABLE `offering_base_benefit_plan_mapping` (
  `base_benefit_plan_code` varchar(32) NOT NULL,
  `offering_carrier_id` bigint,
  `offering_benefit_plan_code` varchar(24) NOT NULL,
  `base_plan_description` varchar(255),
  `offering_plan_description` varchar(255),
  `effective_date` date NOT NULL,
  `end_date` date NOT NULL DEFAULT '9999-12-31',
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime,
  PRIMARY KEY (`base_benefit_plan_code`, `offering_benefit_plan_code`, `effective_date`)
);

CREATE TABLE `benefit_type` (
  `benefit_type_code` varchar(10) PRIMARY KEY,
  `name` varchar(100) NOT NULL,
  `display_sequence` int,
  `created_by` varchar(25),
  `created_at` datetime,
  `updated_by` varchar(25),
  `updated_at` datetime
);

CREATE UNIQUE INDEX `offering_rule_set_index_0` ON `offering_rule_set` (`id`, `cohort_id`);

CREATE UNIQUE INDEX `carrier_rule_primary_index_1` ON `carrier_rule_primary` (`carrier_rule_id`, `primary_carrier_rule_id`, `effective_date`);

CREATE UNIQUE INDEX `bundle_disability_option_index_2` ON `bundle_disability_option` (`bundle_id`, `disability_option_id`, `effective_date`);

ALTER TABLE `carrier_rule` COMMENT = 'Carrier rules within a rule set. The row marked is_primary_carrier drives the offering.';

ALTER TABLE `carrier_rule_primary` COMMENT = 'Links a secondary carrier rule to each of its primary carrier rules (a carrier can have several primaries). Both rows must belong to the same rule set.';

ALTER TABLE `cohort_bundle` COMMENT = 'A bundle offered in a cohort, using one rule set from that cohort. Available in all plan years of the cohort; effective_date/end_date resolve what is active.';

ALTER TABLE `naics_default_bundle` COMMENT = 'Favorable bundle for a new client by NAICS code';

ALTER TABLE `offering_carrier` COMMENT = 'One row per carrier. The id is the legacy portfolio id. name is the current name; the name history, including the current name, is in offering_carrier_name. bpl_carrier is the carrier of the upstream benefit plan library (a company-level carrier name, such as Kaiser Permanente for each Kaiser region) that the offering carrier maps to; where the upstream has none it is the offering carrier name.';

ALTER TABLE `offering_carrier_name` COMMENT = 'Name history of a carrier: one row per name, ended the day before the next name starts. The open-ended row is the current name kept in offering_carrier.name.';

ALTER TABLE `offering_benefit_plan` COMMENT = 'A plan is its code plus the open enrollment quarter. effective_date is the plan effective date; end_date is the end of its last plan year when it is end dated, otherwise 9999-12-31. name is the latest name of the plan: it equals the name of the latest row in offering_benefit_plan_name (the app, or a trigger later, keeps the two in step). The name history is in offering_benefit_plan_name. The carrier is empty until one is assigned. The associated plan of a dependent or HSA plan is a plan of the same quarter.';

ALTER TABLE `offering_benefit_plan_name` COMMENT = 'Name history of a plan: a new row when the name changes, from its effective date. The name in effect on a date is the latest row on or before it, and the latest name is also on offering_benefit_plan. The plan itself ends on offering_benefit_plan.';

ALTER TABLE `offering_base_benefit_plan_mapping` COMMENT = 'Which regional plans belong to a base plan, with the carrier of the plan (empty until one is assigned). A base plan is its code plus the carrier. bundle_plan has no foreign key to this table: the app checks the base plan. offering_plan_description is the name of the regional plan and base_plan_description is the same name without its trailing region tag, both from the plan sheet (the name on the last date the row covers).';

ALTER TABLE `benefit_type` COMMENT = 'Benefit lines offered (medical, dental, vision, life, disability and others) and the dependent and HSA plan types used by offering_benefit_plan';

ALTER TABLE `cohort_plan_year` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `offering_rule_set` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `offering_rule_flag` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `offering_rule_config` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `benefit_supplement_excess_option` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `benefit_supplement_voluntary_plan_type` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`offering_rule_set_id`) REFERENCES `offering_rule_set` (`id`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `carrier_rule_primary` ADD FOREIGN KEY (`carrier_rule_id`) REFERENCES `carrier_rule` (`id`);

ALTER TABLE `carrier_rule_primary` ADD FOREIGN KEY (`primary_carrier_rule_id`) REFERENCES `carrier_rule` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`cohort_id`) REFERENCES `cohort` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `cohort_bundle` ADD FOREIGN KEY (`offering_rule_set_id`, `cohort_id`) REFERENCES `offering_rule_set` (`id`, `cohort_id`);

ALTER TABLE `bundle_plan` ADD FOREIGN KEY (`bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `bundle_plan` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `bundle_life_disability_default_plan` ADD FOREIGN KEY (`bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `bundle_disability_option` ADD FOREIGN KEY (`bundle_id`) REFERENCES `bundle` (`id`);

ALTER TABLE `bundle_disability_option` ADD FOREIGN KEY (`disability_option_id`) REFERENCES `disability_option` (`id`);

ALTER TABLE `disability_option_plan` ADD FOREIGN KEY (`disability_option_id`) REFERENCES `disability_option` (`id`);

ALTER TABLE `naics_default_bundle` ADD FOREIGN KEY (`cohort_bundle_id`) REFERENCES `cohort_bundle` (`id`);

ALTER TABLE `offering_carrier_name` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_carrier_availability` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `offering_benefit_plan_name` ADD FOREIGN KEY (`offering_benefit_plan_code`, `open_enrollment_quarter`) REFERENCES `offering_benefit_plan` (`offering_benefit_plan_code`, `open_enrollment_quarter`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`associated_offering_benefit_plan_code`, `open_enrollment_quarter`) REFERENCES `offering_benefit_plan` (`offering_benefit_plan_code`, `open_enrollment_quarter`);

ALTER TABLE `offering_base_benefit_plan_mapping` ADD FOREIGN KEY (`offering_carrier_id`) REFERENCES `offering_carrier` (`id`);

ALTER TABLE `benefit_supplement_voluntary_plan_type` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `carrier_rule` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `bundle_plan` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `bundle_life_disability_default_plan` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `disability_option_plan` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);

ALTER TABLE `offering_benefit_plan` ADD FOREIGN KEY (`benefit_type_code`) REFERENCES `benefit_type` (`benefit_type_code`);
