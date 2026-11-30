package com.trinet.hw.bss.datasetup.dto;

import java.time.LocalDate;

public record NameRow(String name, LocalDate effectiveDate, LocalDate endDate) {}
