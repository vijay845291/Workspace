package com.trinet.hw.bss.datasetup.scheduler;

import com.trinet.hw.bss.datasetup.service.ActivationService;
import com.trinet.hw.bss.datasetup.service.LoadService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls for work; ShedLock guarantees one run at a time across nodes (TDD 4, OI-28).
 * Order per run: fail stale loads, drain PENDING loads oldest first (AC-11), then drain approved activations.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bss.setup.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SetupScheduler {

    private final LoadService loads;
    private final ActivationService activations;

    @Scheduled(fixedDelayString = "${bss.setup.scheduler.poll-interval}")
    @SchedulerLock(name = LoadService.RUN_LOCK, lockAtMostFor = "PT2H")
    public void run() {
        activations.failStaleLoads();
        while (loads.loadNextPending().isPresent()) {
            // next PENDING setup
        }
        while (activations.activateNext().isPresent()) {
            // next ACTIVATING setup — each ends COMPLETED or FAILED
        }
    }
}
