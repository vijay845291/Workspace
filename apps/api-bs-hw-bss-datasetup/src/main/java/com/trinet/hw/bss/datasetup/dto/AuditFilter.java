package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.AuditAction;
import java.time.LocalDateTime;

public record AuditFilter(Long setupId, String table, String key, String actor, AuditAction action,
                     LocalDateTime from, LocalDateTime to) {}
