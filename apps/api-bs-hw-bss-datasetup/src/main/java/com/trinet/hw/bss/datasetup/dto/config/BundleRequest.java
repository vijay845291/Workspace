package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A bundle; on create {@code name} is required and must be unique, on change only the fields sent change. */
public record BundleRequest(@Size(max = 255) String name, @Size(max = 255) String bundleType) {}
