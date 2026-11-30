package com.trinet.hw.bss.datasetup.util;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    /** The quarter before {@code quarter} in the exchange's own order (TN-II SY → SM); empty for the first one. */
    public static Optional<String> previous(String exchange, String quarter) {
        var quarters = QUARTERS.getOrDefault(exchange, List.of());
        var i = quarters.indexOf(quarter);
        return i > 0 ? Optional.of(quarters.get(i - 1)) : Optional.empty();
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
