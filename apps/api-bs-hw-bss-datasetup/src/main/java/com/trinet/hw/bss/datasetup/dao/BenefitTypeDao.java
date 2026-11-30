package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.model.BenefitType;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** BSS benefit types and the BPL-type → BSS-type mapping (BR-08). */
public interface BenefitTypeDao {

    List<BenefitType> findAll();

    /** Adds the BPL benefit types BSS does not have yet; returns their codes in BPL order. */
    List<String> addMissing(List<BplPayload.BenefitType> types);

    /** Every type with the BSS type it resolves to: its mapped type, else itself. */
    Map<String, String> resolution();

    boolean exists(String code);

    /** The BSS type {@code code} is mapped to, if any. */
    Optional<String> mappedOf(String code);

    /** True when another type maps to {@code code}. */
    boolean isMappingTarget(String code);

    void create(String code, String name, Integer displaySequence);

    void setMapping(String code, String target);
}
