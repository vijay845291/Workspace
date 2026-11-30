package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SetupRequestRepository extends JpaRepository<SetupRequest, Long> {

    Optional<SetupRequest> findFirstByStatusOrderByCreatedAtAscIdAsc(RequestStatus status);

    List<SetupRequest> findByStatusAndUpdatedAtBefore(RequestStatus status, LocalDateTime before);

    Optional<SetupRequest> findFirstByExchangeCodeAndOpenEnrollmentQuarterAndPlanYearAndStatusNot(
            String exchange, String quarter, Integer planYear, RequestStatus status);

    List<SetupRequest> findByPlanYearAndStatusNot(Integer planYear, RequestStatus status);

    List<SetupRequest> findByStatusNotAndActivatedAtIsNull(RequestStatus status);

    @Query("""
            select r from SetupRequest r
            where (:exchange is null or r.exchangeCode = :exchange)
              and (:quarter is null or r.openEnrollmentQuarter = :quarter)
              and (:planYear is null or r.planYear = :planYear)
              and (:status is null or r.status = :status)""")
    Page<SetupRequest> search(String exchange, String quarter, Integer planYear, RequestStatus status, Pageable pageable);

    /** Per exchange, quarter and plan year: the newest loaded setup whose status is not {@code excluded}, oldest scope first. */
    @Query("""
            select r from SetupRequest r
            where r.status <> :excluded and r.loadSummary is not null
              and r.id = (select max(x.id) from SetupRequest x
                          where x.exchangeCode = r.exchangeCode and x.openEnrollmentQuarter = r.openEnrollmentQuarter
                            and x.planYear = r.planYear and x.status <> :excluded and x.loadSummary is not null)
            order by r.id""")
    List<SetupRequest> findLatestLoadedPerScope(RequestStatus excluded);
}
