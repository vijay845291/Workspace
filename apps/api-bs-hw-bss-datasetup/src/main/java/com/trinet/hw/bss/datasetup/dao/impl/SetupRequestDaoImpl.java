package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import com.trinet.hw.bss.datasetup.repository.ActivationInputRepository;
import com.trinet.hw.bss.datasetup.repository.CohortRepository;
import com.trinet.hw.bss.datasetup.repository.SetupRequestRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SetupRequestDaoImpl implements SetupRequestDao {

    private final SetupRequestRepository requests;
    private final CohortRepository cohorts;
    private final ActivationInputRepository activationInputs;

    @Override
    public Optional<SetupRequest> findById(Long id) {
        return requests.findById(id);
    }

    @Override
    public SetupRequest create(SetupRequest setup) {
        return requests.saveAndFlush(setup);
    }

    @Override
    public Page<SetupRequest> search(String exchange, String quarter, Integer planYear, RequestStatus status, Pageable pageable) {
        return requests.search(exchange, quarter, planYear, status, pageable);
    }

    @Override
    public Optional<SetupRequest> findOldest(RequestStatus status) {
        return requests.findFirstByStatusOrderByCreatedAtAscIdAsc(status);
    }

    @Override
    public List<SetupRequest> findNotUpdatedSince(RequestStatus status, LocalDateTime before) {
        return requests.findByStatusAndUpdatedAtBefore(status, before);
    }

    @Override
    public Optional<SetupRequest> findInScope(String exchange, String quarter, Integer planYear, RequestStatus excluded) {
        return requests.findFirstByExchangeCodeAndOpenEnrollmentQuarterAndPlanYearAndStatusNot(exchange, quarter, planYear, excluded);
    }

    @Override
    public List<SetupRequest> findInPlanYear(Integer planYear, RequestStatus excluded) {
        return requests.findByPlanYearAndStatusNot(planYear, excluded);
    }

    @Override
    public List<SetupRequest> findNotActivated(RequestStatus excluded) {
        return requests.findByStatusNotAndActivatedAtIsNull(excluded);
    }

    @Override
    public List<SetupRequest> findLatestLoadedPerScope(RequestStatus excluded) {
        return requests.findLatestLoadedPerScope(excluded);
    }

    @Override
    public Optional<LocalDate> cohortPlanYearEnd(String quarter, LocalDate start) {
        return cohorts.planYearEnd(quarter, start);
    }

    @Override
    public Optional<Long> cohortIdOf(String quarter) {
        return cohorts.idOf(quarter);
    }

    @Override
    public Map<String, List<Map<String, Object>>> activationInputs(SetupRequest setup) {
        return activationInputs.rowsOf(setup);
    }
}
