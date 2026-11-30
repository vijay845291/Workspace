package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.CancelReport;
import com.trinet.hw.bss.datasetup.dto.Preview;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.Report;

/** The setup state machine (TDD 8.1.2) and the reports it produces. */
public interface WorkflowService {

    SetupRequest get(Long id);

    SetupRequest requireEditable(Long id, Phase phase);

    /** The checks of one phase, run now and not stored. */
    Report check(Long id, Phase phase);

    SetupRequest completePhase(Long id, Phase phase);

    Preview preview(Long id);

    /** The stored full-validation report (FR-24); 404 until it has run. */
    Report validationReport(Long id);

    /** The stored reconciliation report (FR-31); 404 until it has run. */
    Report reconciliationReport(Long id);

    SetupRequest returnTo(Long id, Phase target, String reason);

    SetupRequest approve(Long id);

    SetupRequest retry(Long id);

    SetupRequest cancel(Long id, String reason);

    /** Configuration a cancelled setup changed (FR-33); 409 unless the setup is CANCELLED. */
    CancelReport cancelReport(Long id);

    SetupRequest rePull(Long id);

    SetupRequest resolveIssue(Long id, String code, String planCode, String reason);
}
