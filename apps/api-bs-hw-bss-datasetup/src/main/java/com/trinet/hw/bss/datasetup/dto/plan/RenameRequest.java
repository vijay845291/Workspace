package com.trinet.hw.bss.datasetup.dto.plan;

import jakarta.validation.constraints.Size;

/** The name a continuing plan takes from the new plan year (FR-12); null or the current name removes the rename. */
public record RenameRequest(@Size(max = 255) String newName) {}
