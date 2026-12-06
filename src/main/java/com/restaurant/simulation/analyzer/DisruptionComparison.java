package com.restaurant.simulation.analyzer;

import com.restaurant.simulation.engine.DurationEstimate;

import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Same-queue baseline and incident forecasts from the same snapshot. */
public record DisruptionComparison(DurationEstimate baseline, DurationEstimate disrupted) {
    public DisruptionComparison {
        Objects.requireNonNull(baseline, "baseline null olamaz.");
        Objects.requireNonNull(disrupted, "disrupted null olamaz.");
        if (!baseline.sourceSnapshot().equals(disrupted.sourceSnapshot())
                || baseline.scenario().isPresent() || disrupted.scenario().isEmpty()
                || !baseline.waitTimesByOrder().keySet().equals(disrupted.waitTimesByOrder().keySet())) {
            throw new IllegalArgumentException("The comparison must be based on the same snapshot and orders.");
        }
    }

    /** Remaining completion delay per order relative to the current FIFO. */
    public Map<String, Integer> delayMinutesByOrder() {
        Map<String, Integer> delays = new TreeMap<>();
        baseline.waitTimesByOrder().forEach((id, wait) ->
                delays.put(id, Math.subtractExact(disrupted.waitTimesByOrder().get(id), wait)));
        return Map.copyOf(delays);
    }
}
