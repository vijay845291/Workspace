package com.trinet.hw.bss.datasetup.service;

import java.util.List;
import java.util.Map;

/**
 * Writes to one plan-year configuration table with the effective-dated change rule (BR-03), validation and audit. The
 * Phase 04 category services and the uploads write through it.
 */
public interface ConfigResourceService {

    /** Rows of one table in effect on the setup's plan-year start date. */
    List<Map<String, Object>> list(String path, Long setupId);

    Map<String, Object> get(String path, Long id);

    Map<String, Object> create(String path, Long setupId, Map<String, Object> body);

    Map<String, Object> change(String path, Long id, Long setupId, Map<String, Object> body);

    void end(String path, Long id, Long setupId);

    void delete(String path, Long id, Long setupId);

    /**
     * Takes a row out of the new plan year: a row already in effect ends the day before it starts (cascading to its
     * children); a row this setup added, or an undated row, is deleted.
     */
    void remove(String path, Long id, Long setupId);
}
