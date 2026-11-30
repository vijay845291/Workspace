package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.AuditLogDao;
import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.AuditChange;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.AuditService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-12 / FR-36: one insert-only row per change, with old and new values as JSON; searchable history. */
@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogDao log;
    private final Clock clock;

    @Override
    public void record(Long setupRequestId, String table, Object key, AuditAction action, Object oldValue, Object newValue) {
        var actor = Actor.current();
        log.append(setupRequestId, table, String.valueOf(key), action, oldValue, newValue, actor.id(), actor.role(), LocalDateTime.now(clock));
    }

    @Override
    public void recordAll(Long setupRequestId, String table, AuditAction action, List<AuditChange> changes) {
        if (changes.isEmpty()) return;
        var actor = Actor.current();
        log.appendAll(setupRequestId, table, action, changes, actor.id(), actor.role(), LocalDateTime.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditEntry> search(AuditFilter filter, Pageable pageable) {
        return log.search(filter, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditEntry> changesOf(Long setupRequestId, Collection<String> tables) {
        return log.changesOf(setupRequestId, tables);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditEntry> phaseHistory(Long setupRequestId) {
        return log.phaseHistory(setupRequestId);
    }
}
