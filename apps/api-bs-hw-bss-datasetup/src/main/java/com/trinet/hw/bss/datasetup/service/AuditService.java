package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.AuditChange;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AuditService {

    void record(Long setupRequestId, String table, Object key, AuditAction action, Object oldValue, Object newValue);

    /** One entry per change, written in one batch (bulk writes). */
    void recordAll(Long setupRequestId, String table, AuditAction action, List<AuditChange> changes);

    Page<AuditEntry> search(AuditFilter f, Pageable pageable);

    List<AuditEntry> changesOf(Long setupRequestId, Collection<String> tables);

    List<AuditEntry> phaseHistory(Long setupRequestId);
}
