package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dto.RowResult;
import com.trinet.hw.bss.datasetup.dto.UploadOutcome;
import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.UploadService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import com.trinet.hw.bss.datasetup.service.support.UploadHandler;
import com.trinet.hw.bss.datasetup.util.Csv;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * FR-35 — CSV uploads. The file is rejected as a whole for a wrong type, size or missing columns; otherwise the handler of
 * the target (Strategy) gives every row a result: ACCEPTED, SKIPPED or REJECTED with the reason. Each upload is audited.
 */
@Service
public class UploadServiceImpl implements UploadService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    /** Line number of the first data row (line 1 is the header). */
    private static final int FIRST_DATA_LINE = 2;

    private final WorkflowService workflow;
    private final AuditService audit;
    private final Map<UploadTarget, UploadHandler> handlers = new EnumMap<>(UploadTarget.class);

    public UploadServiceImpl(WorkflowService workflow, AuditService audit, List<UploadHandler> handlers) {
        this.workflow = workflow;
        this.audit = audit;
        handlers.forEach(h -> this.handlers.put(h.target(), h));
        if (this.handlers.size() != UploadTarget.values().length) {
            throw new IllegalStateException("Every upload target needs exactly one handler; found " + this.handlers.keySet());
        }
    }

    @Override
    public UploadResult upload(UploadTarget target, Long setupId, MultipartFile file) {
        var handler = handlers.get(target);
        workflow.requireEditable(setupId, handler.phase());
        var rows = parse(file, handler.columns());
        var outcomes = handler.apply(setupId, rows);
        var results = new ArrayList<RowResult>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            var outcome = outcomes.get(i);
            results.add(new RowResult(i + FIRST_DATA_LINE, outcome.result(), outcome.reason(), rows.get(i)));
        }
        var upload = new UploadResult(file.getOriginalFilename(), count(results, UploadOutcome.ACCEPTED), count(results, UploadOutcome.SKIPPED),
                count(results, UploadOutcome.REJECTED), results);
        audit.record(setupId, target.getTable(), file.getOriginalFilename(), AuditAction.UPLOAD, null,
                Map.of("accepted", upload.accepted(), "skipped", upload.skipped(), "rejected", upload.rejected()));
        return upload;
    }

    private static List<Map<String, String>> parse(MultipartFile file, List<String> required) {
        var name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (file.isEmpty() || !name.endsWith(".csv")) {
            throw new ApiException(ErrorCode.UPLOAD_REJECTED, "Upload a non-empty .csv file");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(ErrorCode.UPLOAD_REJECTED, "The file is larger than 5 MB");
        }
        List<List<String>> lines;
        try {
            lines = Csv.parse(new String(file.getBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.UPLOAD_REJECTED, e.getMessage());
        }
        if (lines.isEmpty()) throw new ApiException(ErrorCode.UPLOAD_REJECTED, "The file has no header row");
        var header = lines.get(0).stream().map(h -> h.trim().toLowerCase()).toList();
        var missing = required.stream().filter(c -> !header.contains(c)).toList();
        if (!missing.isEmpty()) {
            throw new ApiException(ErrorCode.UPLOAD_REJECTED, "Missing columns: " + String.join(", ", missing)).with("missingColumns", missing);
        }
        var rows = new ArrayList<Map<String, String>>();
        for (var line : lines.subList(1, lines.size())) {
            if (line.stream().allMatch(String::isBlank)) continue;
            var values = new LinkedHashMap<String, String>();
            for (var column : required) {
                var idx = header.indexOf(column);
                var v = idx < line.size() ? line.get(idx).trim() : "";
                values.put(column, v.isEmpty() ? null : v);
            }
            rows.add(values);
        }
        return rows;
    }

    private static long count(List<RowResult> rows, UploadOutcome o) {
        return rows.stream().filter(r -> r.result() == o).count();
    }
}
