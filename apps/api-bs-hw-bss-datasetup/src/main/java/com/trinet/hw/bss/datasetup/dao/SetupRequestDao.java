package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Setup requests with the cohort reference data they are scoped by and the rows their activation depends on.
 * Returned setups are managed: changes made inside the caller's transaction are saved when it commits.
 */
public interface SetupRequestDao {

    Optional<SetupRequest> findById(Long id);

    /** Saves a new setup at once, so its id and audit columns are set on return. */
    SetupRequest create(SetupRequest setup);

    Page<SetupRequest> search(String exchange, String quarter, Integer planYear, RequestStatus status, Pageable pageable);

    /** The oldest setup in {@code status} (by creation, then id). */
    Optional<SetupRequest> findOldest(RequestStatus status);

    List<SetupRequest> findNotUpdatedSince(RequestStatus status, LocalDateTime before);

    /** A setup for the exchange, quarter and plan year whose status is not {@code excluded}. */
    Optional<SetupRequest> findInScope(String exchange, String quarter, Integer planYear, RequestStatus excluded);

    /** Setups of a plan year whose status is not {@code excluded}; at most one per exchange and quarter when excluding CANCELLED. */
    List<SetupRequest> findInPlanYear(Integer planYear, RequestStatus excluded);

    /** Setups not yet activated whose status is not {@code excluded}, for every plan year. */
    List<SetupRequest> findNotActivated(RequestStatus excluded);

    /** For every exchange, quarter and plan year, the newest setup with BPL data loaded whose status is not {@code excluded}; by id. */
    List<SetupRequest> findLatestLoadedPerScope(RequestStatus excluded);

    /** End of the cohort plan year of {@code quarter} that starts on {@code start}, when it is defined. */
    Optional<LocalDate> cohortPlanYearEnd(String quarter, LocalDate start);

    Optional<Long> cohortIdOf(String quarter);

    /** Every row the setup's activation depends on, grouped by name (FR-29 fingerprint input). */
    Map<String, List<Map<String, Object>>> activationInputs(SetupRequest setup);
}
