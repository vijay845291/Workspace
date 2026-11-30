package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.PlanMapping;
import com.trinet.hw.bss.datasetup.dto.PlanBulkChange;
import com.trinet.hw.bss.datasetup.dto.PlanChange;
import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.dto.plan.ContinuingPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.EndPlansRequest;
import com.trinet.hw.bss.datasetup.dto.plan.GoingAwayDecisionRequest;
import com.trinet.hw.bss.datasetup.dto.plan.GoingAwayPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.NewPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingSummary;
import com.trinet.hw.bss.datasetup.dto.plan.RenameRequest;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Phase 03, FR-10 to FR-13: the plans of a setup in three lists. New plans get a carrier, attributes, regions and a base
 * plan; continuing plans can take a new name; the going-away list holds plans BPL no longer sends and plans ended by hand.
 * Every call names the setup; lists are paged and sorted by {@code code} or {@code name}.
 */
@RestController
@RequestMapping(PlanMapping.ROOT)
@RequiredArgsConstructor
public class PlanMappingController {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PlanQueryService plans;
    private final PlanMappingService mapping;
    private final UploadService uploads;

    @GetMapping(PlanMapping.SUMMARY)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PlanMappingSummary summary(@RequestParam Long setupId) {
        return plans.summary(setupId);
    }

    // ---------- new plans ----------

    @GetMapping(PlanMapping.NEW)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<NewPlanView> newPlans(@RequestParam Long setupId,
                                              @RequestParam(required = false) @Size(max = 100) String search,
                                              @RequestParam(defaultValue = "false") boolean withoutCarrier,
                                              @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        requireSize(pageable);
        return PageResponse.of(plans.newPlans(setupId, search, withoutCarrier, pageable));
    }

    @GetMapping(PlanMapping.NEW_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public NewPlanView newPlan(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId) {
        return plans.newPlans(setupId, List.of(planCode)).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("New plan " + planCode + " of setup " + setupId));
    }

    @PatchMapping(PlanMapping.NEW_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public NewPlanView changeNewPlan(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId,
                                     @Valid @RequestBody PlanChange req) {
        return mapping.changeNewPlan(setupId, planCode, req);
    }

    /** The same carrier, base plan or both for several new plans, all or none. */
    @PatchMapping(PlanMapping.NEW)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public List<NewPlanView> changeNewPlans(@RequestParam Long setupId, @Valid @RequestBody PlanBulkChange req) {
        return mapping.changeNewPlans(setupId, req);
    }

    /** CSV columns plan_code, base_plan_code, base_plan_description; one result per row. */
    @PostMapping(path = PlanMapping.BASE_PLANS_IMPORT, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public UploadResult importBasePlans(@RequestParam Long setupId, @RequestPart("file") MultipartFile file) {
        return uploads.upload(UploadTarget.BASE_MAPPINGS, setupId, file);
    }

    // ---------- continuing plans ----------

    @GetMapping(PlanMapping.CONTINUE)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<ContinuingPlanView> continuingPlans(@RequestParam Long setupId,
                                                            @RequestParam(required = false) @Size(max = 100) String search,
                                                            @RequestParam(defaultValue = "false") boolean renamed,
                                                            @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        requireSize(pageable);
        return PageResponse.of(plans.continuingPlans(setupId, search, renamed, pageable));
    }

    /** With every name the plan has had. */
    @GetMapping(PlanMapping.CONTINUE_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public ContinuingPlanView continuingPlan(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId) {
        return plans.continuingPlan(setupId, planCode);
    }

    @PatchMapping(PlanMapping.CONTINUE_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public ContinuingPlanView rename(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId,
                                     @Valid @RequestBody RenameRequest req) {
        return mapping.rename(setupId, planCode, req.newName());
    }

    // ---------- going away ----------

    @GetMapping(PlanMapping.GOING_AWAY)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<GoingAwayPlanView> goingAway(@RequestParam Long setupId,
                                                     @RequestParam(required = false) Decision decision,
                                                     @RequestParam(required = false) @Size(max = 100) String search,
                                                     @PageableDefault(size = 50, sort = "code") Pageable pageable) {
        requireSize(pageable);
        return PageResponse.of(plans.goingAwayPlans(setupId, decision, search, pageable));
    }

    /** Ends continuing plans by hand; they join the list as CONFIRMED. */
    @PostMapping(PlanMapping.GOING_AWAY)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public List<GoingAwayPlanView> endPlans(@RequestParam Long setupId, @Valid @RequestBody EndPlansRequest req) {
        return mapping.endPlans(setupId, req.planCodes(), req.reason());
    }

    /** One decision for several entries, all or none. */
    @PatchMapping(PlanMapping.GOING_AWAY)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public List<GoingAwayPlanView> decideMany(@RequestParam Long setupId, @Valid @RequestBody GoingAwayDecisionRequest req) {
        if (req.planCodes() == null || req.planCodes().isEmpty()) throw ApiException.field("planCodes", "Choose at least one plan");
        return mapping.decide(setupId, req.planCodes(), req.decision(), req.reason());
    }

    @PutMapping(PlanMapping.GOING_AWAY_PLAN)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public GoingAwayPlanView decide(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId,
                                    @Valid @RequestBody GoingAwayDecisionRequest req) {
        if (req.planCodes() != null) throw ApiException.field("planCodes", "The plan is in the path; planCodes goes only to the list");
        return mapping.decide(setupId, List.of(planCode), req.decision(), req.reason()).get(0);
    }

    /** Only for a plan a user ended by hand. */
    @DeleteMapping(PlanMapping.GOING_AWAY_PLAN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable @Size(max = 24) String planCode, @RequestParam Long setupId) {
        mapping.removeGoingAway(setupId, planCode);
    }

    private static void requireSize(Pageable pageable) {
        if (pageable.getPageSize() > MAX_PAGE_SIZE) throw ApiException.field("size", "Page size is at most " + MAX_PAGE_SIZE);
    }
}
