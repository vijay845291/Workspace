package com.trinet.hw.bss.datasetup.dto.common;

/** An offering plan as other rows refer to it: its code and its name in the quarter read (null when the quarter has no such plan). */
public record PlanRef(String code, String name) {}
