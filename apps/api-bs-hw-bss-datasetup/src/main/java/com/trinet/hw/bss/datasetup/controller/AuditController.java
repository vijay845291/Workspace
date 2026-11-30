package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Audit;
import com.trinet.hw.bss.datasetup.dto.AuditEntry;
import com.trinet.hw.bss.datasetup.dto.AuditFilter;
import com.trinet.hw.bss.datasetup.dto.common.PageResponse;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.service.AuditService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** FR-36, BR-12: every change of any setup or record, newest first, with old and new values. */
@RestController
@RequestMapping(Audit.ROOT)
@RequiredArgsConstructor
public class AuditController {

    private final AuditService audit;

    @GetMapping
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public PageResponse<AuditEntry> search(@RequestParam(required = false) Long setupId,
                                           @RequestParam(required = false) String table,
                                           @RequestParam(required = false) String key,
                                           @RequestParam(required = false) String actor,
                                           @RequestParam(required = false) AuditAction action,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
                                           @PageableDefault(size = 50) Pageable pageable) {
        return PageResponse.of(audit.search(new AuditFilter(setupId, table, key, actor, action, from, to), pageable));
    }
}
