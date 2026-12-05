package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dao.BplSnapshotDao;
import com.trinet.hw.bss.datasetup.entity.converter.JsonConverters;
import com.trinet.hw.bss.datasetup.model.BplPull;
import com.trinet.hw.bss.datasetup.repository.BplSnapshotRepository;
import com.trinet.hw.bss.datasetup.util.Hashes;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BplSnapshotDaoImpl implements BplSnapshotDao {

    private final BplSnapshotRepository snapshots;

    @Override
    public String save(Long setupRequestId, byte[] rawPayload, LocalDateTime pulledAt) {
        var sha256 = Hashes.sha256(rawPayload);
        snapshots.insert(setupRequestId, pulledAt, sha256, new String(rawPayload, StandardCharsets.UTF_8));
        return sha256;
    }

    @Override
    public Optional<BplPayload> latest(Long setupRequestId) {
        return snapshots.latestPayload(setupRequestId).map(json -> JsonConverters.read(json, BplPayload.class));
    }

    @Override
    public Optional<BplPull> latestPull(Long setupRequestId) {
        return snapshots.latestPull(setupRequestId);
    }

    @Override
    public Map<Long, LocalDateTime> latestPulledAt(Collection<Long> setupRequestIds) {
        return snapshots.latestPulledAt(setupRequestIds);
    }
}
