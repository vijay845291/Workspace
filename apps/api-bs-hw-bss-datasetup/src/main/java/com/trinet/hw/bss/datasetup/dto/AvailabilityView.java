package com.trinet.hw.bss.datasetup.dto;

import java.time.LocalDate;

public record AvailabilityView(Long id, Long offeringCarrierId, String postalCode, String county, String stateCode,
                               LocalDate effectiveDate, LocalDate endDate) {}
