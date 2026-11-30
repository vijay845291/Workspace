package com.trinet.hw.bss.datasetup.service;

import java.util.Optional;

public interface ActivationService {

    Optional<Long> activateNext();

    int failStaleLoads();
}
