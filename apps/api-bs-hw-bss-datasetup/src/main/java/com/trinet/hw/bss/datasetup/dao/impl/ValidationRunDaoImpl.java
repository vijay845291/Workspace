package com.trinet.hw.bss.datasetup.dao.impl;

import com.trinet.hw.bss.datasetup.dao.ValidationRunDao;
import com.trinet.hw.bss.datasetup.dto.RunDetail;
import com.trinet.hw.bss.datasetup.dto.RunSummary;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.CheckResult.Result;
import com.trinet.hw.bss.datasetup.model.Evaluated;
import com.trinet.hw.bss.datasetup.model.Report;
import com.trinet.hw.bss.datasetup.model.Rule.Trigger;
import com.trinet.hw.bss.datasetup.model.Stage;
import com.trinet.hw.bss.datasetup.repository.ValidationRunRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ValidationRunDaoImpl implements ValidationRunDao {

    private final ValidationRunRepository runs;

    @Override
    public long save(Long setupId, Trigger trigger, Stage stage, String area, LocalDateTime started, List<Evaluated> results) {
        int blocking = 0;
        int warnings = 0;
        int passed = 0;
        for (var e : results) {
            CheckResult c = e.check();
            if (c.blocks()) blocking++;
            if (c.result() == Result.WARN) warnings++;
            if (c.result() == Result.PASS) passed++;
        }
        var outcome = blocking > 0 ? "FAIL" : warnings > 0 ? "WARN" : "PASS";
        var runId = runs.insertRun(setupId, trigger, stage, area == null || area.isBlank() ? null : area, started, outcome,
                blocking, warnings, passed);
        runs.insertResults(runId, results);
        return runId;
    }

    @Override
    public List<RunSummary> forSetup(Long setupId, int limit) {
        return runs.forSetup(setupId, limit);
    }

    @Override
    public Optional<RunDetail> detail(Long runId) {
        return runs.detail(runId);
    }

    @Override
    public Optional<Report> latestReport(Long setupId, Trigger trigger) {
        return runs.latestRunId(setupId, trigger).flatMap(runs::detail).map(RunDetail::report);
    }
}
