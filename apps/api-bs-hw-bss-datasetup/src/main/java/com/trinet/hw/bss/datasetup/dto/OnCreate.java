package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.groups.Default;

/** Validation group for constraints that apply only when a record is created (e.g. a required name that is optional on change). */
public interface OnCreate extends Default {}
