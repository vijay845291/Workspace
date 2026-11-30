package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.AvailabilityRequest;
import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierMappingView;
import com.trinet.hw.bss.datasetup.dto.CarrierRequest;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.model.DataScope;
import com.trinet.hw.bss.datasetup.model.Include;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Phase 02 — offering carriers with name history and ZIP availability (FR-08, BR-09), and the carriers of a live quarter
 * (FR-46). Writes start on the setup's plan year start date and are audited against it; every change that can resolve a
 * carrier re-runs the suggestion for the setup's unresolved plans.
 */
public interface CarrierService {

    /**
     * Carriers in the scope, by name: every carrier (unscoped, or named as on the setup's plan-year start date), or the
     * carriers of a live quarter's plans (404 unless LIVE). {@code planCount} needs a scope.
     */
    List<CarrierView> carriers(DataScope scope, String bplCarrier);

    /** The carrier named as on the setup's plan-year start date (without a setup: its latest name), with every name row. */
    CarrierView carrier(Long id, Long setupId);

    /** ZIP and county rows in effect on the setup's plan-year start date; without a setup on {@code asOf} (default today). */
    List<AvailabilityView> availability(Long carrierId, Long setupId, LocalDate asOf);

    CarrierView createCarrier(Long setupRequestId, CarrierRequest req);

    /**
     * A rename keeps history: the open name row ends the day before the new plan year starts and the new name starts
     * on the plan year start date (a row that already starts then is changed in place).
     */
    CarrierView changeCarrier(Long setupRequestId, Long id, CarrierRequest req);

    /**
     * DD-9 b — removes a carrier created by mistake, with its name rows, only while no row on any date refers to it
     * (409 carrier-in-use with the count per table). Phase 02 must be editable.
     */
    void removeCarrier(Long setupRequestId, Long id);

    /** FR-08 — BPL carriers of the setup with the offering carriers each maps to. */
    List<CarrierMappingView> carrierMappings(Long setupRequestId);

    AvailabilityView addAvailability(Long setupRequestId, Long carrierId, AvailabilityRequest req);

    /** One availability row from the plan year start date, without re-suggesting (the CSV upload re-suggests once at the end). */
    AvailabilityView insertAvailability(Long setupRequestId, Long carrierId, AvailabilityRequest req);

    /** Rows added by this setup are deleted; rows already in effect end the day before the new plan year starts (BR-03). */
    void removeAvailability(Long setupRequestId, Long carrierId, Long availabilityId);

    void resuggest(Long setupRequestId);
}
