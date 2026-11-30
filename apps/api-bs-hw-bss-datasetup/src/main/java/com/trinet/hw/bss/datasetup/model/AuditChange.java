package com.trinet.hw.bss.datasetup.model;

/** One audited change of a record: its key and its old and new values (null for a create or a delete). */
public record AuditChange(String key, Object oldValue, Object newValue) {}
