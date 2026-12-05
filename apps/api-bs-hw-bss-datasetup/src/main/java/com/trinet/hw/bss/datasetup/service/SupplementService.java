package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.SupplementRequest;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView.SupplementType;
import java.util.List;

/**
 * Phase 04, FR-19: the supplements of the rule sets, by type (excess options and voluntary plan types). Reads take a setup or
 * a live quarter and optionally a rule set and a type; writes take the setup they belong to. The fields sent must fit the type.
 */
public interface SupplementService {

    /** {@code type} null: both types, excess options first. */
    List<SupplementView> supplements(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId, SupplementType type);

    SupplementView create(Long setupId, SupplementRequest req);

    /** The type names the table the id belongs to; a {@code type} in the body must match it. */
    SupplementView change(Long setupId, SupplementType type, Long supplementId, SupplementRequest req);

    void remove(Long setupId, SupplementType type, Long supplementId);
}
