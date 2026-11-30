package com.trinet.hw.bss.datasetup.helper;

import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Declarative description of one plan-year configuration table (TDD 8.2 row 15).
 * The generic service applies the change rule (BR-03), validation, cascade and audit from this definition.
 */
public record ResourceDef(String path, String table, Mode mode, List<Column> columns, List<Child> children, Validator validator) {

    /**
     * VERSIONED — leaf rows: a change to a row already in effect ends it on S − 1 and inserts the new version from S.
     * IDENTITY — parent rows referenced by id: changed in place (children keep their reference); ending cascades to children.
     * UNDATED — tables without effective dates (cohort, cohort plan year, disability option plan).
     */
    public enum Mode { VERSIONED, IDENTITY, UNDATED }

    public enum Type { STRING, LONG, INT, BOOLEAN, DATE }

    /** Foreign key checked before write; must be in effect on S when the referenced table is dated. */
    public record Ref(String table, String key) {}

    public record Column(String name, String json, Type type, boolean required, int maxLength, Ref ref) {}

    /** Rows of another table that point to this one (cascade end / delete). */
    public record Child(String table, String fkColumn) {}

    /** Write context: the setup, S, and SQL access for table-specific rules. */
    public record Ctx(SetupRequest setup, LocalDate s, JdbcTemplate jdbc) {}

    @FunctionalInterface
    public interface Validator {
        /** Throw ApiException for a rule violation. {@code id} is empty on create. */
        /** {@code id} is the row being changed, or null while creating. */
        void validate(Map<String, Object> row, Long id, Ctx ctx);

        Validator NONE = (row, id, ctx) -> {};
    }

    public boolean dated() {
        return mode != Mode.UNDATED;
    }

    public Optional<Column> column(String json) {
        return columns.stream().filter(c -> c.json().equals(json)).findFirst();
    }

    // ---------- builders ----------

    public static Column text(String name, int max, boolean required) {
        return new Column(name, camel(name), Type.STRING, required, max, null);
    }

    public static Column flag(String name) {
        return new Column(name, camel(name), Type.BOOLEAN, false, 0, null);
    }

    public static Column number(String name, Type type, boolean required) {
        return new Column(name, camel(name), type, required, 0, null);
    }

    public static Column date(String name) {
        return new Column(name, camel(name), Type.DATE, true, 0, null);
    }

    public static Column fk(String name, String table) {
        return new Column(name, camel(name), Type.LONG, true, 0, new Ref(table, "id"));
    }

    public static Column benefitType(boolean required) {
        return new Column("benefit_type_code", "benefitTypeCode", Type.STRING, required, 10, new Ref("benefit_type", "benefit_type_code"));
    }

    public static String camel(String snake) {
        var sb = new StringBuilder();
        var up = false;
        for (var ch : snake.toCharArray()) {
            if (ch == '_') {
                up = true;
            } else {
                sb.append(up ? Character.toUpperCase(ch) : ch);
                up = false;
            }
        }
        return sb.toString();
    }
}
