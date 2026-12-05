package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One setup: one exchange, open-enrollment quarter and plan year moving through the six phases. Related data has its own
 * endpoints (load summary, phase history, carrier mapping, going-away list). The return and failure fields come from the
 * setup's status and status reason; {@code bplPulledAt} from its latest BPL snapshot.
 */
public record SetupView(Long id, String exchange, String quarter, Integer planYear, LocalDate planYearStart, LocalDate planYearEnd,
                        RequestStatus status, Phase currentPhase, String createdBy, LocalDateTime createdAt,
                        LocalDateTime bplPulledAt, String approvedBy, LocalDateTime approvedAt, LocalDateTime activatedAt,
                        LocalDateTime completedAt, Phase returnedToPhase, String returnReason, String failureCause) {

    public static SetupView of(SetupRequest r, LocalDateTime bplPulledAt) {
        var returned = r.getStatus() == RequestStatus.RETURNED;
        var failed = r.getStatus() == RequestStatus.FAILED;
        return new SetupView(r.getId(), r.getExchangeCode(), r.getOpenEnrollmentQuarter(), r.getPlanYear(),
                r.getPlanYearStartDate(), r.getPlanYearEndDate(), r.getStatus(), r.getCurrentPhase(),
                r.getCreatedBy(), r.getCreatedAt(), bplPulledAt, r.getApprovedBy(), r.getApprovedAt(),
                r.getActivatedAt(), r.getCompletedAt(), returned ? r.getCurrentPhase() : null,
                returned ? r.getStatusReason() : null, failed ? r.getStatusReason() : null);
    }
}
