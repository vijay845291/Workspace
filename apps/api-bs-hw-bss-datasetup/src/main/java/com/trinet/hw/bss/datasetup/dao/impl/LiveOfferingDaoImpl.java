package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.LiveOfferingDao;
import com.trinet.hw.bss.datasetup.dto.LiveOfferingTile.Counts;
import com.trinet.hw.bss.datasetup.model.CohortPlanYear;
import com.trinet.hw.bss.datasetup.repository.LiveOfferingRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LiveOfferingDaoImpl implements LiveOfferingDao {

    private final LiveOfferingRepository live;

    @Override
    public List<CohortPlanYear> cohortPlanYears() {
        return live.cohortPlanYears();
    }

    @Override
    public List<CohortPlanYear> cohortPlanYearsStartingIn(int planYear) {
        return live.cohortPlanYearsStartingIn(planYear);
    }

    @Override
    public Map<Long, Counts> counts(Collection<Long> cohortPlanYearIds) {
        return live.counts(cohortPlanYearIds);
    }
}
