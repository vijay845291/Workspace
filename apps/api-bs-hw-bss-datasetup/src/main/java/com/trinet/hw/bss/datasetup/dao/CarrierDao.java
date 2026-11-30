package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Offering carriers with their dated name history, their BPL carrier mapping and their ZIP availability. */
public interface CarrierDao {

    /** Every carrier (or those mapped to {@code bplCarrier}) named as on {@code nameOn} (null: its latest name), by name. */
    List<CarrierView> findAll(String bplCarrier, LocalDate nameOn);

    /** {@code nameOn} as in {@link #findAll}. */
    Optional<CarrierView> findById(Long id, LocalDate nameOn);

    /** Carriers of a quarter's active plans on {@code on}, named as on that date, by name. */
    List<CarrierView> usedByActivePlans(String quarter, LocalDate on, String bplCarrier);

    /** Plans of a quarter in effect on {@code on} per carrier id, in one read; {@code activeOnly} counts only active plans. */
    Map<Long, Long> planCounts(String quarter, LocalDate on, boolean activeOnly);

    /** Every name row of each carrier, oldest first, in one read. */
    Map<Long, List<NameRow>> nameHistory(Collection<Long> carrierIds);

    /** True when another carrier (not {@code exceptId}) already has this name, ignoring case and outer spaces (FND-04). */
    boolean nameTaken(String name, Long exceptId);

    /** Creates a carrier whose name is in effect from {@code nameFrom}; returns its id. */
    long create(String name, String bplCarrier, String exclMedPlan, LocalDate nameFrom);

    void update(Long id, String name, String bplCarrier, String exclMedPlan);

    /**
     * The carrier is called {@code name} from {@code start}: the name row starting then changes, or the names in effect
     * end the day before and a new row starts.
     */
    void renameFrom(Long id, LocalDate start, String name);

    /**
     * Rows on any date that refer to the carrier, per table (plans of any quarter, base plan mappings, availability,
     * carrier rules, bundle plans); tables without such rows are absent.
     */
    Map<String, Long> references(Long id);

    /** Deletes the carrier with its name rows. */
    void delete(Long id);

    // ---------- BPL carrier mapping ----------

    /** Ids of the offering carriers mapped to a BPL carrier, lowest first. */
    List<Long> idsOf(String bplCarrier);

    /** {@link #idsOf} for many BPL carriers in one read; a BPL carrier without offering carriers is absent. */
    Map<String, List<Long>> idsByBplCarrier(Collection<String> bplCarriers);

    /** The BPL carrier each given offering carrier is mapped to, in one read. */
    Map<Long, String> bplCarriersOf(Collection<Long> ids);

    /** Id and name in effect on {@code on} of each given carrier, in one read. */
    Map<Long, CarrierRef> refsOn(Collection<Long> ids, LocalDate on);

    /** Offering carriers mapped to each BPL carrier, by name; a BPL carrier without offering carriers is absent. */
    Map<String, List<CarrierRef>> refsByBplCarrier(Collection<String> bplCarriers);

    // ---------- availability ----------

    /** Of the given carriers, those available in {@code state} on {@code on}. */
    List<Long> availableInState(Collection<Long> carrierIds, String state, LocalDate on);

    List<AvailabilityView> availabilityOn(Long carrierId, LocalDate on);

    Optional<AvailabilityView> findAvailability(Long carrierId, Long availabilityId);

    /** True when the same state / ZIP / county row is already in effect on {@code on}. */
    boolean availabilityInEffect(Long carrierId, String state, String postalCode, String county, LocalDate on);

    /** Adds availability from {@code from}, open-ended; returns its id. */
    long addAvailability(Long carrierId, String state, String postalCode, String county, LocalDate from);

    void deleteAvailability(Long availabilityId);

    void endAvailability(Long availabilityId, LocalDate endDate);
}
