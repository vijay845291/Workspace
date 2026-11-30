package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/**
 * Everything a rule sees for one setup: the setup, its load summary, the bound SQL parameters (see rules.yml),
 * the plans confirmed going away and, lazily, the BPL payload of the last pull.
 */
public record RuleContext(SetupRequest setup, LoadSummary summary, MapSqlParameterSource params, Set<String> confirmed,
                          Supplier<BplPayload> payload) {}
