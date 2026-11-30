package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * One CSV upload target (Strategy, FR-35): its columns, the phase that must be editable, and how its rows are applied.
 * The upload service parses and checks the file once, then hands the rows to the handler of the target.
 */
public interface UploadHandler {

    UploadTarget target();

    /** Phase that must be editable for the setup. */
    Phase phase();

    /** Required columns, lower case; their values come in each row by these names (null when empty). */
    List<String> columns();

    /** Applies the rows; returns one outcome per row, in the same order. */
    List<RowOutcome> apply(Long setupId, List<Map<String, String>> rows);

    /**
     * Applies rows one by one: a row that breaks a rule (an {@link ApiException}) is rejected with its reason, while a locked
     * or closed setup stops the whole upload. {@code row} returns null for an accepted row.
     */
    static List<RowOutcome> eachRow(List<Map<String, String>> rows, Function<Map<String, String>, RowOutcome> row) {
        var outcomes = new ArrayList<RowOutcome>(rows.size());
        for (var values : rows) {
            try {
                var outcome = row.apply(values);
                outcomes.add(outcome == null ? RowOutcome.ACCEPTED : outcome);
            } catch (ApiException e) {
                if (e.getCode() == ErrorCode.EDITS_LOCKED || e.getCode() == ErrorCode.INVALID_TRANSITION) throw e;
                outcomes.add(RowOutcome.rejected(reason(e)));
            }
        }
        return outcomes;
    }

    /** The field messages of a validation error, otherwise its detail. */
    private static String reason(ApiException e) {
        if (e.getExtensions().get("errors") instanceof Map<?, ?> errors && !errors.isEmpty()) {
            return String.join("; ", errors.entrySet().stream().map(en -> en.getKey() + ": " + en.getValue()).toList());
        }
        return e.getMessage();
    }
}
