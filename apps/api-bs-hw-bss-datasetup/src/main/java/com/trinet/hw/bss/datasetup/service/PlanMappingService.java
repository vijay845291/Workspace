package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingBulkChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow;
import java.util.List;

/** Phase 03: completing new plans (FR-10, FR-11, FR-13), renaming continuing plans and the going-away list (FR-12, BR-07). */
public interface PlanMappingService {

    /**
     * A change to one plan of the setup; the fields sent must fit its classification (PlanMappingChange), otherwise 400.
     * Returns the plan as the list shows it, with its name history.
     */
    PlanMappingRow change(Long setupId, String planCode, PlanMappingChange change);

    /**
     * The same change for several plans, all or none: a carrier and/or base plan for new plans, or one going-away action.
     * Plans not in the setup give 404; plans the change does not fit give 400 and are listed.
     */
    List<PlanMappingRow> changeMany(Long setupId, PlanMappingBulkChange change);

    /**
     * Base plan corrections from a CSV file (FR-13, DD-10 b), one outcome per line in order. Lines are matched to the
     * setup's new plans ignoring case and outer spaces; accepted lines are saved even when others are rejected.
     */
    List<RowOutcome> uploadBasePlans(Long setupId, List<BasePlanUpdate> lines);
}
