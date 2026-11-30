package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.RenewalWindowDao;
import com.trinet.hw.bss.datasetup.dto.DatesRequest;
import com.trinet.hw.bss.datasetup.dto.WindowRequest;
import com.trinet.hw.bss.datasetup.dto.WindowView;
import com.trinet.hw.bss.datasetup.entity.RenewalWindow;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.RenewalWindowService;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RenewalWindowServiceImpl implements RenewalWindowService {

    /** PRD FR-01: a renewal window is at most three months from its open date to its close date. */
    private static final int MAX_WINDOW_MONTHS = 3;

    private final RenewalWindowDao windows;
    private final AuditService audit;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<WindowView> list() {
        return windows.findAll().stream().map(this::view).toList();
    }

    @Override
    @Transactional
    public WindowView create(WindowRequest req) {
        Exchanges.requireValid(req.exchange(), req.quarter());
        requireOrdered(req.openDate(), req.closeDate());
        windows.findByScope(req.exchange(), req.quarter(), req.planYear())
                .ifPresent(w -> { throw new ApiException(ErrorCode.DUPLICATE, "A renewal window already exists for this exchange, quarter and plan year"); });
        var w = new RenewalWindow();
        w.setExchangeCode(req.exchange());
        w.setOpenEnrollmentQuarter(req.quarter());
        w.setPlanYear(req.planYear());
        w.setOpenDate(req.openDate());
        w.setCloseDate(req.closeDate());
        windows.create(w);
        audit.record(null, "renewal_window", w.getId(), AuditAction.CREATE, null, view(w));
        return view(w);
    }

    @Override
    @Transactional
    public WindowView changeDates(Long id, DatesRequest req) {
        requireOrdered(req.openDate(), req.closeDate());
        var w = windows.findById(id).orElseThrow(() -> ApiException.notFound("Renewal window " + id));
        var before = Map.of("openDate", w.getOpenDate(), "closeDate", w.getCloseDate());
        w.setOpenDate(req.openDate());
        w.setCloseDate(req.closeDate());
        audit.record(null, "renewal_window", id, AuditAction.UPDATE, before, Map.of("openDate", req.openDate(), "closeDate", req.closeDate()));
        return view(w);
    }

    private static void requireOrdered(LocalDate open, LocalDate close) {
        if (close.isBefore(open)) {
            throw ApiException.field("closeDate", "Close date must be on or after the open date");
        }
        var latestClose = open.plusMonths(MAX_WINDOW_MONTHS);
        if (close.isAfter(latestClose)) {
            throw ApiException.field("closeDate",
                    "A renewal window can be at most " + MAX_WINDOW_MONTHS + " months long: close it on or before " + latestClose);
        }
    }

    private WindowView view(RenewalWindow w) {
        return new WindowView(w.getId(), w.getExchangeCode(), w.getOpenEnrollmentQuarter(), w.getPlanYear(),
                w.getOpenDate(), w.getCloseDate(), w.stateOn(LocalDate.now(clock)));
    }
}
