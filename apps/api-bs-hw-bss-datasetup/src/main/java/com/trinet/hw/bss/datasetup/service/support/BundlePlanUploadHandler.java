package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Bundle plans (FR-18): each row is added like a single create; a row already in effect on the plan-year start date is skipped. */
@Component
@RequiredArgsConstructor
public class BundlePlanUploadHandler implements UploadHandler {

    private static final String RESOURCE = "bundle-plans";

    private final WorkflowService workflow;
    private final ConfigResourceService config;

    @Override
    public UploadTarget target() {
        return UploadTarget.BUNDLE_PLANS;
    }

    @Override
    public Phase phase() {
        return Phase.P04;
    }

    @Override
    public List<String> columns() {
        return List.of("bundle_id", "offering_carrier_id", "base_benefit_plan_code", "benefit_type_code");
    }

    @Override
    public List<RowOutcome> apply(Long setupId, List<Map<String, String>> rows) {
        var start = workflow.get(setupId).getPlanYearStartDate();
        var existing = new HashSet<String>();
        config.list(RESOURCE, setupId).forEach(row ->
                existing.add(key(row.get("bundleId"), row.get("offeringCarrierId"), row.get("baseBenefitPlanCode"), row.get("benefitTypeCode"))));
        return UploadHandler.eachRow(rows, values -> {
            var k = key(values.get("bundle_id"), values.get("offering_carrier_id"), values.get("base_benefit_plan_code"), values.get("benefit_type_code"));
            if (!existing.add(k)) return RowOutcome.skipped("The bundle plan already exists from " + start);
            var body = new LinkedHashMap<String, Object>();
            body.put("bundleId", values.get("bundle_id"));
            body.put("offeringCarrierId", values.get("offering_carrier_id"));
            body.put("baseBenefitPlanCode", values.get("base_benefit_plan_code"));
            body.put("benefitTypeCode", values.get("benefit_type_code"));
            config.create(RESOURCE, setupId, body);
            return null;
        });
    }

    private static String key(Object... parts) {
        return String.join("|", Arrays.stream(parts).map(String::valueOf).toList());
    }
}
