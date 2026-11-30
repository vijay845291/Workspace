package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Windows;
import com.trinet.hw.bss.datasetup.dto.DatesRequest;
import com.trinet.hw.bss.datasetup.dto.WindowRequest;
import com.trinet.hw.bss.datasetup.dto.WindowView;
import com.trinet.hw.bss.datasetup.service.RenewalWindowService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-01: renewal windows, which decide when a setup can be created. */
@RestController
@RequestMapping(Windows.ROOT)
@RequiredArgsConstructor
public class WindowController {

    private final RenewalWindowService windows;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<WindowView> list() {
        return windows.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:window:write')")
    public WindowView create(@Valid @RequestBody WindowRequest req) {
        return windows.create(req);
    }

    @PatchMapping(Windows.BY_ID)
    @PreAuthorize("hasAuthority('bss-setup:window:write')")
    public WindowView changeDates(@PathVariable Long windowId, @Valid @RequestBody DatesRequest req) {
        return windows.changeDates(windowId, req);
    }
}
