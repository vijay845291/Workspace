package com.trinet.hw.bss.datasetup.dao.impl;

import static com.trinet.hw.bss.datasetup.util.EffectiveDates.OPEN_END;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.BaseMapping;
import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.ExistingPlan;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.repository.PlanRepository;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PlanDaoImpl implements PlanDao {

    private final PlanRepository plans;

    @Override
    public Map<String, ExistingPlan> plansInQuarter(String quarter) {
        return plans.plansInQuarter(quarter);
    }

    @Override
    public List<PlanRow> plans(String quarter, Collection<String> codes) {
        return plans.plans(quarter, codes);
    }

    @Override
    public Optional<PlanRow> plan(String quarter, String code) {
        return plans.plans(quarter, List.of(code)).stream().findFirst();
    }

    @Override
    public List<PlanRow> plansOfSetup(Long setupRequestId) {
        return plans.plansOfSetup(setupRequestId);
    }

    @Override
    public List<PlanRow> activePlans(String quarter, LocalDate on) {
        return plans.activePlans(quarter, on);
    }

    /** Two queries per page: the total and the page. */
    @Override
    public Page<PlanRow> activePlans(String quarter, LocalDate on, String search, Pageable pageable) {
        var total = plans.countActivePlans(quarter, on, search);
        var content = total == 0 ? List.<PlanRow>of()
                : plans.activePlans(quarter, on, search, pageable.getSort(), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public Map<String, List<PlanRegion>> regionsInEffect(Collection<String> codes, LocalDate on) {
        return codes.isEmpty() ? Map.of() : plans.regionsInEffect(codes, on);
    }

    @Override
    public Map<String, List<NameRow>> nameHistory(String quarter, Collection<String> codes) {
        return codes.isEmpty() ? Map.of() : plans.nameHistory(quarter, codes);
    }

    @Override
    public Optional<Long> carrierOfSamePlanInOtherQuarter(String benefitTypeCode, String name, List<String> quarters) {
        if (quarters.isEmpty() || benefitTypeCode == null || name == null) return Optional.empty();
        return plans.carrierOfSamePlanInOtherQuarter(benefitTypeCode, name, quarters);
    }

    @Override
    public void createNewPlan(BplPayload.Plan p, String quarter, LocalDate start, Long setupRequestId, String benefitTypeCode, Long carrierId) {
        var code = p.planId();
        plans.insertPlan(p, quarter, start, setupRequestId, benefitTypeCode, carrierId);
        setNameFrom(code, quarter, start, p.planName());
        if (!plans.regionsInEffect(code, start)) {
            var regions = p.regions().stream()
                    .map(r -> new PlanRegion(r.region(), r.subRegion(), Boolean.TRUE.equals(r.mandatory())))
                    .toList();
            var end = plans.nextRegionsStart(code, start).map(EffectiveDates::endBefore).orElse(OPEN_END);
            plans.insertRegions(code, start, end, regions);
        }
        if (!plans.baseMappingInEffect(code, start)) {
            var end = plans.nextBaseMappingStart(code, start).map(EffectiveDates::endBefore).orElse(OPEN_END);
            plans.insertBaseMapping(p.basePlanCode(), carrierId, code, p.basePlanDescription(), p.planName(), start, end);
        }
    }

    @Override
    public void setCarrier(String code, String quarter, LocalDate start, Long carrierId) {
        plans.setPlanCarrier(code, quarter, carrierId);
        plans.setBaseMappingCarrier(code, start, carrierId);
    }

    @Override
    public void updateNewPlan(String code, String quarter, LocalDate start, String name, String category, Boolean widelyAvailable,
                              Boolean bundleExclusive, String associatedPlanCode) {
        plans.updatePlanAttributes(code, quarter, name, category, widelyAvailable, bundleExclusive, associatedPlanCode);
        setNameFrom(code, quarter, start, name);
        plans.setBaseMappingPlanDescription(code, start, name);
    }

    @Override
    public void setAssociatedPlan(String code, String quarter, String associatedCode) {
        plans.setAssociatedPlan(code, quarter, associatedCode);
    }

    @Override
    public void setBenefitType(Long setupRequestId, Collection<String> codes, String benefitTypeCode) {
        if (codes.isEmpty()) return;
        plans.setBenefitType(setupRequestId, codes, benefitTypeCode);
    }

    @Override
    public void deleteSetupPlans(Long setupRequestId, String quarter, LocalDate start, Collection<String> codes) {
        if (codes.isEmpty()) return;
        plans.deleteSetupPlans(setupRequestId, quarter, start, codes);
    }

    @Override
    public boolean endPlan(String code, String quarter, LocalDate endDate) {
        return plans.endPlan(code, quarter, endDate) > 0;
    }

    @Override
    public Optional<String> nameFrom(String code, String quarter, LocalDate effective) {
        return plans.nameOn(code, quarter, effective);
    }

    @Override
    public void setNameFrom(String code, String quarter, LocalDate effective, String name) {
        if (plans.updateName(code, quarter, effective, name) == 0) {
            plans.insertName(code, quarter, effective, name);
        }
    }

    @Override
    public void deleteNameFrom(String code, String quarter, LocalDate effective) {
        plans.deleteName(code, quarter, effective);
    }

    @Override
    public void applyNameFrom(String code, String quarter, LocalDate effective) {
        plans.nameOn(code, quarter, effective).ifPresent(name -> plans.setPlanName(code, quarter, name));
    }

    @Override
    public List<PlanRegion> regionsFrom(String code, LocalDate effective) {
        return plans.regions(code, effective);
    }

    @Override
    public void replaceRegionsFrom(String code, LocalDate start, List<PlanRegion> regions) {
        plans.deleteRegions(code, start);
        plans.insertRegions(code, start, OPEN_END, regions);
    }

    @Override
    public List<BaseMapping> baseMappings(Collection<String> planCodes, LocalDate effective) {
        if (planCodes.isEmpty()) return List.of();
        return plans.baseMappings(planCodes, effective);
    }

    @Override
    public Map<String, String> basePlanDescriptions(Collection<String> baseCodes, LocalDate on) {
        return baseCodes.isEmpty() ? Map.of() : plans.basePlanDescriptions(baseCodes, on);
    }

    @Override
    public void updateBaseMapping(String planCode, LocalDate start, String basePlanCode, String baseDescription, String planDescription) {
        plans.updateBaseMapping(planCode, start, basePlanCode, baseDescription, planDescription);
    }

    @Override
    public void updateBasePlans(LocalDate start, List<BasePlanUpdate> updates) {
        if (!updates.isEmpty()) plans.updateBasePlans(start, updates);
    }
}
