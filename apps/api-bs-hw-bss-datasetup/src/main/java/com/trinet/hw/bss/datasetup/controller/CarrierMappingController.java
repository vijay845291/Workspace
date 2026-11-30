package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.CarrierMapping;
import com.trinet.hw.bss.datasetup.dto.CarrierMappingView;
import com.trinet.hw.bss.datasetup.service.CarrierService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 02, FR-08: each BPL carrier of the setup with the number of new plans it sends, how many of them still have no
 * offering carrier, and the offering carriers mapped to it.
 */
@RestController
@RequestMapping(CarrierMapping.ROOT)
@RequiredArgsConstructor
public class CarrierMappingController {

    private final CarrierService carriers;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<CarrierMappingView> list(@RequestParam Long setupId) {
        return carriers.carrierMappings(setupId);
    }
}
