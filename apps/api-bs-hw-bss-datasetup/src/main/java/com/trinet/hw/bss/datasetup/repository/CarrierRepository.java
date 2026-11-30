package com.trinet.hw.bss.datasetup.repository;

import static com.trinet.hw.bss.datasetup.util.EffectiveDates.OPEN_END;

import com.trinet.hw.bss.datasetup.dto.AvailabilityView;
import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.CarrierView;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.security.Actor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** offering_carrier with its dated name history (offering_carrier_name) and ZIP availability (offering_carrier_availability). */
@Repository
@RequiredArgsConstructor
public class CarrierRepository {

    private static final String AVAILABILITY_COLUMNS = "id, offering_carrier_id, postal_code, county, state_code, effective_date, end_date";

    /** The name row in effect on {@code :on}; a null date matches no row, so the carrier's own (latest) name is used. */
    private static final String NAME_ROW_ON =
            "LEFT JOIN offering_carrier_name cn ON cn.offering_carrier_id = c.id AND cn.effective_date <= :on AND cn.end_date >= :on";
    private static final String NAME_ON = "COALESCE(cn.name, c.name)";
    private static final String CARRIER_SELECT = "SELECT c.id, " + NAME_ON + ", c.bpl_carrier, c.excl_med_plan FROM offering_carrier c " + NAME_ROW_ON;
    /** Every table whose offering_carrier_id refers to a carrier (except its own name rows); constants, never input. */
    private static final List<String> REFERRING_TABLES = List.of("offering_benefit_plan", "offering_base_benefit_plan_mapping",
            "offering_carrier_availability", "carrier_rule", "bundle_plan");
    private static final String REFERENCES = String.join(" UNION ALL ", REFERRING_TABLES.stream()
            .map(t -> "SELECT '" + t + "' AS entity_table, COUNT(*) AS n FROM " + t + " WHERE offering_carrier_id = :id").toList());

    private static final RowMapper<CarrierView> CARRIER = (rs, i) -> CarrierView.of(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4));

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    // ---------- carriers ----------

    /** Every carrier (or those mapped to {@code bplCarrier}) named as on {@code nameOn}, by that name. */
    public List<CarrierView> findAll(String bplCarrier, LocalDate nameOn) {
        return jdbc.query(CARRIER_SELECT + (bplCarrier != null ? " WHERE c.bpl_carrier = :b" : "") + " ORDER BY 2, 1",
                new MapSqlParameterSource("b", bplCarrier).addValue("on", nameOn, Types.DATE), CARRIER);
    }

    public Optional<CarrierView> findById(Long id, LocalDate nameOn) {
        return jdbc.query(CARRIER_SELECT + " WHERE c.id = :id", new MapSqlParameterSource("id", id).addValue("on", nameOn, Types.DATE), CARRIER)
                .stream().findFirst();
    }

    /** Carriers of a quarter's active plans on {@code on} (live offering, BR-06), named as on that date. */
    public List<CarrierView> usedByActivePlans(String quarter, LocalDate on, String bplCarrier) {
        return jdbc.query(CARRIER_SELECT + " WHERE c.id IN (SELECT p.offering_carrier_id FROM v_offering_benefit_plan_active p "
                        + "WHERE p.open_enrollment_quarter = :q AND p.effective_date <= :on AND p.end_date >= :on)"
                        + (bplCarrier != null ? " AND c.bpl_carrier = :b" : "") + " ORDER BY 2, 1",
                new MapSqlParameterSource("q", quarter).addValue("on", on).addValue("b", bplCarrier), CARRIER);
    }

    /** Plans of a quarter in effect on {@code on} per carrier; {@code activeOnly} reads the active-plan view, otherwise every plan. */
    public Map<Long, Long> planCounts(String quarter, LocalDate on, boolean activeOnly) {
        var sql = "SELECT offering_carrier_id, COUNT(*) FROM " + (activeOnly ? "v_offering_benefit_plan_active" : "offering_benefit_plan")
                + " WHERE open_enrollment_quarter = :q AND effective_date <= :on AND end_date >= :on AND offering_carrier_id IS NOT NULL"
                + " GROUP BY offering_carrier_id";
        return jdbc.query(sql, Map.of("q", quarter, "on", on), rs -> {
            var counts = new HashMap<Long, Long>();
            while (rs.next()) counts.put(rs.getLong(1), rs.getLong(2));
            return counts;
        });
    }

    /** Id and name in effect on {@code on} (the carrier's own name when no name row covers it) of each given carrier. */
    public Map<Long, CarrierRef> refsOn(Collection<Long> ids, LocalDate on) {
        return jdbc.query("SELECT c.id, " + NAME_ON + " FROM offering_carrier c " + NAME_ROW_ON + " WHERE c.id IN (:ids)",
                        new MapSqlParameterSource("ids", ids).addValue("on", on, Types.DATE), (rs, i) -> new CarrierRef(rs.getLong(1), rs.getString(2)))
                .stream().collect(Collectors.toMap(CarrierRef::id, Function.identity()));
    }

    /** Offering carriers mapped to each of the given BPL carriers, by name. */
    public Map<String, List<CarrierRef>> refsByBplCarrier(Collection<String> bplCarriers) {
        return jdbc.query("SELECT bpl_carrier, id, name FROM offering_carrier WHERE bpl_carrier IN (:b) ORDER BY name",
                Map.of("b", bplCarriers), rs -> {
                    var map = new HashMap<String, List<CarrierRef>>();
                    while (rs.next()) map.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(new CarrierRef(rs.getLong(2), rs.getString(3)));
                    return map;
                });
    }

    /** Rows on any date that refer to the carrier, per table; tables without rows are absent. One query. */
    public Map<String, Long> references(Long id) {
        return jdbc.query(REFERENCES, Map.of("id", id), rs -> {
            var counts = new LinkedHashMap<String, Long>();
            while (rs.next()) {
                if (rs.getLong(2) > 0) counts.put(rs.getString(1), rs.getLong(2));
            }
            return counts;
        });
    }

    public void deleteNames(Long carrierId) {
        jdbc.update("DELETE FROM offering_carrier_name WHERE offering_carrier_id = :id", Map.of("id", carrierId));
    }

    public void delete(Long id) {
        jdbc.update("DELETE FROM offering_carrier WHERE id = :id", Map.of("id", id));
    }

    public Map<Long, String> bplCarriersOf(Collection<Long> ids) {
        return jdbc.query("SELECT id, bpl_carrier FROM offering_carrier WHERE id IN (:ids)", Map.of("ids", ids), rs -> {
            var map = new HashMap<Long, String>();
            while (rs.next()) map.put(rs.getLong(1), rs.getString(2));
            return map;
        });
    }

    public List<Long> idsOf(String bplCarrier) {
        return jdbc.queryForList("SELECT id FROM offering_carrier WHERE bpl_carrier = :c ORDER BY id", Map.of("c", bplCarrier), Long.class);
    }

    /** Offering carrier ids mapped to each of the given BPL carriers, lowest id first. */
    public Map<String, List<Long>> idsByBplCarrier(Collection<String> bplCarriers) {
        return jdbc.query("SELECT bpl_carrier, id FROM offering_carrier WHERE bpl_carrier IN (:c) ORDER BY id", Map.of("c", bplCarriers), rs -> {
            var map = new HashMap<String, List<Long>>();
            while (rs.next()) map.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getLong(2));
            return map;
        });
    }

    /** Of the given carriers, those with availability in {@code state} on {@code on}. */
    public List<Long> availableInState(Collection<Long> carrierIds, String state, LocalDate on) {
        return jdbc.queryForList("""
                        SELECT DISTINCT offering_carrier_id FROM offering_carrier_availability
                        WHERE offering_carrier_id IN (:ids) AND state_code = :state AND effective_date <= :on AND end_date >= :on""",
                Map.of("ids", carrierIds, "state", state, "on", on), Long.class);
    }

    /** True when another carrier (not {@code exceptId}) already has this name, ignoring case and outer spaces (FND-04). */
    public boolean nameTaken(String name, Long exceptId) {
        var n = jdbc.queryForObject("SELECT COUNT(*) FROM offering_carrier WHERE UPPER(TRIM(name)) = UPPER(:n) AND id <> :id",
                new MapSqlParameterSource("n", name.trim()).addValue("id", exceptId == null ? -1L : exceptId), Long.class);
        return n != null && n > 0;
    }

    public long insert(String name, String bplCarrier, String exclMedPlan) {
        var keys = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO offering_carrier (name, bpl_carrier, excl_med_plan, created_by, created_at)
                VALUES (:name, :bpl, :excl, :by, :at)""",
                audited().addValue("name", name).addValue("bpl", bplCarrier).addValue("excl", exclMedPlan), keys, new String[] {"id"});
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    public void update(Long id, String name, String bplCarrier, String exclMedPlan) {
        jdbc.update("""
                UPDATE offering_carrier SET name = :name, bpl_carrier = :bpl, excl_med_plan = :excl, updated_by = :by, updated_at = :at
                WHERE id = :id""",
                audited().addValue("name", name).addValue("bpl", bplCarrier).addValue("excl", exclMedPlan).addValue("id", id));
    }

    // ---------- name history ----------

    public void insertName(Long carrierId, String name, LocalDate from) {
        jdbc.update("""
                INSERT INTO offering_carrier_name (offering_carrier_id, effective_date, end_date, name, created_by, created_at)
                VALUES (:id, :from, :end, :name, :by, :at)""",
                audited().addValue("id", carrierId).addValue("from", from).addValue("end", OPEN_END).addValue("name", name));
    }

    /** Changes the name row that starts on {@code from}; returns the number of rows changed (0 when none starts then). */
    public int renameFrom(Long carrierId, LocalDate from, String name) {
        return jdbc.update("""
                UPDATE offering_carrier_name SET name = :name, updated_by = :by, updated_at = :at
                WHERE offering_carrier_id = :id AND effective_date = :s""",
                audited().addValue("name", name).addValue("id", carrierId).addValue("s", from));
    }

    /** Ends every name row still in effect on {@code from}. */
    public void endNamesInEffect(Long carrierId, LocalDate from, LocalDate endDate) {
        jdbc.update("""
                UPDATE offering_carrier_name SET end_date = :end, updated_by = :by, updated_at = :at
                WHERE offering_carrier_id = :id AND end_date >= :s""",
                audited().addValue("end", endDate).addValue("id", carrierId).addValue("s", from));
    }

    /** Every name row of the given carriers, oldest first, in one query. */
    public Map<Long, List<NameRow>> nameHistory(Collection<Long> carrierIds) {
        return jdbc.query("""
                SELECT offering_carrier_id, name, effective_date, end_date FROM offering_carrier_name
                WHERE offering_carrier_id IN (:ids) ORDER BY offering_carrier_id, effective_date""", Map.of("ids", carrierIds), rs -> {
            var map = new HashMap<Long, List<NameRow>>();
            while (rs.next()) {
                map.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new NameRow(rs.getString(2), rs.getObject(3, LocalDate.class), rs.getObject(4, LocalDate.class)));
            }
            return map;
        });
    }

    // ---------- availability ----------

    public List<AvailabilityView> availabilityOn(Long carrierId, LocalDate on) {
        return jdbc.query("SELECT " + AVAILABILITY_COLUMNS + """
                 FROM offering_carrier_availability
                WHERE offering_carrier_id = :c AND effective_date <= :on AND end_date >= :on
                ORDER BY state_code, postal_code""", Map.of("c", carrierId, "on", on), (rs, i) -> availability(rs));
    }

    public Optional<AvailabilityView> findAvailability(Long carrierId, Long availabilityId) {
        return jdbc.query("SELECT " + AVAILABILITY_COLUMNS + " FROM offering_carrier_availability WHERE id = :id AND offering_carrier_id = :c",
                Map.of("id", availabilityId, "c", carrierId), (rs, i) -> availability(rs)).stream().findFirst();
    }

    /** True when the same state / ZIP / county row is already in effect on {@code on}. */
    public boolean availabilityInEffect(Long carrierId, String state, String postalCode, String county, LocalDate on) {
        var n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM offering_carrier_availability
                WHERE offering_carrier_id = :c AND state_code = :state AND COALESCE(postal_code, '') = COALESCE(:zip, '')
                  AND COALESCE(county, '') = COALESCE(:county, '') AND effective_date <= :s AND end_date >= :s""",
                new MapSqlParameterSource("c", carrierId).addValue("state", state).addValue("zip", postalCode)
                        .addValue("county", county).addValue("s", on), Long.class);
        return n != null && n > 0;
    }

    public long insertAvailability(Long carrierId, String state, String postalCode, String county, LocalDate from) {
        var keys = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO offering_carrier_availability (offering_carrier_id, postal_code, county, state_code, effective_date, end_date, created_by, created_at)
                VALUES (:c, :zip, :county, :state, :s, :end, :by, :at)""",
                audited().addValue("c", carrierId).addValue("zip", postalCode).addValue("county", county).addValue("state", state)
                        .addValue("s", from).addValue("end", OPEN_END), keys, new String[] {"id"});
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    public void deleteAvailability(Long availabilityId) {
        jdbc.update("DELETE FROM offering_carrier_availability WHERE id = :id", Map.of("id", availabilityId));
    }

    public void endAvailability(Long availabilityId, LocalDate endDate) {
        jdbc.update("UPDATE offering_carrier_availability SET end_date = :end, updated_by = :by, updated_at = :at WHERE id = :id",
                audited().addValue("end", endDate).addValue("id", availabilityId));
    }

    private static AvailabilityView availability(ResultSet rs) throws SQLException {
        return new AvailabilityView(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getObject(6, LocalDate.class), rs.getObject(7, LocalDate.class));
    }

    private MapSqlParameterSource audited() {
        return new MapSqlParameterSource().addValue("by", Actor.current().id()).addValue("at", LocalDateTime.now(clock));
    }
}
