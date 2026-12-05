package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Reports;
import com.trinet.hw.bss.datasetup.dto.CancelReport;
import com.trinet.hw.bss.datasetup.dto.Preview;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.Arrays;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The reports of a setup, one path by type: preview (what activation will do, FR-24), validation (the stored full
 * validation), reconciliation (after activation, FR-31) and cancellation (FR-33).
 */
@RestController
@RequestMapping(Reports.ROOT)
@RequiredArgsConstructor
public class ReportController {

    /** The report types, as they appear in the path. */
    public enum ReportType {
        PREVIEW, VALIDATION, RECONCILIATION, CANCELLATION;

        static ReportType of(String path) {
            return Arrays.stream(values()).filter(t -> t.name().equalsIgnoreCase(path)).findFirst()
                    .orElseThrow(() -> ApiException.notFound("Report type " + path.toLowerCase(Locale.ROOT)
                            + "; use preview, validation, reconciliation or cancellation"));
        }
    }

    private final WorkflowService workflow;

    /** validation: 404 until full validation has run; reconciliation: 404 until activation; cancellation: 409 unless cancelled. */
    @GetMapping(Reports.REPORT)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    @ApiResponse(responseCode = "200", description = "Preview for preview, Report for validation and reconciliation, CancelReport for cancellation",
            content = @Content(schema = @Schema(oneOf = {Preview.class, Report.class, CancelReport.class})))
    public Object report(@PathVariable String type, @RequestParam Long setupId) {
        return switch (ReportType.of(type)) {
            case PREVIEW -> workflow.preview(setupId);
            case VALIDATION -> workflow.validationReport(setupId);
            case RECONCILIATION -> workflow.reconciliationReport(setupId);
            case CANCELLATION -> workflow.cancelReport(setupId);
        };
    }
}
