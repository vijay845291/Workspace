package com.trinet.hw.bss.datasetup.dto.setup;

import java.time.LocalDateTime;

/**
 * One step in a setup's history: a phase change ({@code type} PHASE, from and to are phases) or a status change
 * ({@code type} STATUS, from and to are statuses). {@code reason} is set when the step was a return or a cancel.
 */
public record PhaseChange(Type type, String from, String to, String reason, String actor, String actorRole, LocalDateTime actedAt) {

    public enum Type { PHASE, STATUS }
}
