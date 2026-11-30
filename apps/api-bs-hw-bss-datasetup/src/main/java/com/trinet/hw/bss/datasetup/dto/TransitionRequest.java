package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.WorkflowEvent;
import com.trinet.hw.bss.datasetup.model.WorkflowEvent.Field;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.EnumSet;
import java.util.Set;

/** One workflow event; which of the other fields it needs is defined on {@link WorkflowEvent}. */
public record TransitionRequest(@NotNull(message = "Event is required") WorkflowEvent event,
                                Phase phase,
                                Phase targetPhase,
                                @Size(max = 1000) String reason,
                                @Size(max = 100) String issueId) {

    /** The fields the client sent (a blank reason counts as not sent, so it gives reason-required). */
    public Set<Field> sentFields() {
        var sent = EnumSet.noneOf(Field.class);
        if (phase != null) sent.add(Field.PHASE);
        if (targetPhase != null) sent.add(Field.TARGET_PHASE);
        if (reason != null && !reason.isBlank()) sent.add(Field.REASON);
        if (issueId != null) sent.add(Field.ISSUE_ID);
        return sent;
    }
}
