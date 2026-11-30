package com.trinet.hw.bss.datasetup.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class RenewalWindow extends AuditedEntity {

    public enum State { OPENS_LATER, OPEN, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String exchangeCode;
    private String openEnrollmentQuarter;
    private Integer planYear;
    private LocalDate openDate;
    private LocalDate closeDate;

    /** FR-RW-05: inclusive dates, evaluated in the business timezone. */
    public State stateOn(LocalDate today) {
        if (today.isBefore(openDate)) return State.OPENS_LATER;
        return today.isAfter(closeDate) ? State.CLOSED : State.OPEN;
    }
}
