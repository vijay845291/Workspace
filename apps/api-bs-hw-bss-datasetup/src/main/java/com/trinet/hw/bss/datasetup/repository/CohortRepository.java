package com.trinet.hw.bss.datasetup.repository;

import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Cohort (quarter) reference data. */
@Repository
@RequiredArgsConstructor
public class CohortRepository {

    private final JdbcTemplate jdbc;

    /** End of the cohort plan year that starts on {@code start}, when it is defined. */
    public Optional<LocalDate> planYearEnd(String quarter, LocalDate start) {
        return jdbc.query("""
                        SELECT y.end_date FROM cohort_plan_year y JOIN cohort c ON c.id = y.cohort_id
                        WHERE c.open_enrollment_quarter = ? AND y.start_date = ?""",
                        (rs, i) -> rs.getObject(1, LocalDate.class), quarter, start)
                .stream().findFirst();
    }

    /** The cohort of a quarter (the lowest id when there are several). */
    public Optional<Long> idOf(String quarter) {
        return jdbc.queryForList("SELECT id FROM cohort WHERE open_enrollment_quarter = ? ORDER BY id", Long.class, quarter)
                .stream().findFirst();
    }
}
