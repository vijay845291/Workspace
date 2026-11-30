package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Child;
import com.trinet.hw.bss.datasetup.helper.ResourceDef.Ref;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Rows of the Phase 04 configuration tables described by {@link ResourceDef}, as column-name maps with java.time values.
 * Owns their effective dating: new rows and new versions start on the plan year start date and are open-ended;
 * ended rows end the day before it.
 */
public interface ConfigResourceDao {

    /** Rows in effect on {@code on} (dated tables), by id. */
    List<Map<String, Object>> list(ResourceDef def, LocalDate on);

    /** Rows of one cohort, by id: of every date, or with {@code on}, only those in effect that day. */
    List<Map<String, Object>> listForCohort(ResourceDef def, Long cohortId, LocalDate on);

    Optional<Map<String, Object>> find(ResourceDef def, Long id);

    /** Inserts a row (dated tables: in effect from {@code start}, open-ended); returns its id. */
    long create(ResourceDef def, Map<String, Object> values, LocalDate start);

    /** Ends row {@code id} the day before {@code start} and inserts {@code values} as its next version from {@code start}; returns the new id. */
    long newVersion(ResourceDef def, Long id, Map<String, Object> values, LocalDate start);

    /** Changes the given columns of a row in place. */
    void update(ResourceDef def, Long id, Map<String, Object> changes);

    /** Ends a row the day before {@code start}. */
    void endBefore(ResourceDef def, Long id, LocalDate start);

    /** Deletes one row; a DataIntegrityViolationException means other rows still point to it. */
    void delete(ResourceDef def, Long id);

    /** Ids of the child rows pointing to {@code parentId}; with {@code inEffectFrom}, only those not ended before it. */
    List<Long> childIds(Child child, Long parentId, LocalDate inEffectFrom);

    /** True when the referenced row exists (and, for a dated table, is in effect on {@code on}). */
    boolean referenceExists(Ref ref, Object value, boolean dated, LocalDate on);

    /** Context for the catalog's cross-row validators. */
    ResourceDef.Ctx validationContext(SetupRequest setup);
}
