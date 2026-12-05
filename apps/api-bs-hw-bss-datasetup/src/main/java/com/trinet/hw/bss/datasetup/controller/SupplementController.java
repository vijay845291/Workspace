package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Supplements;
import com.trinet.hw.bss.datasetup.dto.config.SupplementRequest;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView.SupplementType;
import com.trinet.hw.bss.datasetup.service.SupplementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 04, FR-19: the supplements of the rule sets in one resource, told apart by {@code type}: EXCESS (excess options) and
 * VOLUNTARY (voluntary plan types). Reads take setupId, or exchange, quarter and planYear of a live quarter, and optionally
 * ruleSetId and type. Writes take the setup they belong to; a change or removal names the type, because each type keeps its
 * own ids.
 */
@RestController
@RequestMapping(Supplements.ROOT)
@RequiredArgsConstructor
public class SupplementController {

    private final SupplementService supplements;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<SupplementView> list(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                     @RequestParam(required = false) String quarter,
                                     @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                     @RequestParam(required = false) Long ruleSetId,
                                     @RequestParam(required = false) SupplementType type) {
        return supplements.supplements(setupId, exchange, quarter, planYear, ruleSetId, type);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public SupplementView create(@RequestParam Long setupId, @Valid @RequestBody SupplementRequest req) {
        return supplements.create(setupId, req);
    }

    /** Only the fields sent change; they must fit the type. */
    @PatchMapping(Supplements.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public SupplementView change(@PathVariable Long supplementId, @RequestParam SupplementType type, @RequestParam Long setupId,
                                 @Valid @RequestBody SupplementRequest req) {
        return supplements.change(setupId, type, supplementId, req);
    }

    /** A supplement this setup added is deleted; one already in effect ends the day before the plan year starts. */
    @DeleteMapping(Supplements.BY_ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable Long supplementId, @RequestParam SupplementType type, @RequestParam Long setupId) {
        supplements.remove(setupId, type, supplementId);
    }
}
