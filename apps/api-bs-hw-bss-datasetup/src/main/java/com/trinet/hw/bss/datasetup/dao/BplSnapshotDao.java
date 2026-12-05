package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.model.BplPull;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** The BPL response of every load and re-pull, kept in the database with the setup it belongs to (D-39). */
public interface BplSnapshotDao {

    /** Stores the raw BPL response exactly as received; returns its SHA-256. Runs in the caller's transaction. */
    String save(Long setupRequestId, byte[] rawPayload, LocalDateTime pulledAt);

    /** The payload of the setup's most recent pull; empty before the first load. */
    Optional<BplPayload> latest(Long setupRequestId);

    /** Time and hash of the setup's most recent pull; empty before the first load. */
    Optional<BplPull> latestPull(Long setupRequestId);

    /** Time of the most recent pull per setup, for lists; setups never loaded are absent. */
    Map<Long, LocalDateTime> latestPulledAt(Collection<Long> setupRequestIds);
}
