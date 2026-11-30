package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.Report;
import java.util.List;
import java.util.Map;

public record Preview(Map<Classification, Long> counts, List<PlanView> newPlans, List<String> continuingPlans,
                      List<RenamedPlan> renamedPlans, List<GoingAwayEntry> goingAwayPlans, List<AuditEntry> configurationChanges,
                      List<CheckResult> comparisons, List<CheckResult> warnings, CheckResult goingAwayShare,
                      Report validationReport) {}
