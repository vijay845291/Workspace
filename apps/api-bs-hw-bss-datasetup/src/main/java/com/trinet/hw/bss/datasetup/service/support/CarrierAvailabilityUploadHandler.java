package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dto.AvailabilityRequest;
import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.dto.UploadOutcome;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.CarrierService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Offering carrier ZIP availability (FR-08): each row is added like a single add; the carrier suggestion runs once at the end. */
@Component
@RequiredArgsConstructor
public class CarrierAvailabilityUploadHandler implements UploadHandler {

    private final CarrierService carriers;

    @Override
    public UploadTarget target() {
        return UploadTarget.CARRIER_AVAILABILITY;
    }

    @Override
    public Phase phase() {
        return Phase.P02;
    }

    @Override
    public List<String> columns() {
        return List.of("offering_carrier_id", "postal_code", "county", "state_code");
    }

    @Override
    public List<RowOutcome> apply(Long setupId, List<Map<String, String>> rows) {
        var outcomes = UploadHandler.eachRow(rows, values -> {
            try {
                carriers.insertAvailability(setupId, carrierId(values.get("offering_carrier_id")),
                        new AvailabilityRequest(values.get("postal_code"), values.get("county"), values.get("state_code")));
                return null;
            } catch (ApiException e) {
                if (e.getCode() == ErrorCode.DUPLICATE) return RowOutcome.skipped(e.getMessage());
                throw e;
            }
        });
        if (outcomes.stream().anyMatch(o -> o.result() == UploadOutcome.ACCEPTED)) carriers.resuggest(setupId);
        return outcomes;
    }

    private static Long carrierId(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw ApiException.field("offering_carrier_id", "Carrier ID must be a number");
        }
    }
}
