package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import java.time.LocalDate;

public record WindowView(Long id, String exchange, String quarter, Integer planYear,
                         LocalDate openDate, LocalDate closeDate, RenewalWindow.State state) {}
