package com.restaurant.simulation.engine;

import com.restaurant.common.RecoveryPlan;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Immutable comparison of one proposed plan against disrupted FIFO. */
public record StrategyComparison(
        RecoveryPlan plan,
        double averageWaitChangeMinutes,
        int maxTableSpreadChangeMinutes,
        int makespanChangeMinutes,
        Map<String, Integer> orderWaitChangeMinutes,
        Map<Integer, Integer> tableWaitChangeMinutes
) {
    public StrategyComparison {
        Objects.requireNonNull(plan, "plan null olamaz.");
        if (!Double.isFinite(averageWaitChangeMinutes)) {
            throw new IllegalArgumentException("The average wait difference must be finite.");
        }
        orderWaitChangeMinutes = immutableCopy(orderWaitChangeMinutes, "orderWaitChangeMinutes");
        tableWaitChangeMinutes = immutableCopy(tableWaitChangeMinutes, "tableWaitChangeMinutes");
    }

    private static <K extends Comparable<? super K>> Map<K, Integer> immutableCopy(Map<K, Integer> source,
                                                                                     String fieldName) {
        Objects.requireNonNull(source, fieldName + " must not be null.");
        TreeMap<K, Integer> sorted = new TreeMap<>();
        source.forEach((key, value) -> sorted.put(Objects.requireNonNull(key, fieldName + " key must not be null."),
                Objects.requireNonNull(value, fieldName + " value must not be null.")));
        return Collections.unmodifiableMap(sorted);
    }
}
