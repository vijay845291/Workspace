package com.trinet.hw.bss.datasetup.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;
import java.util.List;

/** The results of one validation run; {@code runId} points to validation_run when the run was stored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Report(String stage, LocalDateTime runAt, List<CheckResult> checks, Long runId) {

    public boolean hasBlockingFailure() {
        return checks.stream().anyMatch(CheckResult::blocks);
    }

    public List<CheckResult> getBlockingFailures() {
        return checks.stream().filter(CheckResult::blocks).toList();
    }
}
