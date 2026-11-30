package com.trinet.hw.bss.datasetup.model;

import java.util.EnumSet;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * User-driven events of the setup state machine (TDD 8.1.2) with the permission each needs (TDD 14.4) and the request
 * fields it uses; every other field is rejected.
 */
@Getter
@RequiredArgsConstructor
public enum WorkflowEvent {
    COMPLETE_PHASE("bss-setup:phase:complete", EnumSet.of(Field.PHASE)),
    APPROVE("bss-setup:request:approve", EnumSet.noneOf(Field.class)),
    RETURN("bss-setup:request:approve", EnumSet.of(Field.TARGET_PHASE, Field.REASON)),
    RETRY("bss-setup:request:admin", EnumSet.noneOf(Field.class)),
    CANCEL("bss-setup:request:admin", EnumSet.of(Field.REASON)),
    RE_PULL("bss-setup:request:admin", EnumSet.noneOf(Field.class)),
    RESOLVE_ISSUE("bss-setup:request:admin", EnumSet.of(Field.ISSUE_ID, Field.REASON));

    /** Request fields an event can carry, by their JSON name. */
    @Getter
    @RequiredArgsConstructor
    public enum Field {
        PHASE("phase"), TARGET_PHASE("targetPhase"), REASON("reason"), ISSUE_ID("issueId");

        private final String json;
    }

    private final String permission;
    private final Set<Field> fields;

    /** Activation continues in the background after APPROVE (the API answers 202). */
    public boolean continuesInBackground() {
        return this == APPROVE;
    }
}
