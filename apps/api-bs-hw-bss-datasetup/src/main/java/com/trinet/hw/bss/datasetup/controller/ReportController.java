package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Reports;
import com.trinet.hw.bss.datasetup.dto.CancelReport;
import com.trinet.hw.bss.datasetup.dto.Preview;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The reports of a setup: what activation will do (FR-24), the stored full validation, reconciliation (FR-31) and cancellation (FR-33). */
@RestController
@RequestMapping(Reports.ROOT)
@RequiredArgsConstructor
public class ReportController {

    private final WorkflowService workflow;

    @GetMapping(Reports.PREVIEW)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public Preview preview(@RequestParam Long setupId) {
        return workflow.preview(setupId);
    }

    /** 404 until the full validation has run. */
    @GetMapping(Reports.VALIDATION)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public Report validation(@RequestParam Long setupId) {
        return workflow.validationReport(setupId);
    }

    /** 404 until activation has run. */
    @GetMapping(Reports.RECONCILIATION)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public Report reconciliation(@RequestParam Long setupId) {
        return workflow.reconciliationReport(setupId);
    }

    /** 409 unless the setup is cancelled. */
    @GetMapping(Reports.CANCELLATION)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public CancelReport cancellation(@RequestParam Long setupId) {
        return workflow.cancelReport(setupId);
    }
}
