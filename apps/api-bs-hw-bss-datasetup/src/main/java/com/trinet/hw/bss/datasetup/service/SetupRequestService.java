package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.CreateRequest;
import com.trinet.hw.bss.datasetup.dto.SetupView;
import com.trinet.hw.bss.datasetup.dto.TransitionRequest;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.dto.setup.LoadSummaryView;
import com.trinet.hw.bss.datasetup.dto.setup.PhaseChange;
import com.trinet.hw.bss.datasetup.model.RequestStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** PRD FR-02, FR-03 and the workflow events FR-21 to FR-34 — create, list and view setups, and change their state. */
public interface SetupRequestService {

    SetupView create(CreateRequest req);

    Page<SetupView> search(String exchange, String quarter, Integer planYear, RequestStatus status, Pageable pageable);

    SetupView get(Long id);

    /** What the BPL load produced (FR-05); empty counts before the load. */
    LoadSummaryView loadSummary(Long id);

    /** Phase and status changes, oldest first. */
    List<PhaseChange> phaseHistory(Long id);

    /** The setup entity, or 404. */
    SetupRequest require(Long id);

    /**
     * Applies one workflow event after checking the caller's permission for it (403) and the fields it uses (400: a field
     * the event does not use, a missing field, or reason-required). The state machine keeps its guards (409, 422, 423).
     */
    SetupView transition(Long id, TransitionRequest request);
}
