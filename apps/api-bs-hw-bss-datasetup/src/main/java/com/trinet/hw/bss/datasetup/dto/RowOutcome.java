package com.trinet.hw.bss.datasetup.dto;

/** The result of one uploaded row; {@code reason} is null for an accepted row. */
public record RowOutcome(UploadOutcome result, String reason) {

    public static final RowOutcome ACCEPTED = new RowOutcome(UploadOutcome.ACCEPTED, null);

    public static RowOutcome skipped(String reason) {
        return new RowOutcome(UploadOutcome.SKIPPED, reason);
    }

    public static RowOutcome rejected(String reason) {
        return new RowOutcome(UploadOutcome.REJECTED, reason);
    }
}
