package com.trinet.hw.bss.datasetup.model;

import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import java.time.LocalDateTime;
import java.util.Set;

/** One version of a rule in the library (validation_rule). */
public record Rule(Long pk, String ruleId, int version, String area, String title, String fix, Severity severity,
                   Set<Stage> stages, Kind kind, String sql, String owner, Status status,
                   String createdBy, LocalDateTime createdAt, String approvedBy, LocalDateTime approvedAt) {

    public enum Kind { SQL, BUILT_IN }

    public enum Status { DRAFT, APPROVED, RETIRED }

    /** What started a validation run (stored with the run). */
    public enum Trigger { LOAD, PHASE, MANUAL, FULL, ACTIVATION, NIGHTLY }

    public boolean runsIn(Stage stage) {
        return stage.tags().stream().anyMatch(stages::contains);
    }
}
