package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dao.BenefitTypeDao;
import com.trinet.hw.bss.datasetup.dao.BplSnapshotDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.BenefitTypeView;
import com.trinet.hw.bss.datasetup.dto.NewBenefitType;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.BenefitTypeService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BenefitTypeServiceImpl implements BenefitTypeService {

    private final BenefitTypeDao benefitTypes;
    private final PlanDao plans;
    private final WorkflowService workflow;
    private final BplSnapshotDao snapshots;
    private final AuditService audit;

    @Override
    @Transactional(readOnly = true)
    public List<BenefitTypeView> benefitTypes(Long setupRequestId) {
        var summary = Optional.ofNullable(setupRequestId).map(workflow::get).map(SetupRequest::getLoadSummary).orElseGet(LoadSummary::empty);
        Map<String, Long> used = setupRequestId == null ? Map.of() : plans.plansOfSetup(setupRequestId).stream()
                .collect(Collectors.groupingBy(p -> Objects.toString(p.benefitTypeCode(), ""), Collectors.counting()));
        return benefitTypes.findAll().stream()
                .map(b -> new BenefitTypeView(b.code(), b.name(), b.displaySequence(), b.mappedCode(),
                        summary.newBenefitTypes().contains(b.code()), used.getOrDefault(b.code(), 0L)))
                .toList();
    }

    @Override
    @Transactional
    public BenefitTypeView createBenefitType(Long setupRequestId, NewBenefitType req) {
        workflow.requireEditable(setupRequestId, Phase.P02);
        if (benefitTypes.exists(req.code())) {
            throw new ApiException(ErrorCode.DUPLICATE, "Benefit type " + req.code() + " already exists");
        }
        benefitTypes.create(req.code(), req.name().trim(), req.displaySequence());
        audit.record(setupRequestId, "benefit_type", req.code(), AuditAction.CREATE, null, req);
        return new BenefitTypeView(req.code(), req.name().trim(), req.displaySequence(), null, false, 0);
    }

    @Override
    @Transactional
    public BenefitTypeView mapBenefitType(Long setupRequestId, String code, String target) {
        var r = workflow.requireEditable(setupRequestId, Phase.P02);
        if (!r.getLoadSummary().newBenefitTypes().contains(code)) {
            throw ApiException.field("benefitTypeCode", "Only benefit types added by this setup's BPL load can be mapped");
        }
        if (target != null) {
            if (target.equals(code)) throw ApiException.field("mappedBenefitTypeCode", "A benefit type cannot map to itself");
            if (!benefitTypes.exists(target)) throw ApiException.field("mappedBenefitTypeCode", "Benefit type " + target + " does not exist");
            if (benefitTypes.mappedOf(target).isPresent()) throw ApiException.field("mappedBenefitTypeCode", target + " is itself mapped; map to a BSS type");
        }
        if (benefitTypes.isMappingTarget(code)) {
            throw ApiException.field("benefitTypeCode", "Other benefit types map to " + code + "; it cannot be mapped itself");
        }
        var before = benefitTypes.mappedOf(code).orElse(null);
        benefitTypes.setMapping(code, target);
        var newCodes = r.getLoadSummary().codesOf(Classification.NEW);
        var affected = snapshots.latest(setupRequestId).map(BplPayload::plans).orElse(List.of()).stream()
                .filter(p -> code.equals(p.benefitTypeCode()) && newCodes.contains(p.planId()))
                .map(BplPayload.Plan::planId).toList();
        plans.setBenefitType(setupRequestId, affected, target != null ? target : code);
        audit.record(setupRequestId, "benefit_type", code, AuditAction.UPDATE, mapping(before), mapping(target));
        return benefitTypes(setupRequestId).stream().filter(b -> b.code().equals(code)).findFirst().orElseThrow();
    }

    /** Audit value that keeps a null target (Map.of rejects nulls). */
    private static Map<String, Object> mapping(String target) {
        var m = new HashMap<String, Object>();
        m.put("mappedBenefitTypeCode", target);
        return m;
    }
}
