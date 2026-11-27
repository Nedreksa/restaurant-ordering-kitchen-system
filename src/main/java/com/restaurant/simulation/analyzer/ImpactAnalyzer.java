package com.restaurant.simulation.analyzer;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.simulation.scenario.ScenarioCatalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Pure impact analysis: no KitchenService dependency and no live mutation. */
public final class ImpactAnalyzer {
    private static final Comparator<KitchenTaskSnapshot> TASK_ORDER = Comparator
            .comparing(KitchenTaskSnapshot::stationType)
            .thenComparingInt(task -> task.status() == ItemStatus.IN_PROGRESS ? 0 : 1)
            .thenComparingInt(KitchenTaskSnapshot::queuePosition)
            .thenComparing(KitchenTaskSnapshot::taskId);

    /**
     * Classifies tasks deterministically. READY and zero-remaining tasks need no
     * more preparation, so they are excluded from all three preparation groups.
     * A 0-minute outage with multiplier 1 has no direct or related impact.
     */
    public ImpactReport analyze(KitchenSnapshot snapshot, DisruptionScenario scenario) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        ScenarioCatalog.validate(scenario);
        List<KitchenTaskSnapshot> tasks = collectTasks(snapshot);
        boolean changesPreparation = scenario.outageMinutes() > 0 || scenario.loadMultiplier() > 1.0;
        List<KitchenTaskSnapshot> direct = tasks.stream()
                .filter(task -> changesPreparation && task.stationType() == scenario.targetStation())
                .toList();
        Set<String> orderIds = direct.stream().map(KitchenTaskSnapshot::orderId).collect(Collectors.toSet());
        Set<Integer> tables = direct.stream().map(KitchenTaskSnapshot::tableNumber).collect(Collectors.toSet());
        List<KitchenTaskSnapshot> related = new ArrayList<>();
        List<KitchenTaskSnapshot> unaffected = new ArrayList<>();
        for (KitchenTaskSnapshot task : tasks) {
            if (changesPreparation && task.stationType() == scenario.targetStation()) {
                continue;
            }
            if (orderIds.contains(task.orderId()) || tables.contains(task.tableNumber())) {
                related.add(task);
            } else {
                unaffected.add(task);
            }
        }
        return new ImpactReport(snapshot.capturedAt(), scenario, direct, related, unaffected);
    }

    private List<KitchenTaskSnapshot> collectTasks(KitchenSnapshot snapshot) {
        // Shared snapshots now enforce identity, station, status and table invariants.
        return snapshot.stations().values().stream()
                .flatMap(station -> Stream.concat(station.activeTasks().stream(), station.queuedTasks().stream()))
                .filter(task -> task.remainingMinutes() > 0)
                .sorted(TASK_ORDER).toList();
    }
}
