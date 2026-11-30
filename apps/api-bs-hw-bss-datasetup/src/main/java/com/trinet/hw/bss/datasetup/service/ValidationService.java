package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.Rule;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import java.util.List;

/** Runs the validation rule library (TDD 8.1.7) and reads stored runs (FR-40, FR-41). */
public interface ValidationService {

    /** Runs every live rule of the stage (optionally one area); stores the run unless {@code store} is false. */
    Report run(SetupRequest setup, Stage stage, Trigger trigger, String area, boolean store);

    /** A user-started, stored run for a setup whose BPL data is loaded. */
    Report runManual(Long setupRequestId, Stage stage, String area);

    /**
     * FR-40 — runs the NIGHTLY rules for the newest loaded, not cancelled setup of every exchange, quarter and plan year;
     * a blocking failure is logged as an alert. Returns the number of setups checked.
     */
    int runNightly();

    CheckResult test(Rule rule, SetupRequest setup);

    /** Stored runs of a setup, newest first (at most 200). */
    List<RunSummary> runs(Long setupRequestId, int limit);

    RunDetail runDetail(Long runId);
}
