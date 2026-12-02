package com.restaurant.simulation.engine;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.simulation.scenario.ScenarioCatalog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;

/**
 * Deterministic FIFO forecast using capacity slots, fixed active work and finite
 * outages. Queued work starts promptly when a slot becomes available. No live
 * task is started, advanced, reordered or marked ready by this estimator.
 */
public final class DurationEstimator {
    private static final Comparator<KitchenTaskSnapshot> POSITION_ORDER = Comparator
            .comparingInt(KitchenTaskSnapshot::queuePosition).thenComparing(KitchenTaskSnapshot::taskId);

    private record Slot(int availableAt, int number) {
    }

    /** Forecasts the current FIFO, including any already active station outage. */
    public DurationEstimate estimate(KitchenSnapshot snapshot) {
        return estimate(snapshot, Optional.empty());
    }

    /** Applies one hypothetical outage/slowdown to the remaining work in a copy. */
    public DurationEstimate estimate(KitchenSnapshot snapshot, DisruptionScenario scenario) {
        ScenarioCatalog.validate(scenario);
        return estimate(snapshot, Optional.of(scenario), Map.of());
    }

    /** Forecasts a disruption using an explicit replacement order for each station's queued tasks. */
    public DurationEstimate estimate(KitchenSnapshot snapshot, DisruptionScenario scenario,
                                     Map<StationType, List<String>> queuedTaskIdsByStation) {
        ScenarioCatalog.validate(scenario);
        Objects.requireNonNull(queuedTaskIdsByStation, "queuedTaskIdsByStation null olamaz.");
        validateQueueOrders(snapshot, queuedTaskIdsByStation);
        return estimate(snapshot, Optional.of(scenario), queuedTaskIdsByStation);
    }

    private DurationEstimate estimate(KitchenSnapshot snapshot, Optional<DisruptionScenario> scenario) {
        return estimate(snapshot, scenario, Map.of());
    }

    private DurationEstimate estimate(KitchenSnapshot snapshot, Optional<DisruptionScenario> scenario,
                                      Map<StationType, List<String>> queuedTaskIdsByStation) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        try {
            List<TaskTiming> timings = new ArrayList<>();
            for (StationType type : StationType.values()) {
                StationSnapshot station = snapshot.stations().get(type);
                if (station != null) {
                    scheduleStation(station, snapshot.simulatedMinute(), scenario, timings,
                            queuedTaskIdsByStation.get(station.stationType()));
                }
            }
            return summarize(snapshot, scenario, timings);
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("Tahmini süreler desteklenen dakika aralığını aşıyor.", overflow);
        }
    }

    private void scheduleStation(StationSnapshot station, int now, Optional<DisruptionScenario> scenario,
                                  List<TaskTiming> timings, List<String> explicitQueueOrder) {
        var disturbance = scenario.filter(value -> value.targetStation() == station.stationType());
        int availableAt = Math.max(station.outageRemainingMinutes(), disturbance.map(DisruptionScenario::outageMinutes).orElse(0));
        double multiplier = disturbance.map(DisruptionScenario::loadMultiplier).orElse(1.0);
        int workCount = Math.addExact(station.activeTasks().size(), station.queuedTasks().size());
        var slots = new PriorityQueue<>(Comparator.comparingInt(Slot::availableAt).thenComparingInt(Slot::number));
        // Unused capacity needs no allocated slot; a large declared capacity cannot exhaust memory.
        for (int i = 0; i < Math.min(station.capacity(), workCount); i++) {
            slots.add(new Slot(availableAt, i));
        }
        // Assign all already-active work to fixed slots before scheduling any waiting work.
        for (var task : station.activeTasks().stream().sorted(POSITION_ORDER).toList()) {
            Slot slot = new Slot(availableAt, task.queuePosition());
            slots.remove(slot);
            if (task.remainingMinutes() == 0) {
                // Completed cooking awaiting MarkReady must not wait through a new outage.
                timings.add(new TaskTiming(task, 0, 0));
                slots.add(slot);
            } else {
                int end = Math.addExact(availableAt, scaledDuration(task.remainingMinutes(), multiplier));
                Math.addExact(now, end); // Future ready time must also fit the shared logical clock.
                timings.add(new TaskTiming(task, availableAt, end));
                slots.add(new Slot(end, slot.number()));
            }
        }
        Map<String, KitchenTaskSnapshot> queuedById = new java.util.HashMap<>();
        station.queuedTasks().forEach(task -> queuedById.put(task.taskId(), task));
        List<KitchenTaskSnapshot> queued = explicitQueueOrder == null
                ? station.queuedTasks().stream().sorted(POSITION_ORDER).toList()
                : explicitQueueOrder.stream().map(queuedById::get).toList();
        for (var task : queued) {
            Slot slot = slots.remove();
            int end = Math.addExact(slot.availableAt(), scaledDuration(task.remainingMinutes(), multiplier));
            Math.addExact(now, end);
            timings.add(new TaskTiming(task, slot.availableAt(), end));
            slots.add(new Slot(end, slot.number()));
        }
        for (var task : station.readyTasks().stream().sorted(Comparator.comparing(KitchenTaskSnapshot::taskId)).toList()) {
            timings.add(new TaskTiming(task, null, Math.subtractExact(task.readyAtMinute(), now)));
        }
    }

    private void validateQueueOrders(KitchenSnapshot snapshot, Map<StationType, List<String>> queueOrders) {
        Objects.requireNonNull(snapshot, "snapshot null olamaz.");
        if (!queueOrders.keySet().equals(snapshot.stations().keySet())) {
            throw new IllegalArgumentException("Kuyruk sırası her snapshot istasyonu için tam olarak verilmelidir.");
        }
        for (var entry : snapshot.stations().entrySet()) {
            List<String> ids = Objects.requireNonNull(queueOrders.get(entry.getKey()), "İstasyon kuyruğu null olamaz.");
            List<String> expected = entry.getValue().queuedTasks().stream().map(KitchenTaskSnapshot::taskId).toList();
            if (ids.size() != expected.size() || new HashSet<>(ids).size() != ids.size()
                    || !new HashSet<>(ids).equals(new HashSet<>(expected))) {
                throw new IllegalArgumentException("Kuyruk sırası istasyonun bekleyen görevlerini tam bir kez içermelidir: "
                        + entry.getKey());
            }
        }
    }

    private int scaledDuration(int remainingMinutes, double multiplier) {
        // Decimal input such as 1.1 must not turn 100 minutes into 111 because of
        // binary floating-point noise (100 * 1.1 can be 110.00000000000001).
        return BigDecimal.valueOf(remainingMinutes).multiply(BigDecimal.valueOf(multiplier))
                .setScale(0, RoundingMode.CEILING).intValueExact();
    }

    private DurationEstimate summarize(KitchenSnapshot snapshot, Optional<DisruptionScenario> scenario,
                                        List<TaskTiming> timings) {
        Set<String> openOrders = new HashSet<>();
        for (var timing : timings) {
            if (timing.task().status() != ItemStatus.READY) {
                openOrders.add(timing.task().orderId());
            }
        }
        Map<String, Integer> byOrder = new TreeMap<>();
        Map<Integer, Integer> byTable = new TreeMap<>();
        Map<Integer, Integer> firstReadyByTable = new TreeMap<>();
        Map<Integer, Integer> lastReadyByTable = new TreeMap<>();
        int makespan = 0;
        for (var timing : timings) {
            if (!openOrders.contains(timing.task().orderId())) {
                continue; // Fully READY orders do not affect preparation wait averages or table spreads.
            }
            int end = timing.endOffsetMinutes();
            int table = timing.task().tableNumber();
            byOrder.merge(timing.task().orderId(), Math.max(0, end), Math::max);
            byTable.merge(table, Math.max(0, end), Math::max);
            firstReadyByTable.merge(table, end, Math::min);
            lastReadyByTable.merge(table, end, Math::max);
            makespan = Math.max(makespan, end);
        }
        int maxSpread = 0;
        for (int table : firstReadyByTable.keySet()) {
            maxSpread = Math.max(maxSpread, Math.subtractExact(lastReadyByTable.get(table), firstReadyByTable.get(table)));
        }
        double average = byOrder.values().stream().mapToLong(Integer::longValue).average().orElse(0);
        return new DurationEstimate(snapshot, scenario, timings,
                byOrder, byTable, average, maxSpread, makespan);
    }
}
