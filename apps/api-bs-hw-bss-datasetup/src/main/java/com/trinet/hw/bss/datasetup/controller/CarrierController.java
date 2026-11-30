package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Carrier;
import com.trinet.hw.bss.datasetup.dto.AvailabilityRequest;
import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierRequest;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.dto.OnCreate;
import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.model.DataScope;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.CarrierService;
import com.trinet.hw.bss.datasetup.service.UploadService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Phase 02, FR-08, BR-09: offering carriers with their names and ZIP availability. Reads take a setup or a live quarter;
 * writes take the setup they belong to and start on its plan-year start date.
 */
@RestController
@RequestMapping(Carrier.ROOT)
@RequiredArgsConstructor
public class CarrierController {

    private final CarrierService carriers;
    private final UploadService uploads;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<CarrierView> list(@RequestParam(required = false) Long setupId,
                                  @RequestParam(required = false) String exchange,
                                  @RequestParam(required = false) String quarter,
                                  @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                  @RequestParam(required = false) String bplCarrier) {
        return carriers.carriers(DataScope.of(setupId, exchange, quarter, planYear), bplCarrier);
    }

    @GetMapping(Carrier.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public CarrierView get(@PathVariable Long carrierId, @RequestParam(required = false) Long setupId) {
        return carriers.carrier(carrierId, setupId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CarrierView create(@RequestParam Long setupId, @Validated(OnCreate.class) @RequestBody CarrierRequest req) {
        return carriers.createCarrier(setupId, req);
    }

    /** A new name starts on the plan-year start date; the old name stays in the history. */
    @PatchMapping(Carrier.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CarrierView change(@PathVariable Long carrierId, @RequestParam Long setupId, @Valid @RequestBody CarrierRequest req) {
        return carriers.changeCarrier(setupId, carrierId, req);
    }

    /** Only a carrier nothing refers to on any date (409 carrier-in-use otherwise). */
    @DeleteMapping(Carrier.BY_ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void remove(@PathVariable Long carrierId, @RequestParam Long setupId) {
        carriers.removeCarrier(setupId, carrierId);
    }

    /** On the setup's plan-year start date; without a setup on {@code asOf} (default today). */
    @GetMapping(Carrier.AVAILABILITY)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<AvailabilityView> availability(@PathVariable Long carrierId, @RequestParam(required = false) Long setupId,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return carriers.availability(carrierId, setupId, asOf);
    }

    @PostMapping(Carrier.AVAILABILITY)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public AvailabilityView addAvailability(@PathVariable Long carrierId, @RequestParam Long setupId, @Valid @RequestBody AvailabilityRequest req) {
        return carriers.addAvailability(setupId, carrierId, req);
    }

    /** A row this setup added is deleted; a row already in effect ends the day before the plan year starts. */
    @DeleteMapping(Carrier.AVAILABILITY_ROW)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeAvailability(@PathVariable Long carrierId, @PathVariable Long rowId, @RequestParam Long setupId) {
        carriers.removeAvailability(setupId, carrierId, rowId);
    }

    /** ZIP availability of many carriers from a CSV file; one result per row. */
    @PostMapping(path = Carrier.AVAILABILITY_IMPORT, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public UploadResult importAvailability(@RequestParam Long setupId, @RequestPart("file") MultipartFile file) {
        return uploads.upload(UploadTarget.CARRIER_AVAILABILITY, setupId, file);
    }
}
