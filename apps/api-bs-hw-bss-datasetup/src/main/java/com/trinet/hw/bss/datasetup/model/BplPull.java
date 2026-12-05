package com.trinet.hw.bss.datasetup.model;

import java.time.LocalDateTime;

/** When a setup last read BPL and the SHA-256 of what it received (the latest bpl_snapshot row). */
public record BplPull(LocalDateTime pulledAt, String sha256) {}
