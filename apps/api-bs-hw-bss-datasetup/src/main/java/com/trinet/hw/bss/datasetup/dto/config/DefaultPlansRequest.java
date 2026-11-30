package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The whole set of default life and disability plans of a bundle for the new plan year, at most one per benefit type. */
public record DefaultPlansRequest(@NotNull(message = "plans is required") List<@Valid Plan> plans) {

    public record Plan(@NotBlank(message = "Benefit type is required") @Size(max = 10) String benefitTypeCode,
                       @NotBlank(message = "Plan is required") @Size(max = 24) String offeringBenefitPlanCode) {}
}
