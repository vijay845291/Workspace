package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import java.time.LocalDateTime;

public record RunSummary(Long id, Long setupId, Trigger trigger, Stage stage, String area, String startedBy,
                         LocalDateTime startedAt, String outcome, int blockingFailures, int warnings, int passed) {}
