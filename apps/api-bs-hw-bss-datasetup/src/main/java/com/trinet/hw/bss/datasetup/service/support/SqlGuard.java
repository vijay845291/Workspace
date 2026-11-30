package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * First line of defence for rule SQL written in the library: one read-only query using only the known parameters.
 * The engine also runs rules in a read-only transaction with a statement timeout; in DCP environments the rule
 * datasource is a SELECT-only database user (TDD 8.1.7).
 */
@Component
public class SqlGuard {

    public static final Set<String> PARAMETERS = Set.of("id", "exchange", "q", "prev_q", "other_q", "cohort", "s", "s1", "prior_s", "pyend",
            "confirmed", "renamed");

    private static final Pattern WRITE = Pattern.compile(
            "\\b(insert|update|delete|merge|drop|alter|create|truncate|grant|revoke|call|exec|execute|lock|commit|rollback|shutdown|runscript)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PARAM = Pattern.compile("(?<![:\\w]):([a-z_][a-z0-9_]*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern STRING = Pattern.compile("'(?:[^']|'')*'");

    public void check(String sql) {
        if (sql == null || sql.isBlank()) throw ApiException.field("sql", "SQL is required for a SQL rule");
        var code = STRING.matcher(sql).replaceAll("''").strip();
        if (code.endsWith(";")) code = code.substring(0, code.length() - 1);
        var lower = code.toLowerCase();
        if (!(lower.startsWith("select") || lower.startsWith("with"))) {
            throw ApiException.field("sql", "A rule must be one SELECT (or WITH … SELECT) query");
        }
        if (code.contains(";")) throw ApiException.field("sql", "A rule must be a single statement");
        var write = WRITE.matcher(code);
        if (write.find()) throw ApiException.field("sql", "A rule may only read data (found \"" + write.group(1) + "\")");
        var unknown = new TreeSet<String>();
        var m = PARAM.matcher(code);
        while (m.find()) {
            if (!PARAMETERS.contains(m.group(1).toLowerCase())) unknown.add(":" + m.group(1));
        }
        if (!unknown.isEmpty()) {
            throw ApiException.field("sql", "Unknown parameter(s) " + unknown + "; available: " + new TreeSet<>(PARAMETERS));
        }
    }
}
