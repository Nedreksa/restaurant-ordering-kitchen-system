package com.restaurant.simulation.analyzer;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.simulation.scenario.ScenarioCatalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
        List<KitchenTaskSnapshot> tasks = new ArrayList<>();
        Set<String> taskIds = new HashSet<>();
        Map<String, Integer> orderTables = new HashMap<>();
        for (Map.Entry<StationType, StationSnapshot> entry : snapshot.stations().entrySet()) {
            StationSnapshot station = entry.getValue();
            if (entry.getKey() != station.stationType()) {
                throw new IllegalArgumentException("İstasyon anahtarı ve snapshot tipi eşleşmelidir.");
            }
            for (KitchenTaskSnapshot task : Stream.concat(
                    station.activeTasks().stream(), station.queuedTasks().stream()).toList()) {
                if (task.stationType() != station.stationType()) {
                    throw new IllegalArgumentException("Görev yanlış istasyonda: " + task.taskId());
                }
                if (!taskIds.add(task.taskId())) {
                    throw new IllegalArgumentException("Görev kimliği tekrarlanıyor: " + task.taskId());
                }
                Integer previousTable = orderTables.putIfAbsent(task.orderId(), task.tableNumber());
                if (previousTable != null && previousTable != task.tableNumber()) {
                    throw new IllegalArgumentException("Bir sipariş birden fazla masaya ait olamaz: " + task.orderId());
                }
                if (task.status() != ItemStatus.READY && task.remainingMinutes() > 0) {
                    tasks.add(task);
                }
            }
        }
        return tasks.stream().sorted(TASK_ORDER).toList();
    }
}
