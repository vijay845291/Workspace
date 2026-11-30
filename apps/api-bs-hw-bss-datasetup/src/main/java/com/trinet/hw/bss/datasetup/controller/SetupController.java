package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Setup;
import com.trinet.hw.bss.datasetup.dto.CreateRequest;
import com.trinet.hw.bss.datasetup.dto.SetupView;
import com.trinet.hw.bss.datasetup.dto.TransitionRequest;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.setup.LoadSummaryView;
import com.trinet.hw.bss.datasetup.dto.setup.PhaseChange;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.service.SetupRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-02, FR-03, FR-05 and the workflow FR-21 to FR-34: the setups, their state changes, load summary and history. */
@RestController
@RequestMapping(Setup.ROOT)
@RequiredArgsConstructor
public class SetupController {

    private final SetupRequestService setups;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<SetupView> list(@RequestParam(required = false) String exchange,
                                        @RequestParam(required = false) String quarter,
                                        @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                        @RequestParam(required = false) RequestStatus status,
                                        @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(setups.search(exchange, quarter, planYear, status, pageable));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:request:create')")
    public SetupView create(@Valid @RequestBody CreateRequest req) {
        return setups.create(req);
    }

    @GetMapping(Setup.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public SetupView get(@PathVariable Long setupId) {
        return setups.get(setupId);
    }

    /** 202 for APPROVE and RETRY, which continue in the background. */
    @PostMapping(Setup.TRANSITIONS)
    @PreAuthorize("hasAnyAuthority('bss-setup:phase:complete', 'bss-setup:request:approve', 'bss-setup:request:admin')")
    public ResponseEntity<SetupView> transition(@PathVariable Long setupId, @Valid @RequestBody TransitionRequest req) {
        var setup = setups.transition(setupId, req);
        return ResponseEntity.status(req.event().continuesInBackground() ? HttpStatus.ACCEPTED : HttpStatus.OK).body(setup);
    }

    @GetMapping(Setup.LOAD_SUMMARY)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public LoadSummaryView loadSummary(@PathVariable Long setupId) {
        return setups.loadSummary(setupId);
    }

    @GetMapping(Setup.PHASE_HISTORY)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<PhaseChange> phaseHistory(@PathVariable Long setupId) {
        return setups.phaseHistory(setupId);
    }
}
