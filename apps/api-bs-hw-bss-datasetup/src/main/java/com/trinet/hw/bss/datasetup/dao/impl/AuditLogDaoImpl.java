package com.trinet.hw.bss.datasetup.dao.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trinet.hw.bss.datasetup.dao.AuditLogDao;
import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.AuditChange;
import com.trinet.hw.bss.datasetup.repository.AuditLogRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuditLogDaoImpl implements AuditLogDao {

    private final AuditLogRepository log;
    private final ObjectMapper mapper;

    @Override
    public void append(Long setupRequestId, String table, String key, AuditAction action, Object oldValue, Object newValue,
                       String actor, String actorRole, LocalDateTime actedAt) {
        log.insert(setupRequestId, table, key, action, json(oldValue), json(newValue), actor, actorRole, actedAt);
    }

    @Override
    public void appendAll(Long setupRequestId, String table, AuditAction action, List<AuditChange> changes,
                          String actor, String actorRole, LocalDateTime actedAt) {
        log.insertAll(setupRequestId, table, action, changes.stream()
                .map(c -> new AuditLogRepository.Row(c.key(), json(c.oldValue()), json(c.newValue()))).toList(), actor, actorRole, actedAt);
    }

    @Override
    public Page<AuditEntry> search(AuditFilter filter, Pageable pageable) {
        return log.search(filter, pageable);
    }

    @Override
    public List<AuditEntry> changesOf(Long setupRequestId, Collection<String> tables) {
        return log.changesOf(setupRequestId, tables);
    }

    @Override
    public List<AuditEntry> phaseHistory(Long setupRequestId) {
        return log.phaseHistory(setupRequestId);
    }

    private String json(Object value) {
        if (value == null) return null;
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise audit value", e);
        }
    }
}
