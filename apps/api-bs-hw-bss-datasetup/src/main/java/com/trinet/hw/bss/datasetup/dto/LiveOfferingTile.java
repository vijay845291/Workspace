package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.LiveStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** One home-page tile (PRD FR-46). Dates, counts and activation are filled only for a LIVE quarter (BR-06). */
public record LiveOfferingTile(String exchange, String quarter, int planYear, LiveStatus status, LocalDate planYearStart,
                               LocalDate planYearEnd, Counts counts, Activation activation) {

    public static LiveOfferingTile notLive(String exchange, String quarter, int planYear, LiveStatus status) {
        return new LiveOfferingTile(exchange, quarter, planYear, status, null, null, null, null);
    }

    /** What is in effect on the plan-year start date: rules = rule flags + rule configs + carrier rules. */
    public record Counts(long plans, long carriers, long bundles, long rules) {}

    /** The setup that made the quarter live. */
    public record Activation(Long setupId, String approvedBy, LocalDateTime approvedAt, LocalDateTime activatedAt) {

        public static Activation of(SetupRequest setup) {
            return new Activation(setup.getId(), setup.getApprovedBy(), setup.getApprovedAt(), setup.getActivatedAt());
        }
    }
}
