package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.PlanMapping;
import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingBulkChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingFilter;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingList;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow.Classification;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.PlanMappingService;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import com.trinet.hw.bss.datasetup.service.UploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Phase 03, FR-10 to FR-13: the plans of a setup in one list, whatever their classification (NEW, CONTINUING, RENAMED,
 * GOING_AWAY). New plans get a carrier, attributes, regions and a base plan; continuing plans a new name or an end by hand;
 * going-away plans a decision. Every call names the setup.
 */
@RestController
@RequestMapping(PlanMapping.ROOT)
@RequiredArgsConstructor
public class PlanMappingController {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PlanQueryService plans;
    private final PlanMappingService mapping;
    private final UploadService uploads;

    /** One page of plans, sorted by code or name, with the counts of every classification for the tiles. */
    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PlanMappingList list(@RequestParam Long setupId,
                                @RequestParam(required = false) Classification classification,
                                @RequestParam(defaultValue = "false") boolean withoutCarrier,
                                @RequestParam(required = false) Decision decision,
                                @RequestParam(required = false) @Size(max = 100) String search,
                                @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
        return plans.planMapping(setupId, new PlanMappingFilter(classification, withoutCarrier, decision, search), pageable);
    }

    /** One plan of any classification, with its name history. */
    @GetMapping(PlanMapping.PLAN)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PlanMappingRow get(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId) {
        return plans.planMapping(setupId, List.of(planCode)).get(0);
    }

    /** Only the fields sent change, and they must fit the plan's classification. */
    @PatchMapping(PlanMapping.PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public PlanMappingRow change(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId,
                                 @Valid @RequestBody PlanMappingChange req) {
        return mapping.change(setupId, planCode, req);
    }

    /** The same change for several plans, all or none. */
    @PatchMapping
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public List<PlanMappingRow> changeMany(@RequestParam Long setupId, @Valid @RequestBody PlanMappingBulkChange req) {
        return mapping.changeMany(setupId, req);
    }

    /** CSV columns plan_code, base_plan_code, base_plan_description; one result per row. */
    @PostMapping(path = PlanMapping.BASE_PLANS_IMPORT, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public UploadResult importBasePlans(@RequestParam Long setupId, @RequestPart("file") MultipartFile file) {
        return uploads.upload(UploadTarget.BASE_MAPPINGS, setupId, file);
    }
}
