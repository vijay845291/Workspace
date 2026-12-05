package com.trinet.hw.bss.datasetup.util;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** PRD Appendix A — exchanges and their OE quarter codes, in order. */
public final class Exchanges {

    public static final Map<String, List<String>> QUARTERS = Map.of(
            "TN-I", List.of("AC"),
            "TN-II", List.of("SM", "SY"),
            "TN-III", List.of("Q1", "Q2", "Q3", "Q4"),
            "TN-IV", List.of("8Y"),
            "TN-XI", List.of("AL"));

    /** One exchange and one of its OE quarters. */
    public record Scope(String exchange, String quarter) {}

    /** Every exchange and quarter, in Appendix A order (exchanges as listed, quarters in their own order). */
    public static final List<Scope> SCOPES = Stream.of("TN-I", "TN-II", "TN-III", "TN-IV", "TN-XI")
            .flatMap(exchange -> QUARTERS.get(exchange).stream().map(quarter -> new Scope(exchange, quarter)))
            .toList();

    private Exchanges() {}

    /** Exchanges whose quarters follow each other all year, so the first quarter follows the last one of the previous plan year. */
    private static final Set<String> YEAR_ROUND = Set.of("TN-III");

    /**
     * The most recent quarter of the exchange before {@code quarter} (PRD Appendix A): TN-III Q2 → Q1, Q1 → Q4 of the previous
     * plan year; TN-II SY → SM. Empty for SM and for exchanges with one quarter.
     */
    public static Optional<String> previous(String exchange, String quarter) {
        var quarters = QUARTERS.getOrDefault(exchange, List.of());
        var i = quarters.indexOf(quarter);
        if (i > 0) return Optional.of(quarters.get(i - 1));
        return i == 0 && quarters.size() > 1 && YEAR_ROUND.contains(exchange) ? Optional.of(quarters.get(quarters.size() - 1)) : Optional.empty();
    }

    /** The other quarters of the exchange that {@code quarter} belongs to (quarter codes are never shared between exchanges). */
    public static List<String> otherQuartersOf(String quarter) {
        return QUARTERS.values().stream().filter(qs -> qs.contains(quarter)).findFirst().orElse(List.of())
                .stream().filter(q -> !q.equals(quarter)).toList();
    }

    public static void requireValid(String exchange, String quarter) {
        var quarters = QUARTERS.get(exchange);
        if (quarters == null) {
            throw ApiException.field("exchange", "Unknown exchange " + exchange);
        }
        if (!quarters.contains(quarter)) {
            throw ApiException.field("quarter", "Quarter " + quarter + " is not valid for " + exchange);
        }
    }
}
