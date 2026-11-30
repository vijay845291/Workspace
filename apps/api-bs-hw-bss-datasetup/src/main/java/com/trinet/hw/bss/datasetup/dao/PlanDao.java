package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.client.BplPayload;
import com.trinet.hw.bss.datasetup.dto.BaseMapping;
import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.ExistingPlan;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Offering plans of a quarter with their dated children: names, regions and the base plan mapping. */
public interface PlanDao {

    /** Every plan of the quarter by code, with whether it is active and open-ended. */
    Map<String, ExistingPlan> plansInQuarter(String quarter);

    List<PlanRow> plans(String quarter, Collection<String> codes);

    Optional<PlanRow> plan(String quarter, String code);

    List<PlanRow> plansOfSetup(Long setupRequestId);

    /** Active plans of a quarter on a date (consumers' view, FR-30). */
    List<PlanRow> activePlans(String quarter, LocalDate on);

    /** One page of a quarter's active plans on {@code on}, named as on that date; {@code search} matches code or name. */
    Page<PlanRow> activePlans(String quarter, LocalDate on, String search, Pageable pageable);

    /** Regions in effect on {@code on} for each plan, in one read; plans without regions are absent. */
    Map<String, List<PlanRegion>> regionsInEffect(Collection<String> codes, LocalDate on);

    /** Every name row of each plan of the quarter, oldest first, in one read. */
    Map<String, List<NameRow>> nameHistory(String quarter, Collection<String> codes);

    /** Carrier of the plan with the same benefit type and name in one of {@code quarters}; the most recent wins. */
    Optional<Long> carrierOfSamePlanInOtherQuarter(String benefitTypeCode, String name, List<String> quarters);

    /**
     * Creates a NEW plan from BPL, starting on {@code start}, with its name row. Regions and the base mapping are shared
     * by plan code across quarters, so they are created only when none is in effect on {@code start}.
     */
    void createNewPlan(BplPayload.Plan plan, String quarter, LocalDate start, Long setupRequestId, String benefitTypeCode, Long carrierId);

    /** Assigns the offering carrier to a new plan and its base mapping row (FR-10). */
    void setCarrier(String code, String quarter, LocalDate start, Long carrierId);

    /** Corrects a new plan (FR-11); the name also goes to its name row and base mapping description. */
    void updateNewPlan(String code, String quarter, LocalDate start, String name, String category, Boolean widelyAvailable,
                       Boolean bundleExclusive, String associatedPlanCode);

    void setAssociatedPlan(String code, String quarter, String associatedCode);

    /** BR-08 — sets the benefit type of some of the setup's NEW plans. */
    void setBenefitType(Long setupRequestId, Collection<String> codes, String benefitTypeCode);

    /** Removes plans created by a setup with their names, regions and base mappings. */
    void deleteSetupPlans(Long setupRequestId, String quarter, LocalDate start, Collection<String> codes);

    /** Ends an open-ended plan on {@code endDate}; false when the plan is no longer open-ended. */
    boolean endPlan(String code, String quarter, LocalDate endDate);

    Optional<String> nameFrom(String code, String quarter, LocalDate effective);

    /** Sets the plan's name from {@code effective}, creating the name row when none starts then. */
    void setNameFrom(String code, String quarter, LocalDate effective, String name);

    void deleteNameFrom(String code, String quarter, LocalDate effective);

    /** Copies the name that starts on {@code effective} onto the plan row (activation of a renamed plan). */
    void applyNameFrom(String code, String quarter, LocalDate effective);

    List<PlanRegion> regionsFrom(String code, LocalDate effective);

    void replaceRegionsFrom(String code, LocalDate start, List<PlanRegion> regions);

    /** Base mappings in effect on {@code effective}, by plan code. */
    List<BaseMapping> baseMappings(Collection<String> planCodes, LocalDate effective);

    /** The description of each base plan code in the mapping rows in effect on {@code on}, in one read. */
    Map<String, String> basePlanDescriptions(Collection<String> baseCodes, LocalDate on);

    void updateBaseMapping(String planCode, LocalDate start, String basePlanCode, String baseDescription, String planDescription);

    /** Sets base plan code and description on each plan's mapping row that starts on {@code start}, in one batch. */
    void updateBasePlans(LocalDate start, List<BasePlanUpdate> updates);
}
