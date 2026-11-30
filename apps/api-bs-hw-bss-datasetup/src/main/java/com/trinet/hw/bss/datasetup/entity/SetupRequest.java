package com.trinet.hw.bss.datasetup.entity;

import com.trinet.hw.bss.datasetup.entity.converter.JsonConverters;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;

/** One yearly setup for one exchange, OE quarter and plan year (BR-01). */
@Entity
@Getter
@Setter
public class SetupRequest extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long renewalWindowId;
    private String exchangeCode;
    private String openEnrollmentQuarter;
    private Integer planYear;
    /** S — first day of the new plan year. New rows start on S, stopping rows end on S − 1. */
    private LocalDate planYearStartDate;
    private LocalDate planYearEndDate;

    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;
    @Enumerated(EnumType.STRING)
    private Phase currentPhase = Phase.P01;
    @Enumerated(EnumType.STRING)
    private Phase returnedToPhase;
    private String returnReason;
    private String failureCause;
    private int attemptNo = 1;

    private LocalDateTime bplPulledAt;
    private String bplPayloadSha256;
    private String bplPayloadLocation;

    @Convert(converter = JsonConverters.GoingAwayList.class)
    private List<GoingAwayEntry> goingAwayPlans = new ArrayList<>();
    @Convert(converter = JsonConverters.Summary.class)
    private LoadSummary loadSummary;

    private String approvedBy;
    private LocalDateTime approvedAt;
    private String approvedFingerprint;
    private LocalDateTime activatedAt;
    private LocalDateTime completedAt;

    @Convert(converter = JsonConverters.CheckReport.class)
    private Report validationReport;
    @Convert(converter = JsonConverters.CheckReport.class)
    private Report reconciliationReport;

    public LocalDate dayBeforeStart() {
        return planYearStartDate.minusDays(1);
    }

    /** E4 = approved but not activated; anything else that failed is E1. */
    public boolean failedDuringActivation() {
        return approvedAt != null && activatedAt == null;
    }

    /** Plan codes whose going-away decision is confirmed, in code order. */
    public Set<String> confirmedGoingAwayPlans() {
        return goingAwayPlans.stream().filter(e -> e.decision() == GoingAwayEntry.Decision.CONFIRMED)
                .map(GoingAwayEntry::planCode).collect(Collectors.toCollection(TreeSet::new));
    }
}
