package com.restaurant.simulation.strategy;

import com.restaurant.common.*;
import com.restaurant.simulation.analyzer.ImpactAnalyzer;
import com.restaurant.simulation.analyzer.ImpactReport;
import com.restaurant.simulation.engine.DurationEstimator;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LoadBalancingRecoveryStrategyTest {
    private final LoadBalancingRecoveryStrategy strategy = new LoadBalancingRecoveryStrategy();
    private final DurationEstimator estimator = new DurationEstimator();
    private final StationType fryer = StationType.FRYER;
    private final StationType grill = StationType.GRILL;

    @Test
    void schedulesShortestQueuedWorkFirstAndReportsTheTableTradeoff() {
        var snapshot = snapshot(
                station(fryer, 1, List.of(work("F1", "O1", 1, fryer, 8, 0),
                        work("F2", "O2", 2, fryer, 2, 1), work("F3", "O3", 3, fryer, 3, 2)), List.of()),
                station(grill, 1, List.of(work("G1", "O1", 1, grill, 3, 0),
                        work("G2", "O2", 2, grill, 7, 1), work("G3", "O3", 3, grill, 2, 2)), List.of()));
        var scenario = scenario(5, 1);
        var impact = new ImpactAnalyzer().analyze(snapshot, scenario);

        var plan = strategy.plan(snapshot, scenario, impact);
        var fifo = estimator.estimate(snapshot, scenario);
        var queues = queueOrder(snapshot, plan.plannedTasks());
        var reproduced = estimator.estimate(snapshot, scenario, queues);

        assertEquals(List.of("F2", "F3", "F1"), queues.get(fryer));
        assertEquals(List.of("G3", "G1", "G2"), queues.get(grill));
        assertEquals(13.33, plan.averageWaitMinutes(), 0.01);
        assertEquals(13, plan.maxTableSpreadMinutes());
        assertEquals(15.33, fifo.averageWaitMinutes(), 0.01);
        assertEquals(10, fifo.maxTableSpreadMinutes());
        assertEquals(plan.averageWaitMinutes(), reproduced.averageWaitMinutes(), 0.0001);
        assertEquals(plan.maxTableSpreadMinutes(), reproduced.maxTableSpreadMinutes());
        assertFalse(plan.approved());
        assertEquals(snapshot.revision(), plan.sourceRevision());
        assertTrue(plan.recommendationReason().contains("increased"));
        assertTrue(plan.recommendationReason().contains("table"));
    }

    @Test
    void preservesActiveAndReadyWorkAndDoesNotMutateTheSnapshot() {
        var active = new KitchenTaskSnapshot("ACTIVE", "O1", 1, "Soup", fryer,
                ItemStatus.IN_PROGRESS, 4, 0, null);
        var ready = new KitchenTaskSnapshot("READY", "O2", 2, "Tea", grill,
                ItemStatus.READY, 0, 0, 0);
        var snapshot = snapshot(
                station(fryer, 1, List.of(work("LONG", "O1", 1, fryer, 8, 0),
                        work("SHORT", "O2", 2, fryer, 2, 1)), List.of(active)),
                new StationSnapshot(grill, true, 1, List.of(), List.of(), 0, List.of(ready)));
        var scenario = scenario(3, 1.5);
        var plan = strategy.plan(snapshot, scenario, new ImpactAnalyzer().analyze(snapshot, scenario));

        assertEquals(List.of("SHORT", "LONG"), plan.plannedTasks().stream()
                .filter(task -> task.stationType() == fryer)
                .sorted(java.util.Comparator.comparingInt(PlannedTaskEntry::newQueuePosition))
                .map(PlannedTaskEntry::taskId).toList());
        assertTrue(plan.plannedTasks().stream().noneMatch(task -> task.taskId().equals("ACTIVE")));
        assertEquals(List.of("LONG", "SHORT"), snapshot.stations().get(fryer).queuedTasks().stream()
                .map(KitchenTaskSnapshot::taskId).toList());
        assertEquals(List.of("READY"), snapshot.stations().get(grill).readyTasks().stream()
                .map(KitchenTaskSnapshot::taskId).toList());
    }

    @Test
    void rejectsMismatchedScenarioSnapshotAndIncompleteImpactPartition() {
        var snapshot = snapshot(station(fryer, List.of(work("A", "O1", 1, fryer, 4, 0)), List.of()));
        var scenario = scenario(2, 1);
        assertThrows(IllegalArgumentException.class, () -> strategy.plan(snapshot, scenario,
                new ImpactAnalyzer().analyze(snapshot, scenario(3, 1))));

        var incomplete = new ImpactReport(snapshot.capturedAt(), scenario, List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> strategy.plan(snapshot, scenario, incomplete));

        var wrongTime = new ImpactReport(snapshot.capturedAt().plusMinutes(1), scenario,
                new ImpactAnalyzer().analyze(snapshot, scenario).directlyAffectedTasks(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> strategy.plan(snapshot, scenario, wrongTime));
    }

    @Test
    void emptyKitchenProducesAValidUnapprovedPlan() {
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
                .filter(task -> task.stationType() == type)
                .sorted(java.util.Comparator.comparingInt(PlannedTaskEntry::newQueuePosition))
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

    private KitchenTaskSnapshot work(String id, String order, int table, StationType station,
                                     int minutes, int position) {
        return new KitchenTaskSnapshot(id, order, table, id, station, ItemStatus.QUEUED, minutes, position, null);
    }

    private DisruptionScenario scenario(int outage, double multiplier) {
        return ScenarioCatalog.create("TEST", "Test", fryer, outage, multiplier, "");
    }
}
