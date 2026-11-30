package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AvailabilityRequest(@Pattern(regexp = "^$|^\\d{5}(-\\d{4})?$", message = "ZIP must be 5 digits (or ZIP+4)") String postalCode,
                                  @Size(max = 50) String county,
                                  @NotBlank @Pattern(regexp = "^\\s*[A-Za-z]{2}\\s*$", message = "State must be a 2-letter code") String stateCode) {}
