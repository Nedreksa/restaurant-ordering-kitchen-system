package com.restaurant.simulation.analyzer;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.ItemStatus;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.KitchenTaskSnapshot;
import com.restaurant.common.StationSnapshot;
import com.restaurant.common.StationType;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ImpactAnalyzerTest {
    private final ImpactAnalyzer analyzer = new ImpactAnalyzer();
    private final DisruptionScenario fryerOutage = ScenarioCatalog.presets().getFirst();
    private final LocalDateTime capturedAt = LocalDateTime.of(2026, 11, 27, 12, 0);

    @Test
    void classifiesActiveQueuedRelatedAndUnrelatedTasksWithoutChangingInput() {
        var snapshot = DemoKitchenSnapshots.disruptionExample();
        var originalStations = Map.copyOf(snapshot.stations());
        var report = analyzer.analyze(snapshot, fryerOutage);

        assertEquals(List.of("F1", "F2"), ids(report.directlyAffectedTasks()));
        assertEquals(List.of("G1", "G2"), ids(report.relatedTasks()));
        assertEquals(List.of("C3"), ids(report.unaffectedTasks()));
        assertEquals(List.of("ORD-1", "ORD-2"), report.affectedOrderIds());
        assertEquals(List.of(1, 2), report.affectedTableNumbers());
        assertTrue(report.hasImpact());
        assertEquals(originalStations, snapshot.stations());
        assertEquals(report, analyzer.analyze(snapshot, fryerOutage));
        assertThrows(UnsupportedOperationException.class, () -> report.directlyAffectedTasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.relatedTasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.unaffectedTasks().clear());
    }

    @Test
    void includesAnotherOrderAtTheSameTableAndDelayedPreparation() {
        var direct = task("F", "A", 7, StationType.FRYER, ItemStatus.DELAYED, 4, 0);
        var sameTable = task("G", "B", 7, StationType.GRILL, ItemStatus.QUEUED, 5, 0);
        var report = analyzer.analyze(snapshot(
                station(StationType.FRYER, List.of(direct), List.of()),
                station(StationType.GRILL, List.of(sameTable), List.of())), fryerOutage);
        assertEquals(List.of("G"), ids(report.relatedTasks()));
        assertEquals(List.of("A", "B"), report.affectedOrderIds());
        assertEquals(List.of(7), report.affectedTableNumbers());
    }

    @Test
    void ignoresReadyAndZeroRemainingTasksAsTheyNeedNoFurtherPreparation() {
        var ready = task("READY", "A", 1, StationType.FRYER, ItemStatus.READY, 0, 0);
        var awaitingReadyCommand = task("DONE", "B", 2, StationType.FRYER, ItemStatus.IN_PROGRESS, 0, 1);
        var other = task("G", "A", 1, StationType.GRILL, ItemStatus.QUEUED, 2, 0);
        var report = analyzer.analyze(snapshot(
                station(StationType.FRYER, List.of(), List.of(ready, awaitingReadyCommand)),
                station(StationType.GRILL, List.of(other), List.of())), fryerOutage);
        assertFalse(report.hasImpact());
        assertTrue(report.relatedTasks().isEmpty());
        assertEquals(List.of("G"), ids(report.unaffectedTasks()));
    }

    @Test
    void noOpScenarioDoesNotMarkAnyTaskAsAffected() {
        var noOp = ScenarioCatalog.create("NONE", "Etkisiz", StationType.FRYER, 0, 1, "");
        var report = analyzer.analyze(DemoKitchenSnapshots.disruptionExample(), noOp);
        assertFalse(report.hasImpact());
        assertTrue(report.relatedTasks().isEmpty());
        assertTrue(report.affectedOrderIds().isEmpty());
        assertEquals(5, report.unaffectedTasks().size());
    }

    @Test
    void slowdownWithoutAnOutageStillFindsPreparationImpact() {
        var report = analyzer.analyze(DemoKitchenSnapshots.disruptionExample(), ScenarioCatalog.presets().get(1));
        assertEquals(List.of("G1", "G2"), ids(report.directlyAffectedTasks()));
        assertEquals(List.of("F1", "F2"), ids(report.relatedTasks()));
    }

    @Test
    void handlesEmptyKitchenAndAbsentTargetStation() {
        var empty = analyzer.analyze(new KitchenSnapshot(capturedAt, Map.of()), fryerOutage);
        assertFalse(empty.hasImpact());
        assertTrue(empty.unaffectedTasks().isEmpty());
        var oven = ScenarioCatalog.create("OVEN", "Fırın kesintisi", StationType.OVEN, 5, 1, "");
        var missing = analyzer.analyze(DemoKitchenSnapshots.disruptionExample(), oven);
        assertFalse(missing.hasImpact());
        assertEquals(5, missing.unaffectedTasks().size());
    }

    @Test
    void orderIsIndependentOfMapAndListIteration() {
        var first = task("FIRST", "A", 1, StationType.FRYER, ItemStatus.QUEUED, 3, 0);
        var next = task("NEXT", "B", 2, StationType.FRYER, ItemStatus.QUEUED, 3, 1);
        var grill = station(StationType.GRILL, List.of(), List.of());
        var forward = snapshot(station(StationType.FRYER, List.of(first, next), List.of()), grill);
        var reverse = snapshot(grill, station(StationType.FRYER, List.of(next, first), List.of()));
        assertEquals(analyzer.analyze(forward, fryerOutage), analyzer.analyze(reverse, fryerOutage));
        assertEquals(List.of("FIRST", "NEXT"), ids(analyzer.analyze(reverse, fryerOutage).directlyAffectedTasks()));
    }

    @Test
    void rejectsDuplicateTasksRatherThanCountingThemTwice() {
        var task = task("DUP", "A", 1, StationType.FRYER, ItemStatus.QUEUED, 2, 0);
        var invalid = snapshot(station(StationType.FRYER, List.of(task), List.of(task)));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(invalid, fryerOutage));
    }

    @Test
    void rejectsTasksAndMapKeysAssignedToTheWrongStation() {
        var misplaced = task("F", "A", 1, StationType.FRYER, ItemStatus.QUEUED, 2, 0);
        var wrongTask = snapshot(station(StationType.GRILL, List.of(misplaced), List.of()));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(wrongTask, fryerOutage));
        var wrongKey = new KitchenSnapshot(capturedAt,
                Map.of(StationType.FRYER, station(StationType.GRILL, List.of(), List.of())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(wrongKey, fryerOutage));
    }

    @Test
    void rejectsOneOrderAssignedToMultipleTables() {
        var f = task("F", "A", 1, StationType.FRYER, ItemStatus.QUEUED, 2, 0);
        var g = task("G", "A", 2, StationType.GRILL, ItemStatus.QUEUED, 3, 0);
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(snapshot(
                station(StationType.FRYER, List.of(f), List.of()),
                station(StationType.GRILL, List.of(g), List.of())), fryerOutage));
    }

    @Test
    void rejectsInvalidScenarioEvenWhenKitchenIsEmpty() {
        var invalid = new DisruptionScenario("X", "Test", StationType.FRYER, 0, Double.POSITIVE_INFINITY, "");
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                new KitchenSnapshot(capturedAt, Map.of()), invalid));
    }

    private KitchenSnapshot snapshot(StationSnapshot... stations) {
        var map = new LinkedHashMap<StationType, StationSnapshot>();
        for (var station : stations) {
            map.put(station.stationType(), station);
        }
        return new KitchenSnapshot(capturedAt, map);
    }

    private StationSnapshot station(StationType type, List<KitchenTaskSnapshot> queued,
                                     List<KitchenTaskSnapshot> active) {
        return new StationSnapshot(type, true, 2, queued, active);
    }

    private KitchenTaskSnapshot task(String id, String order, int table, StationType station,
                                      ItemStatus status, int remaining, int position) {
        return new KitchenTaskSnapshot(id, order, table, id, station, status, remaining, position);
    }

    private List<String> ids(List<KitchenTaskSnapshot> tasks) {
        return tasks.stream().map(KitchenTaskSnapshot::taskId).toList();
    }
}
