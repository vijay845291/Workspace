package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.model.Evaluated;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Stored validation runs with their results and the rule versions they used. */
public interface ValidationRunDao {

    /** Stores a run with its totals and one result per rule; returns the run id. */
    long save(Long setupId, Trigger trigger, Stage stage, String area, LocalDateTime started, List<Evaluated> results);

    /** The setup's runs, newest first, at most {@code limit}. */
    List<RunSummary> forSetup(Long setupId, int limit);

    Optional<RunDetail> detail(Long runId);

    /** The report of the setup's most recent stored run of this trigger (FULL = validation, ACTIVATION = reconciliation). */
    Optional<Report> latestReport(Long setupId, Trigger trigger);
}
