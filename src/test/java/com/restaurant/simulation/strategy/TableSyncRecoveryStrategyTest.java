package com.restaurant.simulation.strategy;

import com.restaurant.common.*;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import com.restaurant.simulation.engine.DurationEstimator;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class TableSyncRecoveryStrategyTest {
    private final TableSyncRecoveryStrategy strategy = new TableSyncRecoveryStrategy();
    private final DurationEstimator estimator = new DurationEstimator();
    private final StationType fryer = StationType.FRYER;
    private final StationType grill = StationType.GRILL;

    @Test
    void reducesTableSpreadAgainstDisruptedFifoWithoutTouchingActiveWork() {
        var active = new KitchenTaskSnapshot("ACTIVE", "ORDER-1", 1, "Soup", fryer,
                ItemStatus.IN_PROGRESS, 2, 0, null);
        var snapshot = snapshot(
                station(fryer, 1, List.of(work("F1", "ORDER-1", 1, fryer, 8, 0),
                        work("F2", "ORDER-2", 2, fryer, 2, 1), work("F3", "ORDER-3", 3, fryer, 3, 2)), List.of(active)),
                station(grill, 1, List.of(work("G1", "ORDER-1", 1, grill, 3, 0),
                        work("G2", "ORDER-2", 2, grill, 7, 1), work("G3", "ORDER-3", 3, grill, 2, 2)), List.of()));
        var scenario = scenario(5, 1);
        var impact = new ImpactAnalyzer().analyze(snapshot, scenario);
        var baseline = estimator.estimate(snapshot, scenario);
        var plan = strategy.plan(snapshot, scenario, impact);

        assertTrue(plan.maxTableSpreadMinutes() < baseline.maxTableSpreadMinutes());
        assertFalse(plan.approved());
        assertEquals(snapshot.revision(), plan.sourceRevision());
        assertEquals(scenario, plan.scenario());
        assertTrue(plan.plannedTasks().stream().noneMatch(task -> task.taskId().equals("ACTIVE")));
        var fryerPositions = plan.plannedTasks().stream().filter(task -> task.stationType() == fryer)
                .map(PlannedTaskEntry::newQueuePosition).sorted().toList();
        assertEquals(List.of(0, 1, 2), fryerPositions);
        assertTrue(plan.recommendationReason().contains("FIFO"));
        assertEquals(plan.maxTableSpreadMinutes(), estimator.estimate(snapshot, scenario,
                queueOrder(snapshot, plan.plannedTasks())).maxTableSpreadMinutes());
    }

    @Test
    void isDeterministicAndDoesNotModifySnapshotOrItsQueues() {
        var source = snapshot(station(fryer, List.of(work("A", "O1", 1, fryer, 8, 0),
                        work("B", "O2", 2, fryer, 2, 1)), List.of()),
                station(grill, List.of(work("C", "O1", 1, grill, 3, 0),
                        work("D", "O2", 2, grill, 7, 1)), List.of()));
        var scenario = scenario(3, 1);
        var impact = new ImpactAnalyzer().analyze(source, scenario);
        var first = strategy.plan(source, scenario, impact);
        var second = strategy.plan(source, scenario, impact);
        assertEquals(first.plannedTasks(), second.plannedTasks());
        assertEquals(first.waitTimesByOrder(), second.waitTimesByOrder());
        assertEquals(List.of("A", "B"), source.stations().get(fryer).queuedTasks().stream()
                .map(KitchenTaskSnapshot::taskId).toList());
    }

    @Test
    void rejectsMismatchedScenarioAndForeignImpactTasks() {
        var source = snapshot(station(fryer, List.of(work("A", "O1", 1, fryer, 8, 0)), List.of()));
        var scenario = scenario(3, 1);
        var other = scenario(4, 1);
        assertThrows(IllegalArgumentException.class, () -> strategy.plan(source, scenario,
                new ImpactAnalyzer().analyze(source, other)));
        var foreign = snapshot(station(fryer, List.of(work("X", "O1", 1, fryer, 8, 0)), List.of()));
        assertThrows(IllegalArgumentException.class, () -> strategy.plan(source, scenario,
                new ImpactAnalyzer().analyze(foreign, scenario)));
    }

    @Test
    void emptyKitchenProducesValidUnapprovedZeroMetricPlan() {
        var snapshot = snapshot();
        var scenario = scenario(5, 1);
        var plan = strategy.plan(snapshot, scenario, new ImpactAnalyzer().analyze(snapshot, scenario));
        assertTrue(plan.plannedTasks().isEmpty());
        assertTrue(plan.affectedOrderIds().isEmpty());
        assertEquals(0, plan.averageWaitMinutes());
        assertEquals(0, plan.maxTableSpreadMinutes());
        assertFalse(plan.approved());
    }

    private static Map<StationType, List<String>> queueOrder(KitchenSnapshot snapshot, List<PlannedTaskEntry> tasks) {
        var result = new java.util.EnumMap<StationType, List<String>>(StationType.class);
        snapshot.stations().forEach((type, station) -> result.put(type, tasks.stream()
                .filter(task -> task.stationType() == type).sorted(java.util.Comparator.comparingInt(PlannedTaskEntry::newQueuePosition))
                .map(PlannedTaskEntry::taskId).toList()));
        return result;
    }

    private KitchenSnapshot snapshot(StationSnapshot... stations) {
        return new KitchenSnapshot(LocalDateTime.of(2026, 12, 2, 12, 0), Arrays.stream(stations)
                .collect(Collectors.toMap(StationSnapshot::stationType, value -> value)), 11, 0);
    }

    private StationSnapshot station(StationType type, List<KitchenTaskSnapshot> queued,
                                    List<KitchenTaskSnapshot> active) {
        return new StationSnapshot(type, true, 1, queued, active, 0, List.of());
    }

    private StationSnapshot station(StationType type, int capacity, List<KitchenTaskSnapshot> queued,
                                    List<KitchenTaskSnapshot> active) {
        return new StationSnapshot(type, true, capacity, queued, active, 0, List.of());
    }

    private KitchenTaskSnapshot work(String id, String order, int table, StationType station, int minutes, int position) {
        return new KitchenTaskSnapshot(id, order, table, id, station, ItemStatus.QUEUED, minutes, position, null);
    }

    private DisruptionScenario scenario(int outage, double multiplier) {
        return ScenarioCatalog.create("TEST", "Test", fryer, outage, multiplier, "");
    }
}
