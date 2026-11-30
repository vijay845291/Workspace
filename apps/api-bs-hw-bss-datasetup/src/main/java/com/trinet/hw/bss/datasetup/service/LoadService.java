package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import java.util.Optional;

public interface LoadService {

    /** ShedLock name shared by every setup run (load, re-pull, scheduled activation). */
    String RUN_LOCK = "bss-setup-run";

    Optional<Long> loadNextPending();

    SetupRequest rePull(Long id);
}
