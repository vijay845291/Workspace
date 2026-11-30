package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.PlanMappingService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Base plan corrections of the setup's new plans (FR-13, DD-10 b); the row rules live in the plan mapping service. */
@Component
@RequiredArgsConstructor
public class BaseMappingUploadHandler implements UploadHandler {

    private final PlanMappingService mapping;

    @Override
    public UploadTarget target() {
        return UploadTarget.BASE_MAPPINGS;
    }

    @Override
    public Phase phase() {
        return Phase.P03;
    }

    @Override
    public List<String> columns() {
        return List.of("plan_code", "base_plan_code", "base_plan_description");
    }

    @Override
    public List<RowOutcome> apply(Long setupId, List<Map<String, String>> rows) {
        return mapping.uploadBasePlans(setupId, rows.stream()
                .map(v -> new BasePlanUpdate(v.get("plan_code"), v.get("base_plan_code"), v.get("base_plan_description"))).toList());
    }
}
