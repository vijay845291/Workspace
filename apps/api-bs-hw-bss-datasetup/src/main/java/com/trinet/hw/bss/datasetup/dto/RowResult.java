package com.trinet.hw.bss.datasetup.dto;

import java.util.Map;

public record RowResult(int line, UploadOutcome result, String reason, Map<String, String> values) {}
