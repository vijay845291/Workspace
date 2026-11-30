package com.trinet.hw.bss.datasetup.dto;

import java.time.LocalDate;

public record PlanRow(String code, String quarter, String name, String benefitTypeCode, Long offeringCarrierId,
                      String situs, String planCategoryCode, Boolean widelyAvailable, Boolean bundleExclusive,
                      String associatedPlanCode, LocalDate effectiveDate, LocalDate endDate, Long setupRequestId) {}
