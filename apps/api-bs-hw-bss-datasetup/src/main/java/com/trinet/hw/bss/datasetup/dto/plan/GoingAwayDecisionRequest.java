package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * One decision for plans of the going-away list (BR-07): CONFIRMED ends them, KEPT keeps them (reason required),
 * PENDING takes the decision back. {@code planCodes} is used only by the many-plan endpoint.
 */
public record GoingAwayDecisionRequest(Set<String> planCodes,
                                       @NotNull(message = "Decision is required") Decision decision,
                                       @Size(max = 1000) String reason) {}
