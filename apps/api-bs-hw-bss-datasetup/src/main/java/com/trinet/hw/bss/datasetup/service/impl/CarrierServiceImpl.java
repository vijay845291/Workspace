package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.util.EffectiveDates.OPEN_END;

import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.AvailabilityRequest;
import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierMappingView;
import com.trinet.hw.bss.datasetup.dto.CarrierRequest;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.DataScope;
import com.trinet.hw.bss.datasetup.model.Include;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.CarrierService;
import com.trinet.hw.bss.datasetup.service.LiveOfferingService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import com.trinet.hw.bss.datasetup.service.support.CarrierSuggester;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CarrierServiceImpl implements CarrierService {

    private static final Pattern STATE = Pattern.compile("[A-Z]{2}");
    private static final Pattern ZIP = Pattern.compile("\\d{5}(-\\d{4})?");

    private final CarrierDao carriers;
    private final PlanDao plans;
    private final WorkflowService workflow;
    private final LiveOfferingService offerings;
    private final CarrierSuggester suggester;
    private final AuditService audit;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CarrierView> carriers(DataScope scope, String bplCarrier) {
        List<CarrierView> rows;
        Map<Long, Long> planCounts = null;
        if (scope instanceof DataScope.Setup s) {
            var r = workflow.get(s.setupRequestId());
            rows = carriers.findAll(bplCarrier, r.getPlanYearStartDate());
            planCounts = carriers.planCounts(r.getOpenEnrollmentQuarter(), r.getPlanYearStartDate(), false);
        } else if (scope instanceof DataScope.LiveQuarter q) {
            var start = offerings.requireLive(q.exchange(), q.quarter(), q.planYear()).startDate();
            rows = carriers.usedByActivePlans(q.quarter(), start, bplCarrier);
            planCounts = carriers.planCounts(q.quarter(), start, true);
        } else {
            rows = carriers.findAll(bplCarrier, null);
        }
        var names = carriers.nameHistory(rows.stream().map(CarrierView::id).toList());
        var counts = planCounts;
        return rows.stream().map(c -> c.with(names.getOrDefault(c.id(), List.of()), counts == null ? null : counts.getOrDefault(c.id(), 0L)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CarrierView carrier(Long id, Long setupId) {
        var carrier = named(id, setupId == null ? null : workflow.get(setupId).getPlanYearStartDate());
        return carrier.with(carriers.nameHistory(List.of(id)).getOrDefault(id, List.of()), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailabilityView> availability(Long carrierId, Long setupId, LocalDate asOf) {
        named(carrierId, null);
        var on = setupId != null ? workflow.get(setupId).getPlanYearStartDate() : asOf != null ? asOf : LocalDate.now(clock);
        return carriers.availabilityOn(carrierId, on);
    }

    /** {@code on} null: the carrier's latest name. */
    private CarrierView named(Long id, LocalDate on) {
        return carriers.findById(id, on).orElseThrow(() -> ApiException.notFound("Offering carrier " + id));
    }

    @Override
    @Transactional
    public CarrierView createCarrier(Long setupRequestId, CarrierRequest req) {
        var r = workflow.requireEditable(setupRequestId, Phase.P02);
        requireUniqueName(req.name(), null);
        var id = carriers.create(req.name(), req.bplCarrier(), req.exclMedPlan(), r.getPlanYearStartDate());
        audit.record(setupRequestId, "offering_carrier", id, AuditAction.CREATE, null, req);
        resuggest(r);
        return named(id, null);
    }

    @Override
    @Transactional
    public CarrierView changeCarrier(Long setupRequestId, Long id, CarrierRequest req) {
        var r = workflow.requireEditable(setupRequestId, Phase.P02);
        var before = named(id, null);
        var start = r.getPlanYearStartDate();
        if (req.name() != null && !req.name().equals(before.name())) {
            requireUniqueName(req.name(), id);
            carriers.renameFrom(id, start, req.name());
        }
        if (req.bplCarrier() != null && !req.bplCarrier().equals(before.bplCarrier())) {
            var summary = r.getLoadSummary();
            var conflicting = plans.plansOfSetup(setupRequestId).stream()
                    .filter(p -> id.equals(p.offeringCarrierId()) && !req.bplCarrier().equals(summary.bplCarrierOf().get(p.code())))
                    .map(PlanRow::code).toList();
            if (!conflicting.isEmpty()) {
                throw new ApiException(ErrorCode.CARRIER_NOT_ALLOWED, "Plans of this setup use the carrier under another BPL carrier")
                        .with("plans", conflicting);
            }
        }
        carriers.update(id, Optional.ofNullable(req.name()).orElse(before.name()),
                Optional.ofNullable(req.bplCarrier()).orElse(before.bplCarrier()),
                Optional.ofNullable(req.exclMedPlan()).orElse(before.exclMedPlan()));
        var after = named(id, null);
        audit.record(setupRequestId, "offering_carrier", id, AuditAction.UPDATE, before, after);
        resuggest(r);
        return after;
    }

    @Override
    @Transactional
    public void removeCarrier(Long setupRequestId, Long id) {
        workflow.requireEditable(setupRequestId, Phase.P02);
        var carrier = named(id, null);
        var references = carriers.references(id);
        if (!references.isEmpty()) {
            throw new ApiException(ErrorCode.CARRIER_IN_USE, "%s is in use: %s".formatted(carrier.name(), String.join(", ",
                    references.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).toList())))
                    .with("references", references);
        }
        var removed = carrier.with(carriers.nameHistory(List.of(id)).getOrDefault(id, List.of()), null);
        carriers.delete(id);
        audit.record(setupRequestId, "offering_carrier", id, AuditAction.DELETE, removed, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarrierMappingView> carrierMappings(Long setupRequestId) {
        var summary = Optional.ofNullable(workflow.get(setupRequestId).getLoadSummary()).orElseGet(LoadSummary::empty);
        var newCodes = summary.codesOf(Classification.NEW);
        var byCarrier = new TreeMap<String, List<String>>();
        summary.bplCarrierOf().forEach((plan, carrier) -> byCarrier.computeIfAbsent(carrier, c -> new ArrayList<>()).add(plan));
        var offeringCarriers = carriers.refsByBplCarrier(byCarrier.keySet());
        return byCarrier.entrySet().stream().map(e -> new CarrierMappingView(e.getKey(),
                        e.getValue().stream().filter(newCodes::contains).count(),
                        e.getValue().stream().filter(summary.unresolvedPlans()::contains).count(),
                        offeringCarriers.getOrDefault(e.getKey(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    public AvailabilityView addAvailability(Long setupRequestId, Long carrierId, AvailabilityRequest req) {
        var view = insertAvailability(setupRequestId, carrierId, req);
        resuggest(workflow.get(setupRequestId));
        return view;
    }

    @Override
    @Transactional
    public AvailabilityView insertAvailability(Long setupRequestId, Long carrierId, AvailabilityRequest req) {
        var r = workflow.requireEditable(setupRequestId, Phase.P02);
        named(carrierId, null);
        // also checked here because the CSV upload calls this without the API's request validation
        var state = req.stateCode() == null ? null : req.stateCode().trim().toUpperCase();
        if (state == null || !STATE.matcher(state).matches()) throw ApiException.field("stateCode", "State must be a 2-letter code");
        var zip = blankToNull(req.postalCode());
        if (zip != null && !ZIP.matcher(zip).matches()) throw ApiException.field("postalCode", "ZIP must be 5 digits (or ZIP+4)");
        var county = blankToNull(req.county());
        var start = r.getPlanYearStartDate();
        if (carriers.availabilityInEffect(carrierId, state, zip, county, start)) {
            throw new ApiException(ErrorCode.DUPLICATE, "This availability already exists from " + start);
        }
        var id = carriers.addAvailability(carrierId, state, zip, county, start);
        var view = new AvailabilityView(id, carrierId, zip, county, state, start, OPEN_END);
        audit.record(setupRequestId, "offering_carrier_availability", id, AuditAction.CREATE, null, view);
        return view;
    }

    @Override
    @Transactional
    public void removeAvailability(Long setupRequestId, Long carrierId, Long availabilityId) {
        var r = workflow.requireEditable(setupRequestId, Phase.P02);
        var row = carriers.findAvailability(carrierId, availabilityId)
                .orElseThrow(() -> ApiException.notFound("Availability " + availabilityId));
        if (!row.effectiveDate().isBefore(r.getPlanYearStartDate())) {
            carriers.deleteAvailability(availabilityId);
            audit.record(setupRequestId, "offering_carrier_availability", availabilityId, AuditAction.DELETE, row, null);
            return;
        }
        if (row.endDate().isBefore(r.getPlanYearStartDate())) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "This availability already ended on " + row.endDate());
        }
        carriers.endAvailability(availabilityId, r.dayBeforeStart());
        audit.record(setupRequestId, "offering_carrier_availability", availabilityId, AuditAction.UPDATE,
                Map.of("endDate", row.endDate()), Map.of("endDate", r.dayBeforeStart()));
    }

    @Override
    @Transactional
    public void resuggest(Long setupRequestId) {
        resuggest(workflow.get(setupRequestId));
    }

    private void resuggest(SetupRequest r) {
        var summary = r.getLoadSummary();
        if (summary == null || summary.unresolvedPlans().isEmpty() && summary.unmappedBplCarriers().isEmpty()) return;
        r.setLoadSummary(suggester.resuggestUnresolved(r));
    }

    private void requireUniqueName(String name, Long exceptId) {
        if (carriers.nameTaken(name, exceptId)) {
            throw new ApiException(ErrorCode.DUPLICATE, "An offering carrier named \"" + name + "\" already exists");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
