package com.trinet.hw.bss.datasetup.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CancelReport(Long setupId, String reason, String cancelledBy, LocalDateTime cancelledAt,
                           List<AuditEntry> configurationLeftInPlace) {}
