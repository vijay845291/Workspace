package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.AuditChange;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** The insert-only audit log; old and new values are stored as JSON. */
public interface AuditLogDao {

    /** Appends one entry; {@code oldValue} and {@code newValue} are stored as JSON (null stays null). */
    void append(Long setupRequestId, String table, String key, AuditAction action, Object oldValue, Object newValue,
                String actor, String actorRole, LocalDateTime actedAt);

    /** Appends one entry per change of the same table and action, in one batch. */
    void appendAll(Long setupRequestId, String table, AuditAction action, List<AuditChange> changes,
                   String actor, String actorRole, LocalDateTime actedAt);

    Page<AuditEntry> search(AuditFilter filter, Pageable pageable);

    /** Data changes a setup made to the given tables, oldest first. */
    List<AuditEntry> changesOf(Long setupRequestId, Collection<String> tables);

    /** Phase and status changes of a setup, oldest first. */
    List<AuditEntry> phaseHistory(Long setupRequestId);
}
