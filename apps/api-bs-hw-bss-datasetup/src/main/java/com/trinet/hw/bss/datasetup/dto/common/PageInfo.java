package com.trinet.hw.bss.datasetup.dto.common;

/** Position of one page in a collection: 0-based page number, page size, total rows and total pages. */
public record PageInfo(int number, int size, long totalElements, int totalPages) {}
