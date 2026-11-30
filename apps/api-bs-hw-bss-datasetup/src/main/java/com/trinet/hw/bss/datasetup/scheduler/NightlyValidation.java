package com.trinet.hw.bss.datasetup.scheduler;

import com.trinet.hw.bss.datasetup.service.ValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * FR-40 — every night, the NIGHTLY rules run for the latest setup of every exchange, quarter and plan year, so a
 * change made outside the tool is found even after a setup is completed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bss.setup.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class NightlyValidation {

    private final ValidationService engine;

    @Scheduled(cron = "${bss.setup.checks.nightly-cron}")
    @SchedulerLock(name = "bss-validation-nightly", lockAtMostFor = "PT1H")
    public void run() {
        log.info("Nightly validation ran for {} setup(s)", engine.runNightly());
    }
}
