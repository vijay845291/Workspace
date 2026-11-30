package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.util.Csv;
import java.util.List;

public record UploadResult(String fileName, long accepted, long skipped, long rejected, List<RowResult> rows) {

    /** The results as a CSV the user can download. */
    public String toCsv() {
        var sb = new StringBuilder("line,result,reason\n");
        rows.forEach(r -> sb.append(r.line()).append(',').append(r.result()).append(',')
                .append(Csv.quote(r.reason() == null ? "" : r.reason())).append('\n'));
        return sb.toString();
    }
}
