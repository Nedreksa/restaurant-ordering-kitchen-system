package com.restaurant.simulation.analyzer;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenTaskSnapshot;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Immutable preparation-impact candidates, not a delay estimate or recovery plan.
 * Related tasks share a table/order with a direct task; their own station is not broken.
 */
public record ImpactReport(
        LocalDateTime snapshotCapturedAt,
        DisruptionScenario scenario,
        List<KitchenTaskSnapshot> directlyAffectedTasks,
        List<KitchenTaskSnapshot> relatedTasks,
        List<KitchenTaskSnapshot> unaffectedTasks
) {
    public ImpactReport {
        Objects.requireNonNull(snapshotCapturedAt, "snapshotCapturedAt null olamaz.");
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        directlyAffectedTasks = List.copyOf(directlyAffectedTasks);
        relatedTasks = List.copyOf(relatedTasks);
        unaffectedTasks = List.copyOf(unaffectedTasks);
    }

    /** Whether the scenario has at least one remaining preparation task to affect. */
    public boolean hasImpact() {
        return !directlyAffectedTasks.isEmpty();
    }

    /** Sorted unique orders with direct or table-synchronization impact candidates. */
    public List<String> affectedOrderIds() {
        return affectedTasks().map(KitchenTaskSnapshot::orderId).distinct().sorted().toList();
    }

    /** Sorted unique tables represented by the impact candidates. */
    public List<Integer> affectedTableNumbers() {
        return affectedTasks().map(KitchenTaskSnapshot::tableNumber).distinct().sorted().toList();
    }

    private Stream<KitchenTaskSnapshot> affectedTasks() {
        return Stream.concat(directlyAffectedTasks.stream(), relatedTasks.stream());
    }
}
