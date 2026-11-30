package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.client.SnapshotStore;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.entity.converter.JsonConverters;
import com.trinet.hw.bss.datasetup.service.FingerprintService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * FR-29 — SHA-256 over everything activation depends on, plus the setup's going-away decisions. Stored on approval and
 * compared right before activation; a difference means the setup changed after approval.
 */
@Service
@RequiredArgsConstructor
public class FingerprintServiceImpl implements FingerprintService {

    private final SetupRequestDao setups;

    @Override
    @Transactional(readOnly = true)
    public String of(SetupRequest r) {
        var parts = new ArrayList<String>();
        setups.activationInputs(r).forEach((name, rows) ->
                rows.stream().map(JsonConverters::write).sorted().forEach(row -> parts.add(name + "=" + row)));
        parts.add("goingAway=" + JsonConverters.write(r.getGoingAwayPlans()));
        return SnapshotStore.sha256(String.join("\n", parts).getBytes(StandardCharsets.UTF_8));
    }
}
