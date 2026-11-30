package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Validation;
import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunRequest;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.service.ValidationService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-21, FR-40, FR-41: a phase's checks run now, validation runs started by a user, and every stored run. */
@RestController
@RequestMapping(Validation.ROOT)
@RequiredArgsConstructor
public class ValidationController {

    private final WorkflowService workflow;
    private final ValidationService validation;

    /** Not stored. P03 includes the P02 rules. */
    @GetMapping(Validation.CHECKS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public Report checks(@RequestParam Long setupId, @RequestParam Phase phase) {
        return workflow.check(setupId, phase);
    }

    /** Newest first. */
    @GetMapping(Validation.RUNS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<RunSummary> runs(@RequestParam Long setupId, @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return validation.runs(setupId, limit);
    }

    /** Read-only against the data; the run is stored. */
    @PostMapping(Validation.RUNS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:validation:run')")
    public Report run(@RequestParam Long setupId, @Valid @RequestBody RunRequest req) {
        return validation.runManual(setupId, req.stage(), req.area());
    }

    @GetMapping(Validation.RUN)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public RunDetail run(@PathVariable Long runId) {
        return validation.runDetail(runId);
    }
}
