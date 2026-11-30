package com.trinet.hw.bss.datasetup.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import java.time.LocalDateTime;

public record AuditEntry(Long id, Long setupId, String table, String key, AuditAction action, JsonNode oldValue,
                         JsonNode newValue, String actor, String actorRole, LocalDateTime actedAt) {}
