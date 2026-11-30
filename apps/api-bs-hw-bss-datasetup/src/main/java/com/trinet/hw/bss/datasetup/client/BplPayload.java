package com.trinet.hw.bss.datasetup.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** BPL response contract (PRD D1 / TDD 7.4, OI-26 to confirm with the BPL team). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BplPayload(String exchange, String quarter, List<BenefitType> benefitTypes,
                         List<Carrier> carriers, List<Plan> plans) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BenefitType(String code, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Carrier(String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Plan(String planId, String planName, String benefitTypeCode, String carrierName, String situs,
                       String planCategoryCode, Boolean widelyAvailable, Boolean bundleExclusive,
                       String associatedPlanId, String basePlanCode, String basePlanDescription, List<Region> regions) {

        public List<Region> regions() {
            return regions == null ? List.of() : regions;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Region(String region, String subRegion, Boolean mandatory) {}

    private static final Pattern STATE = Pattern.compile("[A-Z]{2}");

    /** FR-04 / AC-15: validate the whole response before anything is loaded. Returns every problem found. */
    public List<String> problems(String expectedExchange, String expectedQuarter) {
        var errors = new ArrayList<String>();
        if (!Objects.equals(exchange, expectedExchange) || !Objects.equals(quarter, expectedQuarter)) {
            errors.add("Response is for %s %s, expected %s %s".formatted(exchange, quarter, expectedExchange, expectedQuarter));
        }
        if (plans == null || plans.isEmpty()) {
            errors.add("Response contains no plans");
            return errors;
        }
        var typeCodes = benefitTypes == null ? List.<String>of() : benefitTypes.stream().map(BenefitType::code).toList();
        var carrierNames = carriers == null ? List.<String>of() : carriers.stream().map(Carrier::name).toList();
        var seen = new HashSet<String>();
        for (var p : plans) {
            var id = p.planId();
            if (isBlank(id) || id.length() > 24) errors.add("Plan ID missing or longer than 24 characters: " + id);
            else if (!seen.add(id)) errors.add("Duplicate plan ID " + id);
            if (isBlank(p.planName())) errors.add(id + ": plan name is required");
            if (isBlank(p.basePlanCode())) errors.add(id + ": base plan code is required");
            if (!typeCodes.contains(p.benefitTypeCode())) errors.add(id + ": benefit type " + p.benefitTypeCode() + " is not in the response");
            if (!carrierNames.contains(p.carrierName())) errors.add(id + ": carrier " + p.carrierName() + " is not in the response");
            if (p.situs() == null || !STATE.matcher(p.situs()).matches()) errors.add(id + ": situs must be a 2-letter state code");
            if (id != null && id.equals(p.associatedPlanId())) errors.add(id + ": a plan cannot be associated with itself");
        }
        return errors;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
