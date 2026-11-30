package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One setup: one exchange, open-enrollment quarter and plan year moving through the six phases. Related data has its own
 * endpoints (load summary, phase history, carrier mapping, going-away list).
 */
public record SetupView(Long id, String exchange, String quarter, Integer planYear, LocalDate planYearStart, LocalDate planYearEnd,
                        RequestStatus status, Phase currentPhase, int attemptNo, String createdBy, LocalDateTime createdAt,
                        LocalDateTime bplPulledAt, String approvedBy, LocalDateTime approvedAt, LocalDateTime activatedAt,
                        LocalDateTime completedAt, Phase returnedToPhase, String returnReason, String failureCause) {

    public static SetupView of(SetupRequest r) {
        return new SetupView(r.getId(), r.getExchangeCode(), r.getOpenEnrollmentQuarter(), r.getPlanYear(),
                r.getPlanYearStartDate(), r.getPlanYearEndDate(), r.getStatus(), r.getCurrentPhase(), r.getAttemptNo(),
                r.getCreatedBy(), r.getCreatedAt(), r.getBplPulledAt(), r.getApprovedBy(), r.getApprovedAt(),
                r.getActivatedAt(), r.getCompletedAt(), r.getReturnedToPhase(), r.getReturnReason(), r.getFailureCause());
    }
}
