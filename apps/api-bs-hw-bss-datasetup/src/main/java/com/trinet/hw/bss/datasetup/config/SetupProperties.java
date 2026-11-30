package com.trinet.hw.bss.datasetup.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** TDD 13.5 configuration (prefix bss.setup). */
@ConfigurationProperties(prefix = "bss.setup")
public record SetupProperties(
        String businessTimezone,
        Scheduler scheduler,
        Bpl bpl,
        String snapshotDir,
        String eventTopicPrefix,
        Checks checks) {

    /**
     * Validation settings. Thresholds for PLN-06 and BPL-08 (OI-33); the lists answer OI-30 (mandatory rule keys,
     * empty = RUL-03 not run) and OI-31 (benefit types every bundle must offer).
     */
    public record Checks(int goingAwayWarnPercent, int planCountChangePercent, Duration statementTimeout,
                         List<String> requiredRuleKeys, List<String> requiredBundleBenefitTypes) {

        public List<String> requiredRuleKeys() {
            return requiredRuleKeys == null ? List.of() : requiredRuleKeys;
        }

        public List<String> requiredBundleBenefitTypes() {
            return requiredBundleBenefitTypes == null ? List.of() : requiredBundleBenefitTypes;
        }
    }

    public record Scheduler(Duration staleThreshold) {}

    public record Bpl(String mockFixtureLocation, MockBehaviour mockBehaviour) {}

    /** Lets E1 be exercised locally: NORMAL, INVALID (duplicate plan ID), UNAVAILABLE (HTTP 503). */
    public enum MockBehaviour { NORMAL, INVALID, UNAVAILABLE }
}
