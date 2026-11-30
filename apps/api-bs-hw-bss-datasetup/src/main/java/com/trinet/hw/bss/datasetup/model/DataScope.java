package com.trinet.hw.bss.datasetup.model;

import com.trinet.hw.bss.datasetup.exception.ApiException;

/**
 * Which data a read looks at (the API's scope parameters): everything, one setup on its plan-year start date, or the
 * live offering of one exchange and open-enrollment quarter on the quarter's plan-year start date.
 */
public sealed interface DataScope {

    record Unscoped() implements DataScope {}

    record Setup(long setupRequestId) implements DataScope {}

    record LiveQuarter(String exchange, String quarter, int planYear) implements DataScope {}

    /**
     * The scope named by the request parameters. Both scopes together, or an incomplete quarter scope, is a 400.
     */
    static DataScope of(Long setupRequestId, String exchange, String quarter, Integer planYear) {
        var anyQuarterParameter = exchange != null || quarter != null || planYear != null;
        if (setupRequestId != null && anyQuarterParameter) {
            throw ApiException.field("setupId", "Give either setupId or exchange, quarter and planYear, not both");
        }
        if (setupRequestId != null) return new Setup(setupRequestId);
        if (!anyQuarterParameter) return new Unscoped();
        if (exchange != null && quarter != null && planYear != null) return new LiveQuarter(exchange, quarter, planYear);
        throw ApiException.field("quarter", "exchange, quarter and planYear go together");
    }
}
