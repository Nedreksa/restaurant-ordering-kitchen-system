package com.restaurant.simulation.engine;

import com.restaurant.common.*;
import com.restaurant.simulation.analyzer.DisruptionImpactEstimator;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DurationEstimatorTest {
    private final DurationEstimator estimator = new DurationEstimator();
    private final StationType fryer = StationType.FRYER;
    private final StationType grill = StationType.GRILL;

    @Test
    void reproducesTheDocumentedFifoBenchmarkBeforeAndDuringOutage() {
        var snapshot = snapshot(0,
                station(fryer, 1, 0, List.of(
                        work("F1", "ORD-1", 1, fryer, 8, 0), work("F2", "ORD-2", 2, fryer, 2, 1),
                        work("F3", "ORD-3", 3, fryer, 3, 2)), List.of(), List.of()),
                station(grill, 1, 0, List.of(
                        work("G1", "ORD-1", 1, grill, 3, 0), work("G2", "ORD-2", 2, grill, 7, 1),
                        work("G3", "ORD-3", 3, grill, 2, 2)), List.of(), List.of()));
        var comparison = new DisruptionImpactEstimator().compare(snapshot, scenario(5, 1));
        assertEquals(31.0 / 3, comparison.baseline().averageWaitMinutes(), 1e-10);
        assertEquals(46.0 / 3, comparison.disrupted().averageWaitMinutes(), 1e-10);
        assertEquals(5, comparison.baseline().maxTableSpreadMinutes());
        assertEquals(10, comparison.disrupted().maxTableSpreadMinutes());
        assertEquals(13, comparison.baseline().makespanMinutes());
        assertEquals(18, comparison.disrupted().makespanMinutes());
        assertEquals(Map.of("ORD-1", 5, "ORD-2", 5, "ORD-3", 5), comparison.delayMinutesByOrder());
        assertEquals(timing(comparison.baseline(), "G2"), timing(comparison.disrupted(), "G2"));
    }

    @Test
    void reservesActiveSlotsAndSchedulesQueueIntoTheEarliestFreeCapacity() {
        var snapshot = snapshot(0, station(fryer, 2, 0,
                List.of(work("Q", "Q", 3, fryer, 2, 0), work("R", "R", 4, fryer, 4, 1)),
                List.of(active("A", 8, 0), active("B", 3, 1)), List.of()));
        var estimate = estimator.estimate(snapshot);
        assertInterval(estimate, "A", 0, 8);
        assertInterval(estimate, "B", 0, 3);
        assertInterval(estimate, "Q", 3, 5);
        assertInterval(estimate, "R", 5, 9);
    }

    @Test
    void usesUnusedCapacityWhileAnotherTaskIsAlreadyActive() {
        var snapshot = snapshot(0, station(fryer, 2, 0,
                List.of(work("Q", "Q", 2, fryer, 3, 0)), List.of(active("A", 8, 0)), List.of()));
        assertInterval(estimator.estimate(snapshot), "Q", 0, 3);
    }

    @Test
    void combinedIncidentScalesOnlyRemainingWorkAndRoundsEachTaskOnce() {
        var a = active("A", 3, 0);
        var q = work("Q", "Q", 2, fryer, 3, 0);
        var snapshot = snapshot(0, station(fryer, 1, 0, List.of(q), List.of(a), List.of()));
        var estimate = estimator.estimate(snapshot, scenario(2, 1.5));
        assertInterval(estimate, "A", 2, 7);
        assertInterval(estimate, "Q", 7, 12);
        assertEquals(3, a.remainingMinutes());
        assertEquals(estimate, estimator.estimate(snapshot, scenario(2, 1.5)));
    }

    @ParameterizedTest
    @CsvSource({"5,3,5", "5,8,8", "0,0,0"})
    void overlappingOutagesUseTheirMaximumInsteadOfTheirSum(int existing, int added, int expectedStart) {
        var snapshot = snapshot(0, station(fryer, 1, existing,
                List.of(work("Q", "Q", 1, fryer, 2, 0)), List.of(), List.of()));
        assertInterval(estimator.estimate(snapshot), "Q", existing, existing + 2);
        assertInterval(estimator.estimate(snapshot, scenario(added, 1)), "Q", expectedStart, expectedStart + 2);
    }

    @Test
    void cookingAlreadyCompletedDoesNotBecomeDelayedByANewOutage() {
        var snapshot = snapshot(0, station(fryer, 1, 0,
                List.of(work("Q", "Q", 2, fryer, 2, 0)), List.of(active("A", 0, 0)), List.of()));
        var estimate = estimator.estimate(snapshot, scenario(5, 2));
        assertInterval(estimate, "A", 0, 0);
        assertInterval(estimate, "Q", 5, 9);
    }

    @Test
    void historicalReadyTaskIsNotRescheduledEvenIfItsStationIsClosed() {
        var ready = ready("G", "ORDER", 1, grill, 2);
        var snapshot = snapshot(10,
                station(grill, 1, 100, List.of(), List.of(), List.of(ready)),
                station(fryer, 1, 0, List.of(work("F", "ORDER", 1, fryer, 5, 0)), List.of(), List.of()));
        var estimate = estimator.estimate(snapshot, scenario(5, 1));
        assertNull(timing(estimate, "G").startOffsetMinutes());
        assertEquals(-8, timing(estimate, "G").endOffsetMinutes());
        assertEquals(10, estimate.waitTimesByOrder().get("ORDER"));
        assertEquals(18, estimate.maxTableSpreadMinutes()); // Ready at 2, last ready at absolute minute 20.
    }

    @Test
    void fullyReadyOrdersDoNotDistortPreparationWaitsOrOpenTableSpreads() {
        var snapshot = snapshot(10,
                station(grill, 1, 0, List.of(), List.of(), List.of(ready("G", "DONE", 1, grill, 1))),
                station(fryer, 1, 0, List.of(work("F", "OPEN", 1, fryer, 5, 0)), List.of(), List.of()));
        var estimate = estimator.estimate(snapshot);
        assertEquals(Map.of("OPEN", 5), estimate.waitTimesByOrder());
        assertEquals(5, estimate.averageWaitMinutes());
        assertEquals(0, estimate.maxTableSpreadMinutes());
        var onlyReady = estimator.estimate(snapshot(10,
                station(grill, 1, 0, List.of(), List.of(), List.of(ready("G", "DONE", 1, grill, 1)))));
        assertTrue(onlyReady.waitTimesByOrder().isEmpty());
        assertEquals(0, onlyReady.averageWaitMinutes());
        assertEquals(0, onlyReady.makespanMinutes());
    }

    @Test
    void aggregatesByOrderAndThenByTableWithoutConfusingTheTwo() {
        var snapshot = snapshot(0,
                station(fryer, 1, 0, List.of(work("F1", "A", 1, fryer, 2, 0),
                        work("F2", "C", 2, fryer, 3, 1)), List.of(), List.of()),
                station(grill, 1, 0, List.of(work("G", "B", 1, grill, 6, 0)), List.of(), List.of()));
        var estimate = estimator.estimate(snapshot);
        assertEquals(Map.of("A", 2, "B", 6, "C", 5), estimate.waitTimesByOrder());
        assertEquals(Map.of(1, 6, 2, 5), estimate.waitTimesByTable());
        assertEquals(13.0 / 3, estimate.averageWaitMinutes(), 1e-10);
        assertEquals(4, estimate.maxTableSpreadMinutes());
    }

    @Test
    void roundsUpIndividualTasksRatherThanRoundingTheQueueTotal() {
        var snapshot = snapshot(0, station(fryer, 1, 0,
                List.of(work("A", "A", 1, fryer, 1, 0), work("B", "B", 2, fryer, 1, 1)), List.of(), List.of()));
        var estimate = estimator.estimate(snapshot, scenario(0, 1.1));
        assertInterval(estimate, "A", 0, 2);
        assertInterval(estimate, "B", 2, 4);
    }

    @Test
    void decimalMultipliersDoNotAddAnExtraMinuteFromFloatingPointNoise() {
        var source = snapshot(0, station(fryer, 1, 0,
                List.of(work("A", "A", 1, fryer, 100, 0)), List.of(), List.of()));
        assertInterval(estimator.estimate(source, scenario(0, 1.1)), "A", 0, 110);
    }

    @Test
    void futureCompletionMustFitTheAbsoluteLogicalClockToo() {
        var valid = snapshot(Integer.MAX_VALUE - 5, station(fryer, 1, 0,
                List.of(work("A", "A", 1, fryer, 5, 0)), List.of(), List.of()));
        assertInterval(estimator.estimate(valid), "A", 0, 5);
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(valid, scenario(1, 1)));
    }

    @Test
    void noOpAndMissingTargetPreserveTheForecastAndEmptyKitchensHaveZeroMetrics() {
        var snapshot = DemoKitchenSnapshots.disruptionExample();
        var baseline = estimator.estimate(snapshot);
        assertEquals(baseline.tasks(), estimator.estimate(snapshot, scenario(0, 1)).tasks());
        var missing = ScenarioCatalog.create("OVEN", "Fırın", StationType.OVEN, 5, 2, "");
        assertEquals(baseline.tasks(), estimator.estimate(snapshot, missing).tasks());
        var empty = estimator.estimate(snapshot(0), scenario(5, 2));
        assertTrue(empty.tasks().isEmpty());
        assertTrue(empty.waitTimesByTable().isEmpty());
        assertEquals(0, empty.averageWaitMinutes());
        assertEquals(0, empty.maxTableSpreadMinutes());
        assertEquals(0, empty.makespanMinutes());
    }

    @Test
    void largeDeclaredCapacityDoesNotAllocateUnusedSlots() {
        var snapshot = snapshot(0, station(fryer, Integer.MAX_VALUE, 0,
                List.of(work("A", "A", 1, fryer, 3, 0), work("B", "B", 2, fryer, 5, 1)), List.of(), List.of()));
        assertInterval(estimator.estimate(snapshot), "A", 0, 3);
        assertInterval(estimator.estimate(snapshot), "B", 0, 5);
    }

    @Test
    void rejectsUnrepresentableDurationEndAndHistoricalSpreadInsteadOfWrapping() {
        var longWork = snapshot(0, station(fryer, 1, 0,
                List.of(work("A", "A", 1, fryer, Integer.MAX_VALUE, 0)), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(longWork, scenario(0, Double.MAX_VALUE)));
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(longWork, scenario(1, 1)));
        var hugeHistory = snapshot(Integer.MAX_VALUE,
                station(fryer, 1, 0, List.of(work("A", "A", 1, fryer, 1, 0)), List.of(), List.of()),
                station(grill, 1, 0, List.of(), List.of(), List.of(ready("R", "A", 1, grill, 0))));
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(hugeHistory));
    }

    @Test
    void outputIsImmutableAndDeterministicWithUnsortedInputLists() {
        var a = work("A", "A", 1, fryer, 2, 0);
        var b = work("B", "B", 2, fryer, 3, 1);
        var forward = snapshot(0, station(fryer, 1, 0, List.of(a, b), List.of(), List.of()));
        var reverse = snapshot(0, station(fryer, 1, 0, List.of(b, a), List.of(), List.of()));
        var result = estimator.estimate(forward);
        assertEquals(result.tasks(), estimator.estimate(reverse).tasks());
        assertEquals(result, estimator.estimate(forward));
        assertSame(forward, result.sourceSnapshot());
        assertEquals(7, result.sourceRevision());
        assertThrows(UnsupportedOperationException.class, () -> result.tasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.waitTimesByOrder().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.waitTimesByTable().clear());
    }

    @Test
    void smallDeterministicCasesPreserveCapacityAndNeverInventNegativeIncidentDelay() {
        for (int capacity = 1; capacity <= 3; capacity++) {
            for (int activeCount = 0; activeCount <= capacity; activeCount++) {
                for (int outage = 0; outage <= 3; outage++) {
                    var active = java.util.stream.IntStream.range(0, activeCount)
                            .mapToObj(i -> active("A" + i, i + 1, i)).toList();
                    var queued = java.util.stream.IntStream.range(0, 4)
                            .mapToObj(i -> work("Q" + i, "Q" + i, i + 2, fryer, 4 - i, i)).toList();
                    var source = snapshot(0, station(fryer, capacity, 1, queued, active, List.of()));
                    var comparison = new DisruptionImpactEstimator().compare(source, scenario(outage, 1.5));
                    assertTrue(comparison.delayMinutesByOrder().values().stream().allMatch(delay -> delay >= 0));
                    assertEquals(activeCount + 4, comparison.disrupted().tasks().size());
                    int last = comparison.disrupted().makespanMinutes();
                    for (int minute = 0; minute < last; minute++) {
                        final int time = minute;
                        long running = comparison.disrupted().tasks().stream()
                                .filter(t -> t.startOffsetMinutes() <= time && time < t.endOffsetMinutes()).count();
                        assertTrue(running <= capacity, "Forecast exceeds station capacity at " + minute);
                    }
                }
            }
        }
    }

    private KitchenSnapshot snapshot(int now, StationSnapshot... stations) {
        return new KitchenSnapshot(LocalDateTime.of(2026, 11, 27, 12, 0),
                Arrays.stream(stations).collect(Collectors.toMap(StationSnapshot::stationType, value -> value)), 7, now);
    }

    private StationSnapshot station(StationType type, int capacity, int outage, List<KitchenTaskSnapshot> queued,
                                    List<KitchenTaskSnapshot> active, List<KitchenTaskSnapshot> ready) {
        return new StationSnapshot(type, outage == 0, capacity, queued, active, outage, ready);
    }

    private KitchenTaskSnapshot work(String id, String order, int table, StationType station, int remaining, int position) {
        return new KitchenTaskSnapshot(id, order, table, id, station, ItemStatus.QUEUED, remaining, position, null);
    }

    private KitchenTaskSnapshot active(String id, int remaining, int position) {
        return new KitchenTaskSnapshot(id, id, 1, id, fryer, ItemStatus.IN_PROGRESS, remaining, position, null);
    }

    private KitchenTaskSnapshot ready(String id, String order, int table, StationType station, int at) {
        return new KitchenTaskSnapshot(id, order, table, id, station, ItemStatus.READY, 0, 0, at);
    }

    private DisruptionScenario scenario(int outage, double multiplier) {
        return ScenarioCatalog.create("TEST", "Test", fryer, outage, multiplier, "");
    }

    private TaskTiming timing(DurationEstimate estimate, String id) {
        return estimate.tasks().stream().filter(t -> t.task().taskId().equals(id)).findFirst().orElseThrow();
    }

    private void assertInterval(DurationEstimate estimate, String id, int start, int end) {
        assertEquals(start, timing(estimate, id).startOffsetMinutes());
        assertEquals(end, timing(estimate, id).endOffsetMinutes());
    }
}
