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
            throw new IllegalArgumentException("Ortalama bekleme farkı sonlu olmalıdır.");
        }
        orderWaitChangeMinutes = immutableCopy(orderWaitChangeMinutes, "orderWaitChangeMinutes");
        tableWaitChangeMinutes = immutableCopy(tableWaitChangeMinutes, "tableWaitChangeMinutes");
    }

    private static <K extends Comparable<? super K>> Map<K, Integer> immutableCopy(Map<K, Integer> source,
                                                                                     String fieldName) {
        Objects.requireNonNull(source, fieldName + " null olamaz.");
        TreeMap<K, Integer> sorted = new TreeMap<>();
        source.forEach((key, value) -> sorted.put(Objects.requireNonNull(key, fieldName + " anahtarı null olamaz."),
                Objects.requireNonNull(value, fieldName + " değeri null olamaz.")));
        return Collections.unmodifiableMap(sorted);
    }
}
