package com.trinet.hw.bss.datasetup.model;

import java.util.List;
import java.util.Map;

/** One rule outcome, stored in validation_result and in the setup's validation / reconciliation report. */
public record CheckResult(String checkId, Severity severity, Result result, String description, String fix,
                          Object expected, Object actual, int rowCount, List<Map<String, Object>> rows) {

    public enum Severity { BLOCKING, WARNING, INFO }

    /** ERROR = the rule itself could not run (bad SQL, timeout); it closes gates like a blocking failure. */
    public enum Result { PASS, FAIL, WARN, INFO, NOT_RUN, ERROR }

    public boolean blocks() {
        return severity == Severity.BLOCKING && (result == Result.FAIL || result == Result.ERROR);
    }
}
